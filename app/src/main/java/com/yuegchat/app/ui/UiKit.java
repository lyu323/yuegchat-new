package com.yuegchat.app.ui;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * 全应用统一设计系统：色板、圆角、间距、字号缩放、沉浸式状态栏。
 * 界面仍由 Java 代码绘制（与原有 UI 源码一致），这里只提供统一的构造工具，
 * 避免各 Activity 各写一套颜色和 dp。
 */
public final class UiKit {
    public static final String PREF = "yuegchat_ui";

    // 赛博暗色色板（沿用原有主色，补齐层级）
    public static final int BG = 0xFF080A14;
    public static final int BG_DEEP = 0xFF0A0E17;
    public static final int CARD = 0xFF131729;
    public static final int CARD_2 = 0xFF1C2333;
    public static final int CARD_3 = 0xFF141A26;
    public static final int DIVIDER = 0xFF1E243F;
    public static final int CYAN = 0xFF00D8C6;
    public static final int CYAN_BRIGHT = 0xFF00E5FF;
    public static final int BLUE = 0xFF297BFF;
    public static final int PURPLE = 0xFF7C4DFF;
    public static final int ORANGE = 0xFFFF9100;
    public static final int DANGER = 0xFFFF3C4D;
    public static final int SUCCESS = 0xFF00E676;
    public static final int TEXT = 0xFFF8FBFF;
    public static final int TEXT_SUB = 0xFFB3C0D8;
    public static final int TEXT_MUTED = 0xFF868FB8;
    public static final int TEXT_FAINT = 0xFF5C6684;

    private UiKit() {}

    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    public static int dp(Context c, int v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                c.getResources().getDisplayMetrics());
    }

    /** 字号档位：0 小 / 1 标准 / 2 大 / 3 特大 */
    public static float textScale(Context c) {
        int i = prefs(c).getInt("text_scale", 1);
        switch (i) {
            case 0: return 0.90f;
            case 2: return 1.12f;
            case 3: return 1.25f;
            default: return 1.0f;
        }
    }

    public static boolean immersive(Context c) {
        return prefs(c).getBoolean("immersive", true);
    }

    public static boolean animation(Context c) {
        return prefs(c).getBoolean("animation", true);
    }

    /** 统一状态栏 / 导航栏配色，避免各页面深浅不一 */
    public static void applyImmersive(Activity a) {
        if (!immersive(a)) return;
        try {
            Window w = a.getWindow();
            if (Build.VERSION.SDK_INT >= 21) {
                w.setStatusBarColor(BG_DEEP);
                w.setNavigationBarColor(BG_DEEP);
            }
            if (Build.VERSION.SDK_INT >= 23) {
                View v = w.getDecorView();
                // 深色背景用亮色状态栏图标
                v.setSystemUiVisibility(v.getSystemUiVisibility() & ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
            }
        } catch (Throwable ignored) {}
    }

    /** 递归把字号档位应用到整棵视图树 */
    public static void applyTextScale(Context c, View root) {
        float s = textScale(c);
        if (s == 1.0f || root == null) return;
        try {
            if (root instanceof TextView) {
                TextView t = (TextView) root;
                t.setTextSize(TypedValue.COMPLEX_UNIT_PX, t.getTextSize() * s);
            }
            if (root instanceof ViewGroup) {
                ViewGroup g = (ViewGroup) root;
                for (int i = 0; i < g.getChildCount(); i++) applyTextScale(c, g.getChildAt(i));
            }
        } catch (Throwable ignored) {}
    }

    public static GradientDrawable round(int color, int radiusDp, Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    public static GradientDrawable stroke(int strokeColor, int widthDp, int radiusDp, Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(Color.TRANSPARENT);
        d.setCornerRadius(dp(c, radiusDp));
        d.setStroke(dp(c, widthDp), strokeColor);
        return d;
    }

    public static GradientDrawable gradient(int c1, int c2, int radiusDp, Context c) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{c1, c2});
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    /** 统一卡片容器 */
    public static LinearLayout card(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setBackground(round(CARD_2, 14, c));
        int p = dp(c, 14);
        l.setPadding(p, p, p, p);
        return l;
    }

    public static TextView text(Context c, String s, int sizeSp, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sizeSp);
        t.setTextColor(color);
        return t;
    }

    public static TextView title(Context c, String s) {
        TextView t = text(c, s, 16, TEXT);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    public static TextView caption(Context c, String s) {
        return text(c, s, 12, TEXT_MUTED);
    }

    /** 分组小标题 */
    public static TextView section(Context c, String s) {
        TextView t = text(c, s, 12, CYAN);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(c, 18), 0, dp(c, 8));
        return t;
    }

    /** 细分割线 */
    public static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(DIVIDER);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1));
        return v;
    }

    /** 统一设置行：标题 + 副标题 + 右侧值，自带点击反馈背景 */
    public static LinearLayout row(Context c, String title, String sub, String value,
                                   View.OnClickListener click) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        int p = dp(c, 12);
        l.setPadding(p, p, p, p);
        l.setBackground(round(CARD_2, 12, c));
        LinearLayout left = new LinearLayout(c);
        left.setOrientation(LinearLayout.VERTICAL);
        left.addView(text(c, title, 15, TEXT));
        if (sub != null && sub.length() > 0) {
            TextView st = text(c, sub, 11, TEXT_MUTED);
            st.setPadding(0, dp(c, 3), 0, 0);
            left.addView(st);
        }
        l.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (value != null) {
            TextView vt = text(c, value, 13, CYAN);
            vt.setTag("row_value");
            l.addView(vt);
        }
        if (click != null) l.setOnClickListener(click);
        return l;
    }

    /** 统一主按钮 */
    public static TextView primaryButton(Context c, String s, View.OnClickListener click) {
        TextView t = text(c, s, 15, BG_DEEP);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setBackground(gradient(CYAN, BLUE, 12, c));
        t.setPadding(dp(c, 16), dp(c, 12), dp(c, 16), dp(c, 12));
        if (click != null) t.setOnClickListener(click);
        return t;
    }

    public static void toast(Context c, String s) {
        try { Toast.makeText(c.getApplicationContext(), s, Toast.LENGTH_SHORT).show(); }
        catch (Throwable ignored) {}
    }
}
