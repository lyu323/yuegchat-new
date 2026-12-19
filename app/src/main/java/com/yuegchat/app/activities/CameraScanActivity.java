package com.yuegchat.app.activities;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Camera;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Vibrator;
import android.view.Gravity;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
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
import com.yuegchat.app.ui.UiKit;

/**
 * 内置相机扫码（1.0.30 UI 优化）：Camera1 预览 + ZXing core 解码 QR，不依赖外部扫码应用。
 * 取景框改四角角标 + 扫描线 + 四周暗角遮罩，顶部标题栏与底部操作条统一霓虹玻璃风格。
 */
public class CameraScanActivity extends BaseActivity implements SurfaceHolder.Callback, Camera.PreviewCallback {

    private static final int REQ_CAMERA = 4101;
    public static final String EXTRA_RESULT = "SCAN_RESULT";

    private SurfaceView surface;
    private Camera camera;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final AtomicBoolean decoding = new AtomicBoolean(false);
    private final AtomicBoolean done = new AtomicBoolean(false);
    private volatile boolean surfaceReady = false;
    private boolean torch = false;
    private ValueAnimator scanAnimator;
    private TextView status, torchBtn;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { UiKit.applyImmersive(this); } catch (Throwable ignored) {}
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(0xFF05070E);
        surface = new SurfaceView(this);
        root.addView(surface, new FrameLayout.LayoutParams(-1, -1));
        surface.getHolder().addCallback(this);

        int sz = (int) (getResources().getDisplayMetrics().widthPixels * 0.72);
        int accent = UiKit.accent(this);

        // 四周暗角遮罩：四块半透明矩形围出取景区域，不改变相机预览本身
        int W = getResources().getDisplayMetrics().widthPixels;
        int H = getResources().getDisplayMetrics().heightPixels;
        int side = Math.max(0, (W - sz) / 2);
        int band = Math.max(0, (H - sz) / 2);
        addMask(root, Gravity.TOP, -1, band);
        addMask(root, Gravity.BOTTOM, -1, band);
        addMask(root, Gravity.LEFT | Gravity.CENTER_VERTICAL, side, sz);
        addMask(root, Gravity.RIGHT | Gravity.CENTER_VERTICAL, side, sz);

        FrameLayout frame = new FrameLayout(this);
        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(sz, sz);
        flp.gravity = Gravity.CENTER;
        root.addView(frame, flp);
        // 四角 L 形角标
        int arm = dp(26), thick = dp(3);
        corner(frame, Gravity.TOP | Gravity.LEFT, arm, thick, true, accent);
        corner(frame, Gravity.TOP | Gravity.LEFT, arm, thick, false, accent);
        corner(frame, Gravity.TOP | Gravity.RIGHT, arm, thick, true, accent);
        corner(frame, Gravity.TOP | Gravity.RIGHT, arm, thick, false, accent);
        corner(frame, Gravity.BOTTOM | Gravity.LEFT, arm, thick, true, accent);
        corner(frame, Gravity.BOTTOM | Gravity.LEFT, arm, thick, false, accent);
        corner(frame, Gravity.BOTTOM | Gravity.RIGHT, arm, thick, true, accent);
        corner(frame, Gravity.BOTTOM | Gravity.RIGHT, arm, thick, false, accent);
        // 扫描线
        final View scanLine = new View(this);
        GradientDrawable lg = UiKit.gradient(accent, UiKit.PURPLE, 2, this);
        scanLine.setBackground(lg);
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(sz - dp(20), dp(2));
        slp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        slp.topMargin = dp(10);
        frame.addView(scanLine, slp);
        if (UiKit.animation(this)) startScanLine(scanLine, sz);

        // 顶部标题栏
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.VERTICAL);
        bar.setBackground(UiKit.round(0xE60A0E17, 16, this));
        bar.setPadding(dp(18), dp(46), dp(18), dp(14));
        TextView title = UiKit.text(this, "扫一扫", 17, UiKit.TEXT);
        title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        bar.addView(title);
        TextView tip = UiKit.text(this, "将二维码放入取景框，自动识别 · 内置解码器无需安装扫码应用", 11, UiKit.TEXT_SUB);
        tip.setPadding(0, dp(5), 0, 0);
        bar.addView(tip);
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(-1, -2);
        blp.gravity = Gravity.TOP;
        root.addView(bar, blp);

        // 底部状态与操作条
        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setBackground(UiKit.round(0xE60A0E17, 16, this));
        bottom.setPadding(dp(18), dp(14), dp(18), dp(28));
        status = UiKit.text(this, "正在初始化相机…", 12, accent);
        bottom.addView(status);
        LinearLayout acts = new LinearLayout(this);
        acts.setOrientation(LinearLayout.HORIZONTAL);
        acts.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(-1, -2);
        alp.topMargin = dp(12);
        torchBtn = smallButton("手电筒");
        torchBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { torchOn(); }
        });
        acts.addView(torchBtn, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView close = smallButton("关闭 / 手动输入");
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { UiKit.back(CameraScanActivity.this); }
        });
        acts.addView(close, new LinearLayout.LayoutParams(0, -2, 1f));
        bottom.addView(acts, alp);
        FrameLayout.LayoutParams bblp = new FrameLayout.LayoutParams(-1, -2);
        bblp.gravity = Gravity.BOTTOM;
        root.addView(bottom, bblp);

        setContentView(root);

        if (Build.VERSION.SDK_INT >= 23
                && checkSelfPermission("android.permission.CAMERA") != PackageManager.PERMISSION_GRANTED) {
            status.setText("需要相机权限，授权后自动开始扫码");
            requestPermissions(new String[]{"android.permission.CAMERA"}, REQ_CAMERA);
        } else {
            status.setText("将二维码放入取景框，自动识别");
        }
    }

    private TextView smallButton(String s) {
        TextView t = UiKit.text(this, s, 13, UiKit.accent(this));
        t.setGravity(Gravity.CENTER);
        t.setBackground(UiKit.stroke(UiKit.accent(this), 1, 12, this));
        t.setPadding(dp(10), dp(9), dp(10), dp(9));
        UiKit.press(t);
        return t;
    }

    private void corner(FrameLayout f, int gravity, int arm, int thick, boolean horizontal, int color) {
        View v = new View(this);
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(2));
        v.setBackground(d);
        FrameLayout.LayoutParams lp = horizontal
                ? new FrameLayout.LayoutParams(arm, thick)
                : new FrameLayout.LayoutParams(thick, arm);
        lp.gravity = gravity;
        f.addView(v, lp);
    }

    private void addMask(FrameLayout root, int gravity, int w, int h) {
        if (w == 0 || h == 0) return;
        View v = new View(this);
        v.setBackgroundColor(0xA005070E);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w < 0 ? -1 : w, h);
        lp.gravity = gravity;
        root.addView(v, lp);
    }

    /** 扫描线：24fps 节流的上下往返，页面销毁时彻底清理 */
    private void startScanLine(final View line, final int box) {
        try {
            scanAnimator = ValueAnimator.ofFloat(0f, 1f);
            scanAnimator.setDuration(2600L);
            scanAnimator.setRepeatCount(ValueAnimator.INFINITE);
            scanAnimator.setRepeatMode(ValueAnimator.REVERSE);
            scanAnimator.setInterpolator(new android.view.animation.LinearInterpolator());
            final float range = box - dp(24);
            scanAnimator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(ValueAnimator a) {
                    try { line.setTranslationY(range * (Float) a.getAnimatedValue()); }
                    catch (Throwable ignored) {}
                }
            });
            scanAnimator.start();
        } catch (Throwable ignored) {}
    }

    /** 手电筒开关（相机不支持时给明确提示，不抛异常） */
    private void torchOn() {
        if (camera == null) { status.setText("相机未就绪，暂时无法开启手电筒"); return; }
        try {
            Camera.Parameters p = camera.getParameters();
            java.util.List<String> modes = p.getSupportedFlashModes();
            if (modes == null || (!modes.contains(Camera.Parameters.FLASH_MODE_TORCH)
                    && !modes.contains(Camera.Parameters.FLASH_MODE_OFF))) {
                status.setText("本机相机不支持手电筒"); return;
            }
            torch = !torch;
            p.setFlashMode(torch ? Camera.Parameters.FLASH_MODE_TORCH : Camera.Parameters.FLASH_MODE_OFF);
            camera.setParameters(p);
            torchBtn.setText(torch ? "关闭手电筒" : "手电筒");
            status.setText(torch ? "手电筒已开启" : "将二维码放入取景框，自动识别");
        } catch (Throwable t) { status.setText("手电筒开启失败，可继续正常扫码"); }
    }

    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) {
        super.onRequestPermissionsResult(c, p, r);
        if (c == REQ_CAMERA) {
            if (r.length == 0 || r[0] != PackageManager.PERMISSION_GRANTED) {
                status.setText("相机权限被拒绝，可点「关闭 / 手动输入」");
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
            status.setText("将二维码放入取景框，自动识别");
        } catch (Throwable t) {
            status.setText("相机打开失败：" + t.getClass().getSimpleName() + "，可返回手动输入");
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
        UiKit.back(CameraScanActivity.this);
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        releaseCamera();
        try { if (scanAnimator != null) scanAnimator.cancel(); } catch (Throwable ignored) {}
        scanAnimator = null;
        try { ui.removeCallbacksAndMessages(null); } catch (Throwable ignored) {}
    }

    private int dp(int v) { return UiKit.dp(this, v); }
}
