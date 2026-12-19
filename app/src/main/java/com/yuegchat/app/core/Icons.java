package com.yuegchat.app.core;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.BitmapDrawable;
import android.widget.ImageView;
import android.widget.LinearLayout;

import com.yuegchat.app.ui.UiKit;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 统一矢量图标层：全 App 用同一套 64×64 网格、同一线宽、同一圆角风格的描边图标，
 * 替代散落在各页面的 emoji / Unicode 符号（不同 ROM 渲染大小与颜色不一致）。
 * 图标在运行时按主题色绘制为 Bitmap 并缓存，无资源文件依赖。
 */
public final class Icons {

    public static final String CHAT = "chat", CONTACTS = "contacts", COMMUNITY = "community",
            MOMENTS = "moments", TERMINAL = "terminal", PROFILE = "profile",
            SETTINGS = "settings", QR = "qr", LOCK = "lock", KEY = "key",
            NETWORK = "network", BLUETOOTH = "bluetooth", GROUP = "group",
            FILE = "file", PAY = "pay", INVITE = "invite", PLUGIN = "plugin",
            COLLECTION = "collection", SHIZUKU = "shizuku", SEARCH = "search",
            ADD = "add", COPY = "copy", SHARE = "share", SCAN = "scan",
            TOOLBOX = "toolbox", TOPIC = "topic", NOTIFY = "notify",
            SECURE = "secure", SERVER = "server", BACK = "back", PHONE = "phone";

    private static final int VIEW = 64;
    private static final Map<String, String> PATHS = new HashMap<String, String>();
    private static final Map<String, Bitmap> CACHE = new HashMap<String, Bitmap>();

    static {
        // DSL: M x,y 起笔 / L x,y 连线 / O cx,cy,r 圆 / R x,y,w,h 圆角矩形 / ; 分指令
        PATHS.put(CHAT, "R 8,12,48,34; M 18,46 L 14,56 L 30,46; M 18,25 L 46,25; M 18,34 L 38,34");
        PATHS.put(CONTACTS, "O 25,24,9; O 43,26,7; M 10,48 L 14,40 L 36,40 L 40,48; M 36,48 L 40,42 L 54,42 L 56,48");
        PATHS.put(COMMUNITY, "O 32,32,22; M 10,32 L 54,32; M 32,10 L 22,20 L 22,44 L 32,54; M 32,10 L 42,20 L 42,44 L 32,54");
        PATHS.put(MOMENTS, "M 32,8 L 37,25 L 54,32 L 37,39 L 32,56 L 27,39 L 10,32 L 27,25 L 32,8");
        PATHS.put(TERMINAL, "R 8,12,48,34; M 26,46 L 38,46; M 32,46 L 32,54; M 20,54 L 44,54; M 16,22 L 24,30 L 16,38; M 28,38 L 44,38");
        PATHS.put(PROFILE, "O 32,22,10; M 12,54 L 14,42 L 50,42 L 52,54");
        PATHS.put(SETTINGS, "O 32,32,11; M 32,8 L 32,16; M 32,48 L 32,56; M 8,32 L 16,32; M 48,32 L 56,32; M 15,15 L 21,21; M 43,43 L 49,49; M 49,15 L 43,21; M 21,43 L 15,49");
        PATHS.put(QR, "R 10,10,16,16; R 38,10,16,16; R 10,38,16,16; M 32,32 L 54,32; M 32,40 L 48,40; M 32,48 L 54,48; M 38,54 L 54,54; M 54,32 L 54,54");
        PATHS.put(LOCK, "R 14,28,36,26; M 22,28 L 22,20 L 32,12 L 42,20 L 42,28; O 32,40,4; M 32,44 L 32,48");
        PATHS.put(KEY, "O 22,24,10; M 30,30 L 54,52; M 44,42 L 38,48; M 50,48 L 44,54");
        PATHS.put(NETWORK, "O 32,12,6; O 14,50,6; O 50,50,6; M 32,18 L 32,34; M 32,34 L 14,44; M 32,34 L 50,44; M 14,44 L 50,44");
        PATHS.put(BLUETOOTH, "M 22,16 L 42,48 L 32,56 L 32,8 L 42,16 L 22,48; M 42,16 L 32,24; M 22,48 L 32,40");
        PATHS.put(GROUP, "O 32,20,8; O 14,28,6; O 50,28,6; M 18,50 L 20,40 L 44,40 L 46,50; M 6,50 L 8,42 L 18,42; M 46,42 L 56,42 L 58,50");
        PATHS.put(FILE, "M 16,8 L 38,8 L 48,18 L 48,56 L 16,56 L 16,8; M 38,8 L 38,18 L 48,18; M 24,30 L 40,30; M 24,40 L 40,40");
        PATHS.put(PAY, "R 8,16,48,32; M 8,26 L 56,26; M 16,38 L 30,38; M 40,38 L 48,38");
        PATHS.put(INVITE, "O 16,32,6; O 48,14,6; O 48,50,6; M 21,29 L 43,17; M 21,35 L 43,47");
        PATHS.put(PLUGIN, "R 10,10,44,44; M 26,10 L 26,18 L 38,18 L 38,10; M 10,26 L 18,26 L 18,38 L 10,38; M 54,26 L 46,26 L 46,38 L 54,38; M 26,54 L 26,46 L 38,46 L 38,54");
        PATHS.put(COLLECTION, "M 32,10 L 39,25 L 55,27 L 43,38 L 46,54 L 32,46 L 18,54 L 21,38 L 9,27 L 25,25 L 32,10");
        PATHS.put(SHIZUKU, "M 32,8 L 46,30 L 46,44 L 32,56 L 18,44 L 18,30 L 32,8; M 24,34 L 40,34; M 24,42 L 36,42");
        PATHS.put(SEARCH, "O 28,28,16; M 40,40 L 54,54");
        PATHS.put(ADD, "M 32,12 L 32,52; M 12,32 L 52,32");
        PATHS.put(COPY, "R 12,12,30,36; M 22,12 L 22,8 L 52,8 L 52,44 L 42,44; M 42,48 L 22,48 L 22,44");
        PATHS.put(SHARE, "O 32,12,7; O 14,48,7; O 50,48,7; M 28,18 L 18,41; M 36,18 L 46,41; M 21,48 L 43,48");
        PATHS.put(SCAN, "M 8,20 L 8,8 L 20,8; M 44,8 L 56,8 L 56,20; M 56,44 L 56,56 L 44,56; M 20,56 L 8,56 L 8,44; M 8,32 L 56,32");
        PATHS.put(TOOLBOX, "R 8,22,48,30; M 24,22 L 24,14 L 40,14 L 40,22; M 8,34 L 56,34; M 28,34 L 36,34 L 36,40 L 28,40 L 28,34");
        PATHS.put(TOPIC, "M 22,10 L 18,54; M 44,10 L 40,54; M 10,24 L 54,24; M 8,42 L 52,42");
        PATHS.put(NOTIFY, "M 18,44 L 14,42 L 14,30 L 22,30 L 22,44; M 22,30 L 26,20 L 38,20 L 42,30 L 42,44 L 46,46 L 18,46; O 32,52,4");
        PATHS.put(SECURE, "M 32,8 L 52,16 L 52,34 L 32,56 L 12,34 L 12,16 L 32,8; M 24,32 L 30,38 L 42,26");
        PATHS.put(SERVER, "R 10,10,44,18; R 10,36,44,18; O 18,19,3; O 18,45,3; M 28,19 L 46,19; M 28,45 L 46,45");
        PATHS.put(BACK, "M 40,12 L 18,32 L 40,52; M 18,32 L 54,32");
        PATHS.put(PHONE, "M 16,10 L 24,14 L 22,24 L 28,28; M 36,36 L 40,42 L 50,40 L 54,48 L 48,54 L 38,50 L 26,38 L 14,26 L 10,16 L 16,10");
    }

    private Icons() {}

    /** 关键词推断图标：供批量接入与未知入口兜底 */
    public static String of(String title) {
        if (title == null) return TOOLBOX;
        String s = title.toLowerCase(Locale.US);
        if (s.contains("群") || s.contains("成员")) return GROUP;
        if (s.contains("话题") || s.contains("社区") || s.contains("动态") || s.contains("发布")) return TOPIC;
        if (s.contains("二维码") || s.contains("扫码") || s.contains("扫一扫") || s.contains("相册识别")) return QR;
        if (s.contains("加密") || s.contains("密钥") || s.contains("通话") || s.contains("安全") || s.contains("指纹")) return SECURE;
        if (s.contains("收付款") || s.contains("付款") || s.contains("钱包") || s.contains("会员")) return PAY;
        if (s.contains("传文件") || s.contains("文件")) return FILE;
        if (s.contains("邀请") || s.contains("分享")) return INVITE;
        if (s.contains("局域网") || s.contains("近场") || s.contains("联网") || s.contains("通信") || s.contains("服务")) return NETWORK;
        if (s.contains("蓝牙")) return BLUETOOTH;
        if (s.contains("插件")) return PLUGIN;
        if (s.contains("相册") || s.contains("收藏")) return COLLECTION;
        if (s.contains("终端") || s.contains("shizuku") || s.contains("脚本") || s.contains("会话") && s.contains("终端")) return TERMINAL;
        if (s.contains("设置") || s.contains("外观") || s.contains("诊断") || s.contains("关于")) return SETTINGS;
        if (s.contains("账号") || s.contains("复制我的")) return COPY;
        if (s.contains("搜索")) return SEARCH;
        if (s.contains("添加好友") || s.contains("加好友") || s.contains("创建") || s.contains("新建")) return ADD;
        if (s.contains("通知")) return NOTIFY;
        if (s.contains("工具箱")) return TOOLBOX;
        if (s.contains("我的") || s.contains("资料")) return PROFILE;
        return TOOLBOX;
    }

    /** 按主题色绘制：统一线宽 4、圆角 cap/join、抗锯齿 */
    public static Bitmap bitmap(String name, int color, int sizePx) {
        String key = name + "|" + color + "|" + sizePx;
        synchronized (CACHE) {
            Bitmap cached = CACHE.get(key);
            if (cached != null && !cached.isRecycled()) return cached;
        }
        int px = Math.max(24, sizePx);
        Bitmap b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(b);
        float scale = px / (float) VIEW;
        c.scale(scale, scale);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(color);
        p.setStrokeWidth(4.2f);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        String dsl = PATHS.get(name);
        if (dsl == null) dsl = PATHS.get(TOOLBOX);
        for (String cmd : dsl.split(";")) {
            cmd = cmd.trim();
            if (cmd.isEmpty()) continue;
            String[] t = cmd.split("\\s+");
            try {
                if (t[0].equals("O")) {
                    String[] v = t[1].split(",");
                    float cx = Float.parseFloat(v[0]), cy = Float.parseFloat(v[1]), r = Float.parseFloat(v[2]);
                    c.drawCircle(cx, cy, r, p);
                } else if (t[0].equals("R")) {
                    String[] v = t[1].split(",");
                    float x = Float.parseFloat(v[0]), y = Float.parseFloat(v[1]),
                            w = Float.parseFloat(v[2]), h = Float.parseFloat(v[3]);
                    c.drawRoundRect(new RectF(x, y, x + w, y + h), 6, 6, p);
                } else {
                    Path path = new Path();
                    boolean first = true;
                    for (int i = 0; i < t.length; i += 2) {
                        String[] v = t[i + 1].split(",");
                        float x = Float.parseFloat(v[0]), y = Float.parseFloat(v[1]);
                        if (t[i].equals("M") || first) { path.moveTo(x, y); first = false; }
                        else path.lineTo(x, y);
                    }
                    c.drawPath(path, p);
                }
            } catch (Throwable ignored) {}
        }
        synchronized (CACHE) {
            if (CACHE.size() > 160) CACHE.clear();
            CACHE.put(key, b);
        }
        return b;
    }

    public static ImageView view(Context c, String name, int sizeDp, int color) {
        ImageView iv = new ImageView(c);
        int px = UiKit.dp(c, sizeDp);
        iv.setImageDrawable(new BitmapDrawable(c.getResources(), bitmap(name, color, px)));
        iv.setLayoutParams(new LinearLayout.LayoutParams(px, px));
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        return iv;
    }

    public static ImageView view(Context c, String name, int sizeDp) {
        return view(c, name, sizeDp, UiKit.accent(c));
    }

    /** 带柔和圆形底的图标徽标，用于快捷菜单 / 工具箱 / 通信中心 */
    public static LinearLayout badge(Context c, String name, int sizeDp) {
        LinearLayout l = new LinearLayout(c);
        l.setGravity(android.view.Gravity.CENTER);
        int box = UiKit.dp(c, sizeDp + 16);
        l.setLayoutParams(new LinearLayout.LayoutParams(box, box));
        l.setBackground(UiKit.round(UiKit.C_1A00E5FF, 14, c));
        l.addView(view(c, name, sizeDp));
        return l;
    }

    public static boolean has(String name) { return PATHS.containsKey(name); }

    public static int count() { return PATHS.size(); }

    /** 主题切换后清空着色缓存 */
    public static void clearCache() { synchronized (CACHE) { CACHE.clear(); } }
}
