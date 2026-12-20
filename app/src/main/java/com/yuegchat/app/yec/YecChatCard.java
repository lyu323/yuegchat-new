package com.yuegchat.app.yec;

import android.content.Context;
import android.util.Base64;

import org.json.JSONObject;

import java.nio.charset.Charset;

/**
 * 1.0.53 · YEC 聊天结构化卡片（红包 / 转账 / 位置 / 收款码）。
 *
 * 微信/QQ 的红包、转账、位置都是会话内的专用卡片气泡，而不是跳到钱包页或
 * 把 base64 码文当普通文字显示（图三那一大段 YUEGPAY2:… 就是后者）。
 *
 * 本类只定义「展示层报文」：YECC1:<base64url(JSON)>，走既有 YecSend.submit /
 * MessageCodec 加密落库 / Envelope 多通道 / ACK 台账，不引入新传输通道。
 * 真实资金动作仍由 TransferLedger + YECT1 到账通知闭环（不重复记账）。
 *
 * 报文做 canonical base64 校验与字段限额，任何非法内容都不会渲染成乱码。
 */
public final class YecChatCard {

    public static final String PREFIX = "YECC1:";
    public static final String T_REDPACK = "redpack", T_TRANSFER = "transfer",
            T_LOCATION = "location", T_PAYCODE = "paycode";

    private static final Charset UTF8 = Charset.forName("UTF-8");

    public static final class Info {
        public final String type, title, sub, extra;
        public final long fen;
        Info(String t, String ti, String s, String e, long f) {
            type = t; title = ti; sub = s; extra = e; fen = f;
        }
    }

    private YecChatCard() {}

    /** 编码：字段限额 + URL_SAFE 无 padding，解析侧做 canonical 校验 */
    public static String encode(String type, String title, String sub, String extra, long fen) {
        if (type == null || type.isEmpty()) return "";
        try {
            JSONObject o = new JSONObject();
            o.put("v", 1).put("t", cut(type, 16))
             .put("ti", cut(title == null ? "" : title, 40))
             .put("s", cut(sub == null ? "" : sub, 120))
             .put("e", cut(extra == null ? "" : extra, 200))
             .put("f", Math.max(0L, Math.min(fen, 100000000L)));
            return PREFIX + Base64.encodeToString(o.toString().getBytes(UTF8),
                    Base64.URL_SAFE | Base64.NO_WRAP);
        } catch (Throwable t) { return ""; }
    }

    /** 解析：非本前缀/非规范编码/版本不符/缺类型 → null，交给上层收敛成占位符 */
    public static Info decode(String body) {
        if (body == null || !body.startsWith(PREFIX)) return null;
        String p = body.substring(PREFIX.length());
        if (p.isEmpty()) return null;
        try {
            byte[] b = Base64.decode(p, Base64.URL_SAFE);
            if (!Base64.encodeToString(b, Base64.URL_SAFE | Base64.NO_WRAP).equals(p)) return null;
            JSONObject o = new JSONObject(new String(b, UTF8));
            if (o.optInt("v", 0) != 1) return null;
            String t = o.optString("t", "");
            if (!T_REDPACK.equals(t) && !T_TRANSFER.equals(t)
                    && !T_LOCATION.equals(t) && !T_PAYCODE.equals(t)) return null;
            return new Info(t, o.optString("ti", ""), o.optString("s", ""),
                    o.optString("e", ""), o.optLong("f", 0L));
        } catch (Throwable t) { return null; }
    }

    /** 会话列表/通知/搜索里显示的可读摘要（不暴露 base64） */
    public static String summary(String body) {
        Info i = decode(body);
        if (i == null) return "";
        if (T_REDPACK.equals(i.type)) return "[红包] " + i.sub;
        if (T_TRANSFER.equals(i.type)) return "[转账] ¥" + yuan(i.fen);
        if (T_LOCATION.equals(i.type)) return "[位置] " + i.sub;
        return "[收款码]";
    }

    public static String yuan(long fen) {
        return String.format(java.util.Locale.getDefault(), "%.2f", fen / 100.0);
    }

    private static String cut(String s, int n) {
        if (s == null) return "";
        return s.length() > n ? s.substring(0, n) : s;
    }

    /** 卡片配色沿用 YEC UI 契约口径（钱包橙 / 位置青 / 红包红） */
    public static int colorOf(String type) {
        if (T_REDPACK.equals(type)) return YecUiContract.FAIL;
        if (T_TRANSFER.equals(type) || T_PAYCODE.equals(type)) return YecUiContract.MORE;
        return YecUiContract.MEDIA;
    }

    /** 位置点开用系统地图 geo:，绝不把私有路径外发 */
    public static boolean openMap(Context c, String extra) {
        try {
            String q = extra == null ? "" : extra.trim();
            if (q.isEmpty()) return false;
            android.content.Intent i = new android.content.Intent(
                    android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse(q.startsWith("geo:") ? q : "geo:0,0?q=" + q));
            i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
            return true;
        } catch (Throwable t) { return false; }
    }

    /** 自检：编码往返 + 篡改拒绝 + 摘要不泄漏 base64 */
    public static boolean selfTest() {
        String s = encode(T_TRANSFER, "转账", "给你", "no", 12345L);
        Info i = decode(s);
        return i != null && T_TRANSFER.equals(i.type) && i.fen == 12345L
                && summary(s).equals("[转账] ¥123.45")
                && decode(s + "A") == null
                && decode("YECC1:!!!") == null
                && encode(T_LOCATION, "位置", "23.1,113.2", "geo:23.1,113.2", 0L)
                        .startsWith(PREFIX)
                && colorOf(T_REDPACK) == YecUiContract.FAIL
                && status().contains("红包/转账/位置");
    }

    public static String status() {
        return "YEC 聊天卡片 · 红包/转账/位置/收款码 · canonical 校验 · ACK 台账同源";
    }
}
