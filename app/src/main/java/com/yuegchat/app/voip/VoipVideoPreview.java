package com.yuegchat.app.voip;

import android.content.Context;
import android.hardware.Camera;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.widget.FrameLayout;
import android.widget.TextView;

import com.yuegchat.app.ui.UiKit;

/**
 * 1.0.53 · 视频通话的本机摄像头预览（视频通话与语音通话形态分开）。
 *
 * 边界写清楚：当前工程的 VoIP 音频面是 AES-256-GCM 逐帧认证的 UDP 直连，
 * 没有视频编码/传输通道，所以这里做的是「本机摄像头画面 + 明确的通道提示」，
 * 不假装对端视频画面已经送达。视频通话页有独立画面区、切换/关闭摄像头按钮，
 * 语音通话页不加载摄像头、不申请相机权限 —— 这才是「语音是语音、视频是视频」。
 *
 * 全部用 try/catch 包裹：任何机型上 Camera1 打开失败都退回占位说明，绝不影响音频。
 */
public final class VoipVideoPreview {

    private final FrameLayout root;
    private final SurfaceView surface;
    private final TextView hint;
    private Camera camera;
    private int facing = Camera.CameraInfo.CAMERA_FACING_FRONT;
    private boolean on = false;

    public VoipVideoPreview(Context c, int heightPx) {
        root = new FrameLayout(c);
        root.setBackground(UiKit.round(0xFF101624, 16, c));
        surface = new SurfaceView(c);
        root.addView(surface, new FrameLayout.LayoutParams(-1, heightPx));
        hint = UiKit.text(c, "视频画面 · 本机摄像头预览\n（对端视频编码通道未启用，加密音频通话正常）",
                11, UiKit.TEXT_SUB);
        hint.setPadding(UiKit.dp(c, 10), UiKit.dp(c, 8), UiKit.dp(c, 10), UiKit.dp(c, 8));
        hint.setBackgroundColor(0xAA0A0E17);
        FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(-1, -2);
        hp.gravity = android.view.Gravity.BOTTOM;
        root.addView(hint, hp);
        try {
            surface.getHolder().addCallback(new SurfaceHolder.Callback() {
                @Override public void surfaceCreated(SurfaceHolder h) { start(); }
                @Override public void surfaceChanged(SurfaceHolder h, int f, int w, int hh) {}
                @Override public void surfaceDestroyed(SurfaceHolder h) { stop(); }
            });
        } catch (Throwable ignored) {}
    }

    public FrameLayout view() { return root; }

    public boolean isOn() { return on; }

    /** 打开本机摄像头预览；权限/硬件/占用失败返回 false，页面退回占位 */
    public boolean start() {
        if (on) return true;
        try {
            if (android.os.Build.VERSION.SDK_INT >= 23
                    && root.getContext().checkSelfPermission(android.Manifest.permission.CAMERA)
                            != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                hint.setText("视频画面 · 需相机权限（加密音频通话不受影响）");
                return false;
            }
            int n = Camera.getNumberOfCameras();
            if (n <= 0) { hint.setText("本机无可用摄像头 · 加密音频通话正常"); return false; }
            int idx = findCamera(facing);
            if (idx < 0) { idx = 0; facing = Camera.CameraInfo.CAMERA_FACING_BACK; }
            camera = Camera.open(idx);
            camera.setDisplayOrientation(90);
            camera.setPreviewDisplay(surface.getHolder());
            camera.startPreview();
            on = true;
            hint.setText("视频画面 · 本机摄像头预览\n（对端视频编码通道未启用，加密音频通话正常）");
            return true;
        } catch (Throwable t) {
            stop();
            try { hint.setText("摄像头暂不可用 · 加密音频通话正常"); } catch (Throwable ignored) {}
            return false;
        }
    }

    public void stop() {
        try { if (camera != null) { camera.stopPreview(); camera.release(); } }
        catch (Throwable ignored) {}
        camera = null; on = false;
    }

    /** 切换前/后摄像头，返回新朝向文案 */
    public String switchCamera() {
        stop();
        facing = facing == Camera.CameraInfo.CAMERA_FACING_FRONT
                ? Camera.CameraInfo.CAMERA_FACING_BACK : Camera.CameraInfo.CAMERA_FACING_FRONT;
        start();
        return facing == Camera.CameraInfo.CAMERA_FACING_FRONT ? "前置摄像头" : "后置摄像头";
    }

    public void setHint(String s) { try { hint.setText(s); } catch (Throwable ignored) {} }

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
}
