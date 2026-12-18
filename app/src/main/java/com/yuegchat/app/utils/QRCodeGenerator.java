package com.yuegchat.app.utils;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import androidx.core.view.ViewCompat;
import androidx.recyclerview.widget.ItemTouchHelper;
import java.lang.reflect.Array;

/* loaded from: /home/runner/work/yuegchat/yuegchat/unpacked/YUegChat_1_0_1-beatyu_7z/YUegChat_1.0.1-beatyu/classes.dex */
public class QRCodeGenerator {
    private static boolean isFinder(int i, int i2, int i3) {
        int i4;
        return (i < 8 && i2 < 8) || (i >= (i4 = i3 - 8) && i2 < 8) || (i < 8 && i2 >= i4);
    }

    public static Bitmap generateQRCode(String str, int i) {
        int i2;
        int i3;
        int i4;
        boolean[][] encodeMatrix = encodeMatrix(str);
        int length = encodeMatrix.length;
        int i5 = i / (length + 8);
        Bitmap createBitmap = Bitmap.createBitmap(i, i, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(createBitmap);
        canvas.drawColor(-1);
        Paint paint = new Paint();
        paint.setColor(Color.rgb(10, 14, 23));
        paint.setAntiAlias(true);
        int i6 = (i - (length * i5)) / 2;
        drawFinder(canvas, i6, i6, i5);
        int i7 = ((length - 7) * i5) + i6;
        drawFinder(canvas, i7, i6, i5);
        drawFinder(canvas, i6, i7, i5);
        int i8 = 0;
        while (i8 < length) {
            int i9 = 0;
            while (i9 < length) {
                if (!isFinder(i9, i8, length) && encodeMatrix[i8][i9]) {
                    i2 = i9;
                    i3 = i8;
                    i4 = i6;
                    canvas.drawRect(i6 + (i9 * i5) + 1, i6 + (i8 * i5) + 1, (i6 + ((i9 + 1) * i5)) - 1, (i6 + ((i8 + 1) * i5)) - 1, paint);
                } else {
                    i2 = i9;
                    i3 = i8;
                    i4 = i6;
                }
                i9 = i2 + 1;
                i8 = i3;
                i6 = i4;
            }
            i8++;
        }
        int i10 = i / 5;
        int i11 = (i - i10) / 2;
        Paint paint2 = new Paint();
        paint2.setColor(-1);
        float f = i11 - 4;
        int i12 = i11 + i10;
        float f2 = i12 + 4;
        canvas.drawRect(f, f, f2, f2, paint2);
        paint2.setColor(ViewCompat.MEASURED_STATE_MASK);
        float f3 = i11 - 2;
        float f4 = i12 + 2;
        canvas.drawRect(f3, f3, f4, f4, paint2);
        paint2.setColor(Color.rgb(10, 14, 23));
        float f5 = i11;
        float f6 = i12;
        canvas.drawRect(f5, f5, f6, f6, paint2);
        Paint paint3 = new Paint();
        paint3.setColor(Color.rgb(0, 229, 255));
        float f7 = i10;
        paint3.setTextSize(f7 / 3.0f);
        paint3.setTextAlign(Paint.Align.CENTER);
        paint3.setFakeBoldText(true);
        paint3.setAntiAlias(true);
        canvas.drawText("YU", (f7 / 2.0f) + f5, f5 + (f7 * 0.65f), paint3);
        return createBitmap;
    }

    private static void drawFinder(Canvas canvas, int i, int i2, int i3) {
        Paint paint = new Paint();
        paint.setColor(ViewCompat.MEASURED_STATE_MASK);
        int i4 = i3 * 7;
        canvas.drawRect(i, i2, i + i4, i2 + i4, paint);
        paint.setColor(-1);
        canvas.drawRect(i + i3, i2 + i3, (i + i4) - i3, (i2 + i4) - i3, paint);
        paint.setColor(ViewCompat.MEASURED_STATE_MASK);
        int i5 = i3 * 2;
        canvas.drawRect(i + i5, i2 + i5, (i + i4) - i5, (i2 + i4) - i5, paint);
    }

    private static boolean[][] encodeMatrix(String str) {
        byte[] bytes;
        int i;
        try {
            bytes = str.getBytes("UTF-8");
        } catch (Exception unused) {
            bytes = str.getBytes();
        }
        int i2 = 21;
        while (true) {
            i = i2 * i2;
            if (i >= (bytes.length * 8) + ItemTouchHelper.Callback.DEFAULT_DRAG_ANIMATION_DURATION || i2 >= 41) {
                break;
            }
            i2 += 4;
        }
        boolean[][] zArr = (boolean[][]) Array.newInstance((Class<?>) boolean.class, i2, i2);
        int length = bytes.length;
        int i3 = 0;
        for (int i4 = 15; i4 >= 0 && i3 < i; i4--) {
            int i5 = i3 / i2;
            int i6 = i3 % i2;
            if (!isFinder(i6, i5, i2)) {
                zArr[i5][i6] = ((length >> i4) & 1) == 1;
            }
            i3++;
        }
        for (byte b : bytes) {
            for (int i7 = 7; i7 >= 0; i7--) {
                while (true) {
                    if (i3 < i) {
                        int i8 = i3 / i2;
                        int i9 = i3 % i2;
                        if (isFinder(i9, i8, i2)) {
                            i3++;
                        } else {
                            zArr[i8][i9] = ((b >> i7) & 1) == 1;
                            i3++;
                        }
                    }
                }
            }
        }
        return zArr;
    }
}
