package com.yuegchat.app.ui;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.yuegchat.app.core.AppLog;
import com.yuegchat.app.core.Icons;
import com.yuegchat.app.core.Router;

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
    public static int CYAN = 0xFF00D8C6;
    public static int CYAN_BRIGHT = 0xFF00E5FF;
    public static int BLUE = 0xFF297BFF;
    public static int PURPLE = 0xFF7C4DFF;
    public static final int ORANGE = 0xFFFF9100;
    public static final int DANGER = 0xFFFF3C4D;
    public static final int SUCCESS = 0xFF00E676;
    public static final int TEXT = 0xFFF8FBFF;
    public static final int TEXT_SUB = 0xFFB3C0D8;
    public static final int TEXT_MUTED = 0xFF868FB8;
    public static final int TEXT_FAINT = 0xFF5C6684;

    // ---- 统一色板：由 applyTheme 按主题色档位动态设定主色 ----
    public static int C_00D8C6 = 0xFF00D8C6;
    public static int C_00E5FF = 0xFF00E5FF;
    public static int C_00E676 = 0xFF00E676;
    public static int C_00F0FF = 0xFF00F0FF;
    public static int C_080A14 = 0xFF080A14;
    public static int C_0A0A12 = 0xFF0A0A12;
    public static int C_0A0E17 = 0xFF0A0E17;
    public static int C_0F1A2B = 0xFF0F1A2B;
    public static int C_111520 = 0xFF111520;
    public static int C_141A26 = 0xFF141A26;
    public static int C_152238 = 0xFF152238;
    public static int C_1A00D8C6 = 0x1A00D8C6;
    public static int C_1A00E5FF = 0x1A00E5FF;
    public static int C_1A00F0FF = 0x1A00F0FF;
    public static int C_1A7C4DFF = 0x1A7C4DFF;
    public static int C_1AFF2A48 = 0x1AFF2A48;
    public static int C_1C2333 = 0xFF1C2333;
    public static int C_1E2838 = 0xFF1E2838;
    public static int C_1E3355 = 0xFF1E3355;
    public static int C_2200E5FF = 0x2200E5FF;
    public static int C_22FFFFFF = 0x22FFFFFF;
    public static int C_2A2F3D = 0xFF2A2F3D;
    public static int C_3300E5FF = 0x3300E5FF;
    public static int C_33FFFFFF = 0x33FFFFFF;
    public static int C_4400E5FF = 0x4400E5FF;
    public static int C_445566 = 0xFF445566;
    public static int C_44FFFFFF = 0x44FFFFFF;
    public static int C_6600E5FF = 0x6600E5FF;
    public static int C_66FFFFFF = 0x66FFFFFF;
    public static int C_7788AA = 0xFF7788AA;
    public static int C_7887A3 = 0xFF7887A3;
    public static int C_7C4DFF = 0xFF7C4DFF;
    public static int C_868FB8 = 0xFF868FB8;
    public static int C_A1B4D8 = 0xFFA1B4D8;
    public static int C_B0D8E0 = 0xFFB0D8E0;
    public static int C_B3FFFFFF = 0xB3FFFFFF;
    public static int C_E0FFFFFF = 0xE0FFFFFF;
    public static int C_E4EDF8 = 0xFFE4EDF8;
    public static int C_E6F7FA = 0xFFE6F7FA;
    public static int C_F0FDFF = 0xFFF0FDFF;
    public static int C_FF2A48 = 0xFFFF2A48;
    public static int C_FF5252 = 0xFFFF5252;
    public static int C_FF9100 = 0xFFFF9100;
    public static int C_FFD700 = 0xFFFFD700;
    public static int C_FFFFFF = 0xFFFFFFFF;

    /** 按主题色档位刷新主色，设置中心切换后调用（随后 recreate 当前页） */
    public static final int ACCENT_COUNT = 6;
    public static final int RADIUS_COUNT = 4;

    public static void applyTheme(Context c) {
        int a = prefs(c).getInt("accent", 0) % ACCENT_COUNT;
        // 先恢复默认青蓝色板
        CYAN = 0xFF00D8C6; CYAN_BRIGHT = 0xFF00E5FF; BLUE = 0xFF297BFF; PURPLE = 0xFF7C4DFF;
        C_00D8C6 = 0xFF00D8C6;
        C_00E5FF = 0xFF00E5FF;
        C_00E676 = 0xFF00E676;
        C_00F0FF = 0xFF00F0FF;
        C_080A14 = 0xFF080A14;
        C_0A0A12 = 0xFF0A0A12;
        C_0A0E17 = 0xFF0A0E17;
        C_0F1A2B = 0xFF0F1A2B;
        C_111520 = 0xFF111520;
        C_141A26 = 0xFF141A26;
        C_152238 = 0xFF152238;
        C_1A00D8C6 = 0x1A00D8C6;
        C_1A00E5FF = 0x1A00E5FF;
        C_1A00F0FF = 0x1A00F0FF;
        C_1A7C4DFF = 0x1A7C4DFF;
        C_1AFF2A48 = 0x1AFF2A48;
        C_1C2333 = 0xFF1C2333;
        C_1E2838 = 0xFF1E2838;
        C_1E3355 = 0xFF1E3355;
        C_2200E5FF = 0x2200E5FF;
        C_22FFFFFF = 0x22FFFFFF;
        C_2A2F3D = 0xFF2A2F3D;
        C_3300E5FF = 0x3300E5FF;
        C_33FFFFFF = 0x33FFFFFF;
        C_4400E5FF = 0x4400E5FF;
        C_445566 = 0xFF445566;
        C_44FFFFFF = 0x44FFFFFF;
        C_6600E5FF = 0x6600E5FF;
        C_66FFFFFF = 0x66FFFFFF;
        C_7788AA = 0xFF7788AA;
        C_7887A3 = 0xFF7887A3;
        C_7C4DFF = 0xFF7C4DFF;
        C_868FB8 = 0xFF868FB8;
        C_A1B4D8 = 0xFFA1B4D8;
        C_B0D8E0 = 0xFFB0D8E0;
        C_B3FFFFFF = 0xB3FFFFFF;
        C_E0FFFFFF = 0xE0FFFFFF;
        C_E4EDF8 = 0xFFE4EDF8;
        C_E6F7FA = 0xFFE6F7FA;
        C_F0FDFF = 0xFFF0FDFF;
        C_FF2A48 = 0xFFFF2A48;
        C_FF5252 = 0xFFFF5252;
        C_FF9100 = 0xFFFF9100;
        C_FFD700 = 0xFFFFD700;
        C_FFFFFF = 0xFFFFFFFF;
        if (a == 1) { // 霓虹紫
            C_00E5FF = 0xFFB388FF;
            C_00F0FF = 0xFFC9A7FF;
            C_00D8C6 = 0xFFA56EFF;
            C_3300E5FF = 0x33B388FF;
            C_1A00E5FF = 0x1AB388FF;
            C_4400E5FF = 0x44B388FF;
            C_2200E5FF = 0x22B388FF;
            C_7C4DFF = 0xFFFF9100;
            C_6600E5FF = 0x66B388FF;
        } else if (a == 2) { // 荧光绿
            C_00E5FF = 0xFF69F0AE;
            C_00F0FF = 0xFFB9F6CA;
            C_00D8C6 = 0xFF00E676;
            C_3300E5FF = 0x3369F0AE;
            C_1A00E5FF = 0x1A69F0AE;
            C_4400E5FF = 0x4469F0AE;
            C_2200E5FF = 0x2269F0AE;
            C_7C4DFF = 0xFF00B0FF;
            C_6600E5FF = 0x6669F0AE;
        } else if (a == 3 || a == 4 || a == 5) {
            int main, bright, dim, grad;
            if (a == 3) { main = 0xFFFF80AB; bright = 0xFFFFB2C6; dim = 0xFFFF4081; grad = 0xFFFF9100; } // 樱粉
            else if (a == 4) { main = 0xFFFFB74D; bright = 0xFFFFD54F; dim = 0xFFFF9100; grad = 0xFFFF5252; } // 琥珀橙
            else { main = 0xFF40C4FF; bright = 0xFF80D8FF; dim = 0xFF00B0FF; grad = 0xFF7C4DFF; } // 冰蓝
            C_00E5FF = main; C_00F0FF = bright; C_00D8C6 = dim;
            C_3300E5FF = (0x33000000) | (main & 0xFFFFFF);
            C_1A00E5FF = (0x1A000000) | (main & 0xFFFFFF);
            C_4400E5FF = (0x44000000) | (main & 0xFFFFFF);
            C_2200E5FF = (0x22000000) | (main & 0xFFFFFF);
            C_6600E5FF = (0x66000000) | (main & 0xFFFFFF);
            C_7C4DFF = grad;
        }
        CYAN = C_00D8C6; CYAN_BRIGHT = C_00E5FF; PURPLE = C_7C4DFF;
        BLUE = (a == 1) ? 0xFFFF9100 : (a == 3 ? 0xFFFF5252 : 0xFF297BFF);
        try { Icons.clearCache(); } catch (Throwable ignored) {}
        com.yuegchat.app.core.RefreshBus.emit(com.yuegchat.app.core.RefreshBus.THEME);
    }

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

    /** 主题强调色档位：0 青蓝 / 1 紫 / 2 绿 / 3 樱粉 / 4 琥珀 / 5 冰蓝 */
    public static int accent(Context c) {
        int i = prefs(c).getInt("accent", 0) % ACCENT_COUNT;
        switch (i) {
            case 1: return 0xFFA56EFF;
            case 2: return SUCCESS;
            case 3: return 0xFFFF4081;
            case 4: return 0xFFFF9100;
            case 5: return 0xFF00B0FF;
            default: return 0xFF00D8C6;
        }
    }

    public static int accentBright(Context c) {
        int i = prefs(c).getInt("accent", 0) % ACCENT_COUNT;
        switch (i) {
            case 1: return 0xFF9C7BFF;
            case 2: return 0xFF69F0AE;
            case 3: return 0xFFFF80AB;
            case 4: return 0xFFFFB74D;
            case 5: return 0xFF40C4FF;
            default: return CYAN_BRIGHT;
        }
    }

    public static String accentName(Context c) {
        int i = prefs(c).getInt("accent", 0) % ACCENT_COUNT;
        switch (i) {
            case 1: return "霓虹紫";
            case 2: return "荧光绿";
            case 3: return "樱花粉";
            case 4: return "琥珀橙";
            case 5: return "冰川蓝";
            default: return "赛博青蓝";
        }
    }

    public static String radiusName(Context c) {
        int i = prefs(c).getInt("radius", 1) % RADIUS_COUNT;
        switch (i) { case 0: return "紧凑"; case 2: return "圆润"; case 3: return "胶囊"; default: return "标准"; }
    }

    private static float radiusScale(Context c) {
        int i = prefs(c).getInt("radius", 1) % RADIUS_COUNT;
        switch (i) { case 0: return 0.55f; case 2: return 1.45f; case 3: return 2.0f; default: return 1.0f; }
    }

    public static String textScaleName(Context c) {
        int i = prefs(c).getInt("text_scale", 1);
        switch (i) { case 0: return "小"; case 2: return "大"; case 3: return "特大"; default: return "标准"; }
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
        d.setCornerRadius(dp(c, (int) (radiusDp * radiusScale(c))));
        return d;
    }

    public static GradientDrawable stroke(int strokeColor, int widthDp, int radiusDp, Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(Color.TRANSPARENT);
        d.setCornerRadius(dp(c, (int) (radiusDp * radiusScale(c))));
        d.setStroke(dp(c, widthDp), strokeColor);
        return d;
    }

    public static GradientDrawable gradient(int c1, int c2, int radiusDp, Context c) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{c1, c2});
        d.setCornerRadius(dp(c, (int) (radiusDp * radiusScale(c))));
        return d;
    }

    /** 统一卡片容器 */
    public static LinearLayout card(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable d = round(CARD_2, 16, c);
        d.setStroke(1, C_1E3355);
        l.setBackground(d);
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
        TextView t = text(c, "▍ " + s, 12, accent(c));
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
        int p = dp(c, 14);
        l.setPadding(p, dp(c, 13), p, dp(c, 13));
        GradientDrawable d = round(CARD_2, 14, c);
        d.setStroke(1, C_1E3355);
        l.setBackground(d);
        LinearLayout left = new LinearLayout(c);
        left.setOrientation(LinearLayout.VERTICAL);
        TextView tt = text(c, title, 15, TEXT);
        tt.setTypeface(Typeface.DEFAULT_BOLD);
        left.addView(tt);
        if (sub != null && sub.length() > 0) {
            TextView st = text(c, sub, 11, TEXT_MUTED);
            st.setPadding(0, dp(c, 4), 0, 0);
            left.addView(st);
        }
        l.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (value != null) {
            TextView vt = text(c, value, 13, accent(c));
            vt.setTag("row_value");
            vt.setPadding(dp(c, 8), 0, dp(c, 4), 0);
            l.addView(vt);
        }
        if (click != null) {
            TextView arrow = text(c, "›", 20, accent(c));
            l.addView(arrow);
            l.setOnClickListener(click); press(l);
        }
        return l;
    }

    /** 与 row 同签名的图标行重载：图标按标题语义自动推断，便于全 App 统一接入 */
    public static LinearLayout iconRow(Context c, String title, String sub, String value,
                                       View.OnClickListener click) {
        return iconRow(c, Icons.of(title), title, sub, value, click);
    }

    /** 统一图标行：左侧矢量图标徽标 + 标题 + 副标题 + 右侧值，全 App 图标口径一致 */
    public static LinearLayout iconRow(Context c, String icon, String title, String sub,
                                       String value, View.OnClickListener click) {
        LinearLayout l = row(c, title, sub, value, click);
        String name = (icon != null && Icons.has(icon)) ? icon : Icons.of(title);
        ImageView iv = Icons.view(c, name, 20);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                dp(c, 20), dp(c, 20));
        lp.rightMargin = dp(c, 12);
        iv.setLayoutParams(lp);
        l.addView(iv, 0);
        return l;
    }

    /** 统一主按钮 */
    public static TextView primaryButton(Context c, String s, View.OnClickListener click) {
        TextView t = text(c, s, 15, BG_DEEP);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setBackground(gradient(CYAN, BLUE, 12, c));
        t.setPadding(dp(c, 16), dp(c, 13), dp(c, 16), dp(c, 13));
        if (click != null) { t.setOnClickListener(click); press(t); }
        return t;
    }

    /** 统一按压反馈：按下时轻微变暗并缩放，抬起恢复 */
    public static void press(final View v) {
        if (v == null) return;
        try {
            v.setOnTouchListener(new View.OnTouchListener() {
                public boolean onTouch(View x, android.view.MotionEvent e) {
                    if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                        x.setAlpha(0.72f); x.setScaleX(0.98f); x.setScaleY(0.98f);
                    } else if (e.getAction() == android.view.MotionEvent.ACTION_UP
                            || e.getAction() == android.view.MotionEvent.ACTION_CANCEL) {
                        x.setAlpha(1.0f); x.setScaleX(1.0f); x.setScaleY(1.0f);
                    }
                    return false;
                }
            });
        } catch (Throwable ignored) {}
    }

    /** 统一空状态占位 */
    public static LinearLayout empty(Context c, String icon, String title, String sub) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER);
        l.setPadding(dp(c, 24), dp(c, 48), dp(c, 24), dp(c, 48));
        if (icon != null && Icons.has(icon)) {
            ImageView v = Icons.view(c, icon, 34, TEXT_FAINT);
            LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(c, 34), dp(c, 34));
            v.setLayoutParams(ilp);
            l.addView(v);
        } else {
            TextView i = text(c, icon, 34, TEXT); i.setGravity(Gravity.CENTER); l.addView(i);
        }
        TextView t = text(c, title, 15, TEXT); t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(c, 12), 0, 0); l.addView(t);
        TextView d = text(c, sub, 12, TEXT_MUTED); d.setGravity(Gravity.CENTER);
        d.setPadding(0, dp(c, 6), 0, 0); l.addView(d);
        return l;
    }

    /** 统一页面顶栏：返回 + 标题 + 副标题 */
    public static LinearLayout header(Context c, String title, String sub, View.OnClickListener back) {
        LinearLayout h = new LinearLayout(c);
        h.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable d = round(CARD_2, 18, c);
        d.setStroke(1, C_1A00E5FF);
        h.setBackground(d);
        h.setPadding(dp(c, 18), dp(c, 20), dp(c, 18), dp(c, 20));
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout backBox = new LinearLayout(c);
        backBox.setOrientation(LinearLayout.HORIZONTAL);
        backBox.setGravity(Gravity.CENTER_VERTICAL);
        backBox.addView(Icons.view(c, Icons.BACK, 16, accent(c)));
        TextView b = text(c, "返回", 14, accent(c));
        b.setPadding(dp(c, 4), 0, 0, 0);
        backBox.addView(b);
        if (back != null) { backBox.setOnClickListener(back); press(backBox); }
        r.addView(backBox);
        TextView t = text(c, title, 21, TEXT);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(dp(c, 14), 0, 0, 0);
        r.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        String ic = Icons.of(title);
        if (!Icons.TOOLBOX.equals(ic)) r.addView(Icons.view(c, ic, 22, accent(c)));
        h.addView(r);
        if (sub != null && sub.length() > 0) {
            TextView sd = text(c, sub, 12, TEXT_MUTED);
            sd.setPadding(0, dp(c, 8), 0, 0);
            h.addView(sd);
        }
        return h;
    }

    /** 统一页面骨架：ScrollView + 竖向内容容器 + 统一顶栏，调用方 setContentView(s.scroll) */
    public static class Screen {
        public android.widget.ScrollView scroll;
        public LinearLayout box;
    }

    public static Screen screen(final Activity a, String title, String sub) {
        Screen s = new Screen();
        s.scroll = new android.widget.ScrollView(a);
        s.scroll.setBackgroundColor(BG);
        s.box = new LinearLayout(a);
        s.box.setOrientation(LinearLayout.VERTICAL);
        int p = dp(a, 16);
        s.box.setPadding(p, dp(a, 20), p, dp(a, 40));
        s.scroll.addView(s.box, new android.widget.ScrollView.LayoutParams(-1, -2));
        s.box.addView(header(a, title, sub, new View.OnClickListener() {
            @Override public void onClick(View v) { Router.back(a); }
        }));
        a.setContentView(s.scroll);
        return s;
    }

    /** 复制文本到剪贴板（系统服务，不联网） */
    public static void copy(Context c, String label, String s) {
        try {
            android.content.ClipboardManager cm = (android.content.ClipboardManager)
                    c.getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(android.content.ClipData.newPlainText(label, s));
            toast(c, "已复制：" + label);
        } catch (Throwable t) { toast(c, "复制失败"); }
    }

    /**
     * 统一返回：无论从哪里进来（快捷菜单 / 通知 / 崩溃恢复），都回到主页而不是退出 App。
     * 旧版二级页一律 finish()，当页面是 task 根（通知、NEW_TASK 启动）时按返回直接回桌面，
     * 就是「一返回就关闭」。这里显式把 HomeActivity 拉回栈顶。
     */
    public static void back(Activity a) {
        if (a == null || a.isFinishing()) return;
        try {
            if (a.isTaskRoot()) {
                android.content.Intent i = new android.content.Intent(a,
                        com.yuegchat.app.activities.HomeActivity.class);
                i.addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP
                        | android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP);
                a.startActivity(i);
            }
            a.finish();
        } catch (Throwable t) { AppLog.e("UiKit.back", t); try { a.finish(); } catch (Throwable ignored) {} }
        try { if (animation(a)) a.overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out); }
        catch (Throwable ignored) {}
    }

    /** 统一页面跳转：带动效偏好 */
    public static void go(Activity a, Class<?> cls) { Router.go(a, cls); }

    /** Android 13+ 通知权限 */
    public static boolean notificationGranted(Context c) {
        if (Build.VERSION.SDK_INT < 33) return true;
        try { return c.checkSelfPermission("android.permission.POST_NOTIFICATIONS") == PackageManager.PERMISSION_GRANTED; }
        catch (Throwable t) { return false; }
    }

    public static void toast(Context c, String s) {
        try { Toast.makeText(c.getApplicationContext(), s, Toast.LENGTH_SHORT).show(); }
        catch (Throwable ignored) {}
    }
}
