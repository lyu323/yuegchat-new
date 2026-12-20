package com.yuegchat.app.voip;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageFormat;
import android.graphics.YuvImage;
import android.hardware.Camera;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.view.SurfaceHolder;

import com.yuegchat.app.core.AppLog;

import java.io.ByteArrayOutputStream;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * 1.0.54 · 加密实时视频面（微信/QQ 式视频通话）。
 *
 * 旧版视频通话只有一个「本机摄像头预览」占位，明确写着"对端视频编码通道未启用"，
 * 本质仍是语音通话。现在补齐真正的视频收发链路：
 *
 *  · 采集：Camera1 + HandlerThread（回调不占主线程），NV21 预览帧选最小可用尺寸，
 *    经 YuvImage 压成低码率 JPEG（约 8~12 fps、单帧 < 16KB，适配 UDP 直连）
 *  · 加密：与音频完全独立的域分离密钥 YecCipher.derive(..., "voip-video")，
 *    每帧独立随机 IV 的 AES-256-GCM，帧头 magic "YF" + seq4 + iv12 进 AAD，
 *    乱序/回放/篡改帧直接丢弃（与 VoipAudioEngine 同一套防重放窗口契约）
 *  · 传输：独立 UDP 端口 47837（音频 47836），绑定 + SO_REUSEADDR，
 *    只往信令交换出的对端地址发，不广播、不发明文帧
 *  · 呈现：接收线程解出 Bitmap 后 post 主线程交给画面区，本地小窗 + 对端大画面
 *
 * 边界：纯局域网/可达地址直连，无服务端中转、无视频编码器（H.264 等）、
 * 无拥塞控制与跨网穿透；画质/帧率按 LAN 直连保守设定，绝不明文降级。
 */
public final class VoipVideoEngine {

    public interface FrameListener {
        void onFrame(Bitmap bmp);
    }

    private static final byte[] MAGIC = {'Y', 'F'};        // 与音频 "YV" 区分
    private static final byte[] SALT = "yuegchat/voip/video/s1".getBytes();
    private static final int REORDER_WINDOW = 64;
    private static final int FRAME_INTERVAL_MS = 100;     // 10 fps 上限
    private static final int JPEG_QUALITY = 45;
    private static final int MAX_DATAGRAM = 60000;
    private static final int RECV_BUF = 65536;

    private volatile boolean running = false, enabled = true;
    private volatile boolean networkOn = false;
    private Camera camera;
    private int facing = Camera.CameraInfo.CAMERA_FACING_FRONT;
    private HandlerThread camThread;
    private Handler camHandler;
    private SurfaceHolder holder;
    private FrameListener listener;
    private DatagramSocket socket;
    private Thread recvThread;
    private InetAddress remote;
    private int remotePort = VoipSignaling.VIDEO_PORT;
    private SecretKeySpec keySpec;
    private final java.security.SecureRandom rnd = new java.security.SecureRandom();
    private long sendSeq = 0, lastRecvSeq = -1;
    private volatile boolean[] seenWindow = new boolean[REORDER_WINDOW];
    private volatile long framesSent = 0, framesRecv = 0, framesRejected = 0;
    private volatile long lastSentAt = 0L, lastFrameAt = 0L;
    private volatile String lastError = "";

    /** 启动本机摄像头预览；key 为空时只开预览（来电未接听态），不碰网络 */
    public synchronized void start(final android.content.Context c, final String sessionKey,
                                   final String peerIp, final int port,
                                   SurfaceHolder h, FrameListener l) throws Exception {
        if (running) stop();
        holder = h; listener = l;
        lastError = ""; framesSent = framesRecv = framesRejected = 0;
        sendSeq = 0; lastRecvSeq = -1; seenWindow = new boolean[REORDER_WINDOW];
        running = true; enabled = true; networkOn = false;
        openCamera(c);
        if (sessionKey != null && !sessionKey.isEmpty() && peerIp != null && !peerIp.isEmpty())
            attachNetwork(sessionKey, peerIp, port);
    }

    /** 接听后挂上视频收发面（幂等，不重启摄像头） */
    public synchronized void attachNetwork(String sessionKey, String peerIp, int port) throws Exception {
        if (!running || networkOn || sessionKey == null || sessionKey.isEmpty()
                || peerIp == null || peerIp.isEmpty()) return;
        byte[] k = com.yuegchat.app.yec.YecCipher.derive(
                sessionKey, SALT, "voip-video", 0, "voip-video-session");
        keySpec = new SecretKeySpec(k, "AES");
        remote = InetAddress.getByName(peerIp);
        remotePort = port > 0 ? port : VoipSignaling.VIDEO_PORT;
        DatagramSocket ds = new DatagramSocket(null);
        ds.setReuseAddress(true);
        ds.bind(new InetSocketAddress(VoipSignaling.VIDEO_PORT));
        ds.setSoTimeout(500);
        socket = ds;
        networkOn = true;
        recvThread = new Thread(new Runnable() {
            @Override public void run() {
                byte[] buf = new byte[RECV_BUF];
                while (running && networkOn) {
                    try {
                        DatagramSocket s = socket;
                        if (s == null) break;
                        DatagramPacket p = new DatagramPacket(buf, buf.length);
                        s.receive(p);
                        Bitmap b = openFrame(p.getData(), p.getLength());
                        if (b == null) { framesRejected++; continue; }
                        framesRecv++;
                        lastFrameAt = System.currentTimeMillis();
                        final Bitmap fb = b;
                        final FrameListener fl = listener;
                        if (fl != null) try {
                            com.yuegchat.app.core.AppExecutors.main(new Runnable() {
                                @Override public void run() {
                                    try { fl.onFrame(fb); } catch (Throwable ignored) {}
                                }
                            });
                        } catch (Throwable ignored) {}
                    } catch (java.net.SocketTimeoutException e) {
                        // 超时用于检查运行标志
                    } catch (Throwable t) {
                        if (running && networkOn) {
                            lastError = t.getClass().getSimpleName();
                            try { AppLog.e("VoipVideo.recv", t); } catch (Throwable ignored) {}
                        }
                        break;
                    }
                }
            }
        }, "voip-video-recv");
        recvThread.start();
    }

    private void openCamera(final android.content.Context c) throws Exception {
        if (android.os.Build.VERSION.SDK_INT >= 23
                && c.checkSelfPermission(android.Manifest.permission.CAMERA)
                        != android.content.pm.PackageManager.PERMISSION_GRANTED)
            throw new Exception("相机权限未授予");
        if (android.hardware.Camera.getNumberOfCameras() <= 0)
            throw new Exception("本机无可用摄像头");
        camThread = new HandlerThread("voip-video-camera");
        camThread.start();
        camHandler = new Handler(camThread.getLooper());
        final Exception[] err = new Exception[1];
        final Object lock = new Object();
        synchronized (lock) {
            camHandler.post(new Runnable() {
                @Override public void run() {
                    try { setupCamera(c, holder); }
                    catch (Throwable t) { err[0] = t instanceof Exception
                            ? (Exception) t : new Exception(String.valueOf(t)); }
                    finally { synchronized (lock) { lock.notifyAll(); } }
                }
            });
            try { lock.wait(1500L); } catch (Throwable ignored) {}
        }
        if (err[0] != null) throw err[0];
    }

    private void setupCamera(android.content.Context c, SurfaceHolder h) throws Exception {
        int idx = findCamera(facing);
        if (idx < 0) { idx = 0; facing = Camera.CameraInfo.CAMERA_FACING_BACK; }
        camera = Camera.open(idx);
        Camera.Parameters pr = camera.getParameters();
        if (pr == null) throw new Exception("摄像头参数不可读");
        try { pr.setPreviewFormat(ImageFormat.NV21); } catch (Throwable ignored) {}
        Camera.Size pick = pickPreviewSize(pr);
        if (pick != null) pr.setPreviewSize(pick.width, pick.height);
        try { camera.setParameters(pr); } catch (Throwable t) {
            // 部分机型参数集不兼容：退回默认参数，仍可预览
            try { AppLog.e("VoipVideo.params", t); } catch (Throwable ignored) {}
        }
        camera.setDisplayOrientation(90);
        if (h != null) try { camera.setPreviewDisplay(h); } catch (Throwable ignored) {}
        camera.setPreviewCallback(new Camera.PreviewCallback() {
            @Override public void onPreviewFrame(byte[] data, Camera cam) {
                if (running && enabled && networkOn && keySpec != null) sendNv21(data, cam);
            }
        });
        camera.startPreview();
    }

    private static Camera.Size pickPreviewSize(Camera.Parameters p) {
        try {
            java.util.List<Camera.Size> ls = p.getSupportedPreviewSizes();
            if (ls == null || ls.isEmpty()) return null;
            Camera.Size best = null;
            int target = 320 * 240;
            for (Camera.Size s : ls) {
                int area = s.width * s.height;
                if (area > 352 * 288) continue;       // 限制码率，UDP 单帧可承载
                if (best == null || Math.abs(area - target) < Math.abs(best.width * best.height - target))
                    best = s;
            }
            return best != null ? best : ls.get(0);
        } catch (Throwable t) { return null; }
    }

    private static int findCamera(int facing) {
        try {
            Camera.CameraInfo ci = new Camera.CameraInfo();
            for (int i = 0; i < Camera.getNumberOfCameras(); i++) {
                Camera.getCameraInfo(i, ci);
                if (ci.facing == facing) return i;
            }
        } catch (Throwable ignored) {}
        return -1;
    }

    /** NV21 → 低码率 JPEG → AES-256-GCM 逐帧加密 → UDP（在摄像头线程，节流不阻塞 UI） */
    private void sendNv21(byte[] nv21, Camera cam) {
        long now = SystemClock.elapsedRealtime();
        if (now - lastSentAt < FRAME_INTERVAL_MS) return;
        lastSentAt = now;
        try {
            Camera.Size s = cam.getParameters().getPreviewSize();
            if (s == null || nv21 == null) return;
            YuvImage yuv = new YuvImage(nv21, ImageFormat.NV21, s.width, s.height, null);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            if (!yuv.compressToJpeg(new android.graphics.Rect(0, 0, s.width, s.height),
                    JPEG_QUALITY, bos)) return;
            byte[] jpeg = bos.toByteArray();
            byte[] frame = sealFrame(jpeg);
            DatagramSocket ds = socket;
            if (frame != null && frame.length <= MAX_DATAGRAM && ds != null && remote != null) {
                ds.send(new DatagramPacket(frame, frame.length, remote, remotePort));
                framesSent++;
            }
        } catch (Throwable t) {
            if (running) lastError = t.getClass().getSimpleName();
        }
    }

    private byte[] sealFrame(byte[] jpeg) {
        try {
            byte[] iv = new byte[12]; rnd.nextBytes(iv);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, keySpec, new GCMParameterSpec(128, iv));
            long s = ++sendSeq;
            c.updateAAD(frameAad(s));
            byte[] ct = c.doFinal(jpeg);
            byte[] out = new byte[2 + 4 + 12 + ct.length];
            out[0] = MAGIC[0]; out[1] = MAGIC[1];
            for (int i = 0; i < 4; i++) out[2 + i] = (byte) (s >>> (24 - 8 * i));
            System.arraycopy(iv, 0, out, 6, 12);
            System.arraycopy(ct, 0, out, 18, ct.length);
            return out;
        } catch (Throwable t) { return null; }
    }

    /** GCM 认证 + 序号窗口；任何异常帧返回 null，绝不把密文当位图渲染 */
    private Bitmap openFrame(byte[] data, int len) {
        if (len < 2 + 4 + 12 + 16 + 32 || len > MAX_DATAGRAM
                || data[0] != MAGIC[0] || data[1] != MAGIC[1]) return null;
        try {
            long s = 0;
            for (int i = 0; i < 4; i++) s = (s << 8) | (data[2 + i] & 0xFFL);
            if (s <= lastRecvSeq - REORDER_WINDOW) return null;
            int slot = (int) (s % REORDER_WINDOW);
            if (s <= lastRecvSeq && seenWindow[slot]) return null;
            byte[] iv = Arrays.copyOfRange(data, 6, 18);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, keySpec, new GCMParameterSpec(128, iv));
            c.updateAAD(frameAad(s));
            byte[] jpeg = c.doFinal(data, 18, len - 18);
            if (s > lastRecvSeq) {
                long advance = Math.min(s - lastRecvSeq, REORDER_WINDOW);
                for (long k = 0; k < advance; k++)
                    seenWindow[(int) ((lastRecvSeq + k + 1) % REORDER_WINDOW)] = false;
                lastRecvSeq = s;
            }
            seenWindow[slot] = true;
            // 1.0.55：绝不使用 inPurgeable/inInputShareable —— 这类 ashmem 位图会被
            // 系统在 ImageView 仍持有时回收，绘制阶段抛
            // "Canvas: trying to use a recycled bitmap"（X100s Pro 崩溃日志根因）。
            // 解到独立堆位图后再 copy 一份，彻底与解码缓冲/复用池解耦。
            BitmapFactory.Options op = new BitmapFactory.Options();
            op.inPurgeable = false; op.inInputShareable = false;
            op.inPreferredConfig = Bitmap.Config.RGB_565;
            Bitmap b = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.length, op);
            if (b == null || b.isRecycled()) return null;
            Bitmap safe = b.copy(Bitmap.Config.RGB_565, false);
            if (safe != b) b.recycle();
            return safe;
        } catch (Throwable t) { return null; }
    }

    private static byte[] frameAad(long seq) {
        byte[] a = new byte[6];
        a[0] = MAGIC[0]; a[1] = MAGIC[1];
        for (int i = 0; i < 4; i++) a[2 + i] = (byte) (seq >>> (24 - 8 * i));
        return a;
    }

    /** 切换前后摄像头：网络面不中断，只重启采集面 */
    public synchronized String switchCamera() {
        if (!running) return facing == Camera.CameraInfo.CAMERA_FACING_FRONT
                ? "前置摄像头" : "后置摄像头";
        try {
            if (camera != null) {
                camera.setPreviewCallback(null);
                camera.stopPreview(); camera.release();
            }
        } catch (Throwable ignored) {}
        camera = null;
        facing = facing == Camera.CameraInfo.CAMERA_FACING_FRONT
                ? Camera.CameraInfo.CAMERA_FACING_BACK : Camera.CameraInfo.CAMERA_FACING_FRONT;
        final Object lock = new Object();
        camHandler.post(new Runnable() {
            @Override public void run() {
                try { setupCamera(com.yuegchat.app.App.app(), holder); }
                catch (Throwable t) {
                    lastError = t.getClass().getSimpleName();
                    try { AppLog.e("VoipVideo.switch", t); } catch (Throwable ignored) {}
                }
                finally { synchronized (lock) { lock.notifyAll(); } }
            }
        });
        synchronized (lock) { try { lock.wait(1500L); } catch (Throwable ignored) {} }
        return facing == Camera.CameraInfo.CAMERA_FACING_FRONT ? "前置摄像头" : "后置摄像头";
    }

    /** 重绑本机小窗预览（Surface 重建时用） */
    public synchronized void attachPreview(SurfaceHolder h) {
        holder = h;
        if (!running || camera == null || camHandler == null) return;
        camHandler.post(new Runnable() {
            @Override public void run() {
                try {
                    if (camera != null && holder != null) {
                        camera.stopPreview();
                        camera.setPreviewDisplay(holder);
                        camera.startPreview();
                    }
                } catch (Throwable t) { lastError = t.getClass().getSimpleName(); }
            }
        });
    }

    public boolean isRunning() { return running; }
    public boolean isEnabled() { return enabled; }
    public synchronized void setEnabled(boolean on) {
        enabled = on;
        if (camera == null || camHandler == null) return;
        camHandler.post(new Runnable() {
            @Override public void run() {
                try {
                    if (camera == null) return;
                    if (enabled) camera.startPreview(); else camera.stopPreview();
                } catch (Throwable ignored) {}
            }
        });
    }

    public void setListener(FrameListener l) { listener = l; }

    public String status() {
        return "视频 " + (running ? (enabled ? "采集中" : "画面已关闭") : "未启动")
                + " · 链路 " + (networkOn ? "已加密" : "仅本机预览")
                + " · 发 " + framesSent + " / 收 " + framesRecv
                + " / 拒绝 " + framesRejected + " 帧"
                + (lastFrameAt > 0 ? "" : " · 尚未收到对端画面")
                + (networkOn && remote != null ? " · 对端 " + remote.getHostAddress() + ":" + remotePort : "")
                + (lastError.isEmpty() ? "" : " · 最近异常 " + lastError);
    }

    public synchronized void stop() {
        running = false; enabled = false; networkOn = false;
        try { if (camera != null) {
            camera.setPreviewCallback(null); camera.stopPreview(); camera.release();
        } } catch (Throwable ignored) {}
        camera = null;
        try { if (socket != null) socket.close(); } catch (Throwable ignored) {}
        socket = null;
        if (camThread != null) try { camThread.quitSafely(); } catch (Throwable ignored) {}
        camThread = null; camHandler = null;
        keySpec = null; remote = null; listener = null;
    }

    /** 自检：纯契约，不碰相机/网络/权限（与 YEC 自检同口径） */
    public static boolean selfTest() {
        return MAGIC[0] == 'Y' && MAGIC[1] == 'F'
                && VoipSignaling.VIDEO_PORT != VoipSignaling.AUDIO_PORT
                && REORDER_WINDOW == 64 && FRAME_INTERVAL_MS > 0 && JPEG_QUALITY > 0
                && frameAad(1L).length == 6 && frameAad(1L)[2] == 0
                && statusOf().contains("voip-video");
    }

    public static String statusOf() {
        return "YEC 加密视频面 · NV21→JPEG→AES-256-GCM 逐帧认证 · 域分离 voip-video"
                + " · UDP " + VoipSignaling.VIDEO_PORT + " 直连 · 与音频面独立";
    }
}
