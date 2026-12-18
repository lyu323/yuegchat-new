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

    public static Bitmap generateQRCode(String text, int size) {
        if (size < 64) size = 512;
        boolean[][] matrix = QRCode.encode(text);
        if (matrix == null) matrix = fallback(text);
        int n = matrix.length;
        // 4 模块静区（ISO/IEC 18004 要求）
        int quiet = 4;
        int scale = Math.max(1, size / (n + quiet * 2));
        int real = scale * (n + quiet * 2);
        Bitmap bmp = Bitmap.createBitmap(real, real, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(bmp);
        c.drawColor(Color.WHITE);
        Paint dark = new Paint(Paint.ANTI_ALIAS_FLAG);
        dark.setColor(Color.rgb(10, 14, 23));
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                if (!matrix[y][x]) continue;
                int l = (x + quiet) * scale, t = (y + quiet) * scale;
                c.drawRect(l, t, l + scale, t + scale, dark);
            }
        }
        // 中心品牌标记：缩小到 1/8，靠 H 级纠错抵消遮挡
        int logo = real / 8;
        int l = (real - logo) / 2, t = l;
        Paint white = new Paint(Paint.ANTI_ALIAS_FLAG);
        white.setColor(Color.WHITE);
        c.drawRect(l - 4, t - 4, l + logo + 4, t + logo + 4, white);
        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        bg.setColor(Color.rgb(10, 14, 23));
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
