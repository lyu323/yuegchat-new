package com.yuegchat.app.yec;

import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.os.Build;

/**
 * 1.0.53 · YEC 位置获取（「发送位置」无法发当前位置的根因修复）。
 *
 * 旧版"位置"格只是把本机局域网 IP 拼成一句话发出去，既不是位置也打不开地图；
 * 权限没声明、没有定位回退，用户看到的就是"无法发送当前位置"。
 *
 * 现在：ACCESS_FINE/COARSE_LOCATION → LocationManager 取最近一次定位（GPS/网络/被动），
 * 输出可读坐标 + 精度 + geo: URI；无权限/无定位/定位服务关闭时如实回退到近场地址，
 * 并明确标注「近场地址（非 GPS）」，绝不伪造坐标。
 */
public final class YecLocation {

    public static final class Fix {
        public final String label, geo, source;
        public final double lat, lon;
        public final boolean gps;
        Fix(String l, String g, String s, double la, double lo, boolean gp) {
            label = l; geo = g; source = s; lat = la; lon = lo; gps = gp;
        }
    }

    private YecLocation() {}

    public static boolean hasPermission(Context c) {
        if (c == null) return false;
        if (Build.VERSION.SDK_INT < 23) return true;
        try {
            return c.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION)
                    == PackageManager.PERMISSION_GRANTED
                || c.checkSelfPermission(android.Manifest.permission.ACCESS_COARSE_LOCATION)
                    == PackageManager.PERMISSION_GRANTED;
        } catch (Throwable t) { return false; }
    }

    /** 取最近一次定位；不阻塞、不注册持续监听（发位置是一次性动作） */
    public static Fix current(Context c) {
        if (c == null) return fallback(c);
        Context app = c.getApplicationContext();
        if (!hasPermission(app)) return fallback(app);
        try {
            LocationManager lm = (LocationManager) app.getSystemService(Context.LOCATION_SERVICE);
            if (lm == null) return fallback(app);
            String[] providers = {LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER,
                    LocationManager.PASSIVE_PROVIDER};
            Location best = null; String src = "";
            for (String p : providers) {
                try {
                    if (!lm.isProviderEnabled(p)) continue;
                    Location l = lm.getLastKnownLocation(p);
                    if (l != null && (best == null || l.getTime() > best.getTime())) { best = l; src = p; }
                } catch (SecurityException se) { return fallback(app); }
                catch (Throwable ignored) {}
            }
            if (best == null) return fallback(app);
            double la = best.getLatitude(), lo = best.getLongitude();
            String acc = best.hasAccuracy() ? "精度 " + Math.round(best.getAccuracy()) + "m" : "精度未知";
            String label = String.format(java.util.Locale.getDefault(),
                    "%.5f, %.5f · %s · %s", la, lo, acc, srcName(src));
            String geo = String.format(java.util.Locale.getDefault(),
                    "geo:%.5f,%.5f?q=%.5f,%.5f", la, lo, la, lo);
            return new Fix(label, geo, srcName(src), la, lo, true);
        } catch (Throwable t) {
            try { com.yuegchat.app.core.AppLog.e("YecLocation", t); } catch (Throwable ignored) {}
            return fallback(app);
        }
    }

    /** 无定位能力/无权限时如实回退：只给近场地址，标注非 GPS */
    private static Fix fallback(Context c) {
        String ip = "";
        try { ip = com.yuegchat.app.nearby.LanHub.get(c).localIp(); }
        catch (Throwable ignored) {}
        if (ip == null || ip.isEmpty() || "0.0.0.0".equals(ip)) ip = "本机近场地址未就绪";
        return new Fix("近场地址 " + ip + "（非 GPS · 未授予定位或无可用定位）",
                "", "近场地址回退", 0, 0, false);
    }

    private static String srcName(String s) {
        if (LocationManager.GPS_PROVIDER.equals(s)) return "GPS";
        if (LocationManager.NETWORK_PROVIDER.equals(s)) return "网络定位";
        return "被动定位";
    }

    /** 自检：不触发权限弹窗、不写状态 */
    public static boolean selfTest(Context c) {
        Fix f = current(c);
        return f != null && !f.label.isEmpty()
                && (f.gps ? f.geo.startsWith("geo:") : f.geo.isEmpty())
                && status().contains("GPS");
    }

    public static String status() {
        return "YEC 位置 · GPS/网络/被动最近定位 · 无定位回退近场地址并标注非 GPS · geo: 打开系统地图";
    }
}
