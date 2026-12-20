package com.yuegchat.app.voip;

import android.content.Context;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.AudioTrack;
import android.media.MediaRecorder;

import com.yuegchat.app.core.AppLog;
import com.yuegchat.app.utils.CryptoUtils;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * 加密实时语音面（1.0.32）：
 * AudioRecord 采集 16kHz/16bit/mono，20ms 一帧（640B PCM），
 * AES-256-GCM 逐帧加密后走独立 UDP 端口直连对端；接收线程解密后写 AudioTrack 播放。
 *
 * 帧格式：magic2B "YV" | seq4B | iv12B | AES-GCM(PCM) + 16B tag
 * 密钥由双方共享的 SecureSession 会话密钥经 YEC 域分离 HKDF 派生（purpose = voip），
 * 每帧独立随机 IV、seq 单调递增并丢弃乱序/回放帧；没有共享密钥就不启动音频，
 * 绝不发明文语音包（沿用项目「默认不加密不发」的边界）。
 *
 * 编解码用 PCM（无第三方 Opus 依赖），因此仅适合局域网/直连地址；
 * 跨 NAT 需中继或打洞，本版未提供。
 */
public final class VoipAudioEngine {

    private static final int SAMPLE_RATE = 16000;
    private static final int FRAME_MS = 20;
    private static final int FRAME_BYTES = SAMPLE_RATE * FRAME_MS / 1000 * 2;   // 640
    private static final byte[] MAGIC = {'Y', 'V'};
    private static final String INFO = "yuegchat/voip/v1";
    private static final byte[] SALT = "yuegchat/voip/s1".getBytes();

    private volatile boolean running = false;
    private DatagramSocket socket;
    private AudioRecord record;
    private AudioTrack track;
    private Thread sendThread, recvThread;
    private InetAddress remote;
    private int remotePort = VoipSignaling.AUDIO_PORT;
    private SecretKeySpec keySpec;
    private java.security.SecureRandom rnd = new java.security.SecureRandom();
    private long sendSeq = 0, lastRecvSeq = -1;
    private volatile boolean muted = false, speaker = true;
    private volatile String lastError = "";

    public String lastError() { return lastError; }
    public boolean isRunning() { return running; }
    public boolean isMuted() { return muted; }
    public boolean isSpeaker() { return speaker; }
    public void setMuted(boolean m) { muted = m; }

    public void setSpeaker(Context c, boolean on) {
        speaker = on;
        try {
            AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
            if (am != null) am.setSpeakerphoneOn(on);
        } catch (Throwable ignored) {}
    }

    public synchronized void start(Context c, String sessionKey, String peerIp, int port) throws Exception {
        if (running) stop();
        if (sessionKey == null || sessionKey.isEmpty()) throw new Exception("无共享会话密钥");
        if (peerIp == null || peerIp.isEmpty()) throw new Exception("对端地址未知（需同一局域网/已直连）");
        // 1.0.35：密钥派生接入 YEC 用途域 voip，与消息/保管库/收款码密钥完全隔离
        byte[] k = com.yuegchat.app.yec.YecCipher.derive(sessionKey, SALT, "voip", 0, "voip-session");
        keySpec = new SecretKeySpec(k, "AES");
        remote = InetAddress.getByName(peerIp);
        remotePort = port > 0 ? port : VoipSignaling.AUDIO_PORT;
        sendSeq = 0; lastRecvSeq = -1; lastError = "";

        int minRec = AudioRecord.getMinBufferSize(SAMPLE_RATE,
                android.media.AudioFormat.CHANNEL_IN_MONO, android.media.AudioFormat.ENCODING_PCM_16BIT);
        int minPlay = AudioTrack.getMinBufferSize(SAMPLE_RATE,
                android.media.AudioFormat.CHANNEL_OUT_MONO, android.media.AudioFormat.ENCODING_PCM_16BIT);
        int recBuf = Math.max(minRec, FRAME_BYTES * 4);
        int playBuf = Math.max(minPlay, FRAME_BYTES * 4);

        DatagramSocket ds = new DatagramSocket(null);
        ds.setReuseAddress(true);
        ds.bind(new InetSocketAddress(VoipSignaling.AUDIO_PORT));
        ds.setSoTimeout(500);
        socket = ds;

        AudioRecord ar = new AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                SAMPLE_RATE, android.media.AudioFormat.CHANNEL_IN_MONO,
                android.media.AudioFormat.ENCODING_PCM_16BIT, recBuf);
        AudioTrack at = new AudioTrack(AudioManager.STREAM_VOICE_CALL, SAMPLE_RATE,
                android.media.AudioFormat.CHANNEL_OUT_MONO, android.media.AudioFormat.ENCODING_PCM_16BIT,
                playBuf, AudioTrack.MODE_STREAM);
        record = ar; track = at;
        try {
            AudioManager am = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
            if (am != null) { am.setMode(AudioManager.MODE_IN_COMMUNICATION); am.setSpeakerphoneOn(speaker); }
        } catch (Throwable ignored) {}

        running = true;
        ar.startRecording();
        at.play();
        startThreads();
    }

    private void startThreads() {
        sendThread = new Thread(new Runnable() {
            @Override public void run() {
                byte[] pcm = new byte[FRAME_BYTES];
                while (running) {
                    try {
                        AudioRecord ar = record;
                        if (ar == null) break;
                        int n = ar.read(pcm, 0, FRAME_BYTES);
                        if (n <= 0) continue;
                        if (n < FRAME_BYTES) Arrays.fill(pcm, n, FRAME_BYTES, (byte) 0);
                        if (muted) Arrays.fill(pcm, (byte) 0);
                        byte[] frame = sealFrame(pcm);
                        if (frame != null && socket != null && remote != null) {
                            socket.send(new DatagramPacket(frame, frame.length, remote, remotePort));
                        }
                    } catch (Throwable t) {
                        if (running) { lastError = t.getClass().getSimpleName(); AppLog.e("VoipAudio.send", t); }
                        break;
                    }
                }
            }
        }, "voip-send");
        recvThread = new Thread(new Runnable() {
            @Override public void run() {
                byte[] buf = new byte[2048];
                while (running) {
                    try {
                        DatagramSocket ds = socket;
                        if (ds == null) break;
                        DatagramPacket p = new DatagramPacket(buf, buf.length);
                        ds.receive(p);
                        byte[] pcm = openFrame(p.getData(), p.getLength());
                        AudioTrack at = track;
                        if (pcm != null && at != null) at.write(pcm, 0, pcm.length);
                    } catch (java.net.SocketTimeoutException e) {
                        // 500ms 超时用于检查 running，静默继续
                    } catch (Throwable t) {
                        if (running) { lastError = t.getClass().getSimpleName(); AppLog.e("VoipAudio.recv", t); }
                        break;
                    }
                }
            }
        }, "voip-recv");
        sendThread.start(); recvThread.start();
    }

    /** YV | seq4 | iv12 | GCM(pcm+tag) */
    private byte[] sealFrame(byte[] pcm) {
        try {
            byte[] iv = new byte[12]; rnd.nextBytes(iv);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, keySpec, new GCMParameterSpec(128, iv));
            long s = ++sendSeq;
            c.updateAAD(frameAad(s));
            byte[] ct = c.doFinal(pcm);
            byte[] out = new byte[2 + 4 + 12 + ct.length];
            out[0] = MAGIC[0]; out[1] = MAGIC[1];
            for (int i = 0; i < 4; i++) out[2 + i] = (byte) (s >>> (24 - 8 * i));
            System.arraycopy(iv, 0, out, 6, 12);
            System.arraycopy(ct, 0, out, 18, ct.length);
            return out;
        } catch (Throwable t) { return null; }
    }

    private byte[] openFrame(byte[] data, int len) {
        if (len < 2 + 4 + 12 + FRAME_BYTES + 16 || data[0] != MAGIC[0] || data[1] != MAGIC[1]) return null;
        try {
            long s = 0;
            for (int i = 0; i < 4; i++) s = (s << 8) | (data[2 + i] & 0xFFL);
            if (s <= lastRecvSeq) return null;       // 乱序/回放帧直接丢
            byte[] iv = Arrays.copyOfRange(data, 6, 18);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, keySpec, new GCMParameterSpec(128, iv));
            c.updateAAD(frameAad(s));
            byte[] pcm = c.doFinal(data, 18, len - 18);
            lastRecvSeq = s;                          // GCM 认证通过才推进水位
            return pcm.length == FRAME_BYTES ? pcm : null;
        } catch (Throwable t) { return null; }       // 密钥不一致/篡改包静默丢弃
    }

    /** 帧序号 + MAGIC 进 AAD：改序号的包无法通过 GCM 认证，杜绝序号篡改重放 */
    private byte[] frameAad(long seq) {
        byte[] a = new byte[6];
        a[0] = MAGIC[0]; a[1] = MAGIC[1];
        for (int i = 0; i < 4; i++) a[2 + i] = (byte) (seq >>> (24 - 8 * i));
        return a;
    }

    public synchronized void stop() {
        running = false;
        try { if (socket != null) socket.close(); } catch (Throwable ignored) {}
        socket = null;
        try { if (record != null) { record.stop(); record.release(); } } catch (Throwable ignored) {}
        record = null;
        try { if (track != null) { track.stop(); track.release(); } } catch (Throwable ignored) {}
        track = null;
        try {
            // join 有上限，绝不因音频线程卡住阻塞主线程（挂断必须即时）
            if (sendThread != null) sendThread.join(300);
            if (recvThread != null) recvThread.join(300);
        } catch (Throwable ignored) {}
        sendThread = null; recvThread = null;
    }
}
