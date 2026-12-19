package com.yuegchat.app.utils;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;

/**
 * 二维码绘制：调用 QRCode（真 QR Model 2 编码器）拿到完整模块矩阵后绘制。
 * 支持中文/UTF-8 内容、自动版本、纠错等级 H，中心 logo 缩到 1/8 边长以保证可扫。
 */
public class QRCodeGenerator {

    public static Bitmap generateQRCode(String text, int size) { return generateQRCode(text, size, true); }

    /** logo=false 输出纯净码（无中心遮挡），兼容性最好，给微信 / 浏览器 / 拍屏场景用 */
    public static Bitmap generateQRCode(String text, int size, boolean withLogo) {
        if (size < 256) size = 768;
        boolean[][] matrix = QRCode.encode(text);
        if (matrix == null) matrix = fallback(text);
        int n = matrix.length;
        // 4 模块静区（ISO/IEC 18004 要求）
        int quiet = 4;
        // 整数倍缩放、每模块至少 6px，避免 ImageView 缩放造成模块边缘插值模糊
        int scale = Math.max(6, size / (n + quiet * 2));
        int real = scale * (n + quiet * 2);
        Bitmap bmp = Bitmap.createBitmap(real, real, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(Color.WHITE);
        Paint dark = new Paint(Paint.ANTI_ALIAS_FLAG);
        // 纯黑：深蓝黑在低对比度屏、拍屏与 JPEG 压缩下更容易被二值化判错
        dark.setColor(Color.BLACK);
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                if (!matrix[y][x]) continue;
                int l = (x + quiet) * scale, t = (y + quiet) * scale;
                c.drawRect(l, t, l + scale, t + scale, dark);
            }
        }
        if (!withLogo) return bmp;
        // 中心品牌标记：缩到 1/10 边长（约 1% 面积），H 级 30% 纠错可轻松覆盖
        int logo = real / 10;
        int l = (real - logo) / 2, t = l;
        Paint white = new Paint(Paint.ANTI_ALIAS_FLAG);
        white.setColor(Color.WHITE);
        c.drawRect(l - 2, t - 2, l + logo + 2, t + logo + 2, white);
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(Color.BLACK);
        c.drawRect(l, t, l + logo, t + logo, bg);
        Paint txt = new Paint(Paint.ANTI_ALIAS_FLAG);
        txt.setColor(Color.rgb(0, 229, 255));
        txt.setTextSize(logo * 0.44f);
        txt.setTextAlign(Paint.Align.CENTER);
        txt.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD));
        c.drawText("YU", l + logo / 2f, t + logo * 0.64f, txt);
        return bmp;
    }

    /** 极端兜底：编码器异常时至少给出可见占位图，不抛异常 */
    private static boolean[][] fallback(String s) {
        boolean[][] m = new boolean[21][21];
        int h = s == null ? 0 : s.hashCode();
        for (int y = 0; y < 21; y++) for (int x = 0; x < 21; x++)
            m[y][x] = ((h + x * 31 + y * 17) & 7) < 3;
        return m;
    }
}
