package com.yuegchat.app.activities;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.hardware.Camera;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Vibrator;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.Result;
import com.google.zxing.common.HybridBinarizer;

import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import com.yuegchat.app.core.BaseActivity;

/** 内置相机扫码：Camera1 预览 + ZXing core 解码 QR，不依赖任何外部扫码应用。 */
public class CameraScanActivity extends BaseActivity implements SurfaceHolder.Callback, Camera.PreviewCallback {

    private static final int REQ_CAMERA = 4101;
    public static final String EXTRA_RESULT = "SCAN_RESULT";

    private SurfaceView surface;
    private Camera camera;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final AtomicBoolean decoding = new AtomicBoolean(false);
    private final AtomicBoolean done = new AtomicBoolean(false);
    private volatile boolean surfaceReady = false;
    private TextView status;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { com.yuegchat.app.ui.UiKit.applyImmersive(this); } catch (Throwable ignored) {}
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF080A14);
        surface = new SurfaceView(this);
        root.addView(surface, new FrameLayout.LayoutParams(-1, -1));
        surface.getHolder().addCallback(this);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setBackgroundColor(0xAA080A14);
        bar.setPadding(dp(20), dp(46), dp(20), dp(20));
        status = new TextView(this);
        status.setText("将二维码放入取景框，自动识别");
        status.setTextColor(0xFF69F0AE);
        status.setTextSize(15f);
        bar.addView(status);
        TextView tip = new TextView(this);
        tip.setText("内置解码器 · 无需安装扫码应用 · 支持任意 QR Code");
        tip.setTextColor(0xFFB3C0D8);
        tip.setTextSize(11f);
        tip.setPadding(0, dp(6), 0, 0);
        bar.addView(tip);
        TextView close = new TextView(this);
        close.setText("✕  关闭");
        close.setTextColor(0xFF00E5FF);
        close.setTextSize(15f);
        close.setPadding(0, dp(16), 0, 0);
        close.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { com.yuegchat.app.ui.UiKit.back(com.yuegchat.app.App.foreground()); } });
        bar.addView(close);
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(-1, -2);
        blp.gravity = android.view.Gravity.TOP;
        root.addView(bar, blp);

        // 取景框
        TextView frame = new TextView(this);
        frame.setBackground(com.yuegchat.app.ui.UiKit.stroke(0xFF69F0AE, 2, 18, this));
        int sz = (int) (getResources().getDisplayMetrics().widthPixels * 0.72);
        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(sz, sz);
        flp.gravity = android.view.Gravity.CENTER;
        root.addView(frame, flp);
        setContentView(root);

        if (Build.VERSION.SDK_INT >= 23
                && checkSelfPermission("android.permission.CAMERA") != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.CAMERA"}, REQ_CAMERA);
        }
    }

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) {
        super.onRequestPermissionsResult(c, p, r);
        if (c == REQ_CAMERA) {
            if (r.length == 0 || r[0] != PackageManager.PERMISSION_GRANTED) {
                status.setText("相机权限被拒绝，可返回用「手动输入扫描结果」");
            } else if (surfaceReady) openCamera();
        }
    }

    @Override public void surfaceCreated(SurfaceHolder h) { surfaceReady = true; openCamera(); }
    @Override public void surfaceChanged(SurfaceHolder h, int f, int w, int hh) {
        if (camera != null) { try { camera.stopPreview(); } catch (Throwable ignored) {} startPreview(); }
    }
    @Override public void surfaceDestroyed(SurfaceHolder h) { surfaceReady = false; releaseCamera(); }

    private void openCamera() {
        if (camera != null || !surfaceReady) return;
        if (Build.VERSION.SDK_INT >= 23
                && checkSelfPermission("android.permission.CAMERA") != PackageManager.PERMISSION_GRANTED) return;
        try {
            camera = Camera.open();
            camera.setDisplayOrientation(90);
            camera.setPreviewDisplay(surface.getHolder());
            Camera.Parameters p = camera.getParameters();
            if (p.getSupportedFocusModes() != null && p.getSupportedFocusModes()
                    .contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE))
                p.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
            camera.setParameters(p);
            startPreview();
        } catch (Throwable t) {
            status.setText("相机打开失败：" + t.getClass().getSimpleName() + "，可用手动输入");
            releaseCamera();
        }
    }

    private void startPreview() {
        if (camera == null) return;
        try {
            camera.setPreviewCallback(this);
            camera.startPreview();
            camera.setOneShotPreviewCallback(this);
        } catch (Throwable t) {
            status.setText("预览失败：" + t.getClass().getSimpleName());
        }
    }

    private void releaseCamera() {
        try {
            if (camera != null) { camera.setPreviewCallback(null); camera.stopPreview(); camera.release(); }
        } catch (Throwable ignored) {}
        camera = null;
    }

    @Override public void onPreviewFrame(final byte[] data, final Camera cam) {
        if (done.get() || !decoding.compareAndSet(false, true)) {
            try { if (cam != null) cam.setOneShotPreviewCallback(this); } catch (Throwable ignored) {}
            return;
        }
        final Camera.Size size;
        try { size = cam.getParameters().getPreviewSize(); }
        catch (Throwable t) { decoding.set(false); return; }
        final byte[] copy = data == null ? null : data.clone();
        new Thread(new Runnable() {
            @Override public void run() {
                String out = null;
                try {
                    if (copy != null && size != null) out = decode(copy, size.width, size.height);
                } catch (Throwable ignored) {}
                final String result = out;
                ui.post(new Runnable() {
                    @Override public void run() {
                        decoding.set(false);
                        if (result != null) { success(result); return; }
                        try { if (cam != null) cam.setOneShotPreviewCallback(CameraScanActivity.this); }
                        catch (Throwable ignored) {}
                    }
                });
            }
        }, "qr-decode").start();
    }

    /** 先按原始 NV21 解，再按竖屏旋转 90° 解一次，兼容不同预览方向 */
    private String decode(byte[] data, int w, int h) {
        Map<DecodeHintType, Object> hints = new EnumMap<DecodeHintType, Object>(DecodeHintType.class);
        hints.put(DecodeHintType.POSSIBLE_FORMATS, java.util.Collections.singletonList(BarcodeFormat.QR_CODE));
        hints.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
        MultiFormatReader reader = new MultiFormatReader();
        reader.setHints(hints);
        String r = tryDecode(reader, data, w, h);
        if (r != null) return r;
        byte[] rot = rotate90(data, w, h);
        if (rot != null) {
            try { reader.reset(); } catch (Throwable ignored) {}
            return tryDecode(reader, rot, h, w);
        }
        return null;
    }

    private String tryDecode(MultiFormatReader reader, byte[] data, int w, int h) {
        try {
            PlanarYUVLuminanceSource src = new PlanarYUVLuminanceSource(data, w, h, 0, 0, w, h, false);
            Result res = reader.decodeWithState(new BinaryBitmap(new HybridBinarizer(src)));
            return res == null ? null : res.getText();
        } catch (Throwable t) { return null; }
    }

    private static byte[] rotate90(byte[] src, int w, int h) {
        if (src == null || w <= 0 || h <= 0) return null;
        try {
            byte[] out = new byte[src.length];
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    out[x * h + (h - y - 1)] = src[y * w + x];
                }
            }
            return out;
        } catch (Throwable t) { return null; }
    }

    private void success(String text) {
        if (!done.compareAndSet(false, true)) return;
        status.setText("已识别：" + text);
        try {
            Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null) v.vibrate(80);
        } catch (Throwable ignored) {}
        Intent i = new Intent();
        i.putExtra(EXTRA_RESULT, text);
        setResult(RESULT_OK, i);
        releaseCamera();
        com.yuegchat.app.ui.UiKit.back(com.yuegchat.app.App.foreground());
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        releaseCamera();
        try { ui.removeCallbacksAndMessages(null); } catch (Throwable ignored) {}
    }

    private int dp(int v) { return com.yuegchat.app.ui.UiKit.dp(this, v); }
}
