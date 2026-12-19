package com.yuegchat.app.utils;

import android.app.Activity;
import android.content.Intent;

import com.yuegchat.app.core.Router;
import com.yuegchat.app.data.DataHub;
import com.yuegchat.app.database.DatabaseHelper;
import com.yuegchat.app.net.Handshake;
import com.yuegchat.app.ui.UiKit;

/**
 * 二维码统一解析器 + 动作执行：解决「扫出来没有效果」。
 *
 * 旧版 ScanQRActivity 硬编码 teg[0-9]{8,} 账号校验（现账号是 yg + 12 hex），
 * 且 addFriend 先查 accountExists（跨设备账号本机 users 表必然没有），
 * 导致自己生成的加好友码 100% 报「账号格式不正确 / 账号不存在」。
 *
 * 同时支持「可读文本 + 机读行」混合内容：微信 / 浏览器扫码会显示中文说明，
 * 本 App 扫一扫则遍历每一行找机读字段并真正执行动作。
 */
public final class QRIntent {

    public static final int TEXT = 0, ADD_FRIEND = 1, JOIN_GROUP = 2, LOGIN = 3,
            KEY = 4, PAY = 5, HANDSHAKE = 6, ACCOUNT = 7;

    public static final class Parsed {
        public int type = TEXT;
        public String account = "", gid = "", key = "", text = "", raw = "";
    }

    private QRIntent() {}

    public static boolean isAccount(String s) {
        return s != null && s.matches("(?i)(yg[0-9a-f]{12}|teg[0-9]{8,})");
    }

    public static boolean isGid(String s) {
        return s != null && s.matches("(?i)g[0-9]{6,12}");
    }

    /** 逐行扫描：任一行命中机读字段即可执行，其余行作为可读说明保留 */
    public static Parsed parse(String raw) {
        Parsed p = new Parsed();
        p.raw = raw == null ? "" : raw.trim();
        String[] lines = p.raw.split("\\r?\\n");
        for (String line : lines) {
            String s = line.trim();
            if (s.isEmpty()) continue;
            if (s.startsWith("YUEGCHAT_ADD:")) {
                p.type = ADD_FRIEND; p.account = s.substring(13).trim(); return p;
            }
            if (s.toLowerCase().startsWith("yuegchat://add")) {
                int i = s.indexOf("account=");
                if (i >= 0) {
                    p.account = s.substring(i + 8);
                    int amp = p.account.indexOf('&'); if (amp > 0) p.account = p.account.substring(0, amp);
                    p.type = ADD_FRIEND; return p;
                }
            }
            if (s.toLowerCase().startsWith("yuegchat://group")) {
                int i = s.indexOf("gid=");
                if (i >= 0) {
                    p.gid = s.substring(i + 4);
                    int amp = p.gid.indexOf('&'); if (amp > 0) p.gid = p.gid.substring(0, amp);
                    p.type = JOIN_GROUP; return p;
                }
            }
            if (s.startsWith("YUEGSEC:") || s.startsWith("YGE1:")) {
                if (Handshake.isOffer(s) || Handshake.isAck(s)) { p.type = HANDSHAKE; p.text = s; return p; }
                p.type = KEY; p.key = s; return p;
            }
            if (s.startsWith("YUEGCHAT:")) {
                String[] parts = s.split(":");
                if (parts.length >= 2) { p.type = LOGIN; p.account = parts[1]; return p; }
            }
            if (s.startsWith("YUEGPAY:")) { p.type = PAY; p.text = s; return p; }
            // 可读说明里的「账号：xxx」，或任意行内嵌的账号串
            if (s.contains("账号") && (s.contains("：") || s.contains(":"))) {
                String tail = s.substring(s.lastIndexOf(s.contains("：") ? "：" : ":") + 1).trim();
                if (isAccount(tail)) { p.type = ADD_FRIEND; p.account = tail; return p; }
            }
            java.util.regex.Matcher ma = java.util.regex.Pattern
                    .compile("(?i)(yg[0-9a-f]{12}|teg[0-9]{8,}|g[0-9]{6,12})")
                    .matcher(s);
            if (ma.find()) {
                String v = ma.group(1);
                if (isAccount(v)) { p.type = ADD_FRIEND; p.account = v; return p; }
                if (isGid(v)) { p.type = JOIN_GROUP; p.gid = v; return p; }
            }
        }
        p.type = TEXT; p.text = p.raw;
        return p;
    }

    /** 真正执行扫码动作；返回是否已处理 */
    public static boolean apply(final Activity a, final Parsed p) {
        if (a == null || p == null) return false;
        final String me = SessionManager.getInstance(a).getAccountId();
        try {
            switch (p.type) {
                case ADD_FRIEND:
                case ACCOUNT:
                case LOGIN: {
                    final String acc = p.account;
                    if (!isAccount(acc)) { UiKit.toast(a, "账号格式不正确：" + acc); return true; }
                    if (acc.equals(me)) { UiKit.toast(a, "这是自己的二维码"); return true; }
                    DataHub hub = DataHub.get(a);
                    hub.ensureUser(acc, "扫码好友");
                    boolean ok = hub.addFriend(acc, "扫码好友");
                    new android.app.AlertDialog.Builder(a).setTitle("扫码结果")
                            .setMessage(ok ? "已添加 " + acc + " 为好友，可直接开始聊天。"
                                           : acc + " 已是好友，可直接进入聊天。")
                            .setPositiveButton("去聊天", new android.content.DialogInterface.OnClickListener() {
                                @Override public void onClick(android.content.DialogInterface d, int w) {
                                    Intent i = new Intent(a, com.yuegchat.app.activities.ChatActivity.class);
                                    i.putExtra(DatabaseHelper.COL_FRIEND_ID, acc);
                                    i.putExtra(DatabaseHelper.COL_FRIEND_NAME, "扫码好友");
                                    a.startActivity(i);
                                }
                            }).setNegativeButton("留在扫码", null).show();
                    return true;
                }
                case JOIN_GROUP: {
                    final String gid = p.gid;
                    if (!isGid(gid)) { UiKit.toast(a, "群号格式不正确：" + gid); return true; }
                    DataHub.get(a).joinGroup(gid);
                    new android.app.AlertDialog.Builder(a).setTitle("群邀请")
                            .setMessage("已加入群 " + gid + "，可进入群聊收发消息（同一 Wi-Fi 下消息会同步）。")
                            .setPositiveButton("去群聊", new android.content.DialogInterface.OnClickListener() {
                                @Override public void onClick(android.content.DialogInterface d, int w) {
                                    Intent i = new Intent(a, com.yuegchat.app.ui.GroupChatActivity.class);
                                    i.putExtra("group_id", gid);
                                    i.putExtra("group_name", "群 " + gid);
                                    a.startActivity(i);
                                }
                            }).setNegativeButton("留在扫码", null).show();
                    return true;
                }
                case KEY: {
                    String got = SecureSession.importKeyEx(a, me, p.key);
                    if (got == null) { UiKit.toast(a, "密钥格式不正确"); return true; }
                    DataHub.get(a).ensureUser(got, "会话对象");
                    final String peer = got;
                    new android.app.AlertDialog.Builder(a).setTitle("加密会话密钥")
                            .setMessage("已与 " + peer + " 建立会话密钥（无需加好友）。\n指纹 "
                                    + SecureSession.fingerprint(SecureSession.key(a, peer)))
                            .setPositiveButton("去加密通话", new android.content.DialogInterface.OnClickListener() {
                                @Override public void onClick(android.content.DialogInterface d, int w) {
                                    Intent i = new Intent(a, com.yuegchat.app.ui.SecureCallActivity.class);
                                    i.putExtra("peer", peer); a.startActivity(i);
                                }
                            }).setNegativeButton("留在扫码", null).show();
                    return true;
                }
                case HANDSHAKE: {
                    if (Handshake.isOffer(p.text)) {
                        String peer = Handshake.accept(a, p.text);
                        if (peer == null) { UiKit.toast(a, "协商邀请解析失败"); return true; }
                        final String fp = SecureSession.fingerprint(SecureSession.key(a, peer));
                        new android.app.AlertDialog.Builder(a).setTitle("密钥协商邀请")
                                .setMessage("已与 " + peer + " 建立会话密钥。\n请与对方核对指纹：" + fp)
                                .setPositiveButton("去加密通话", new android.content.DialogInterface.OnClickListener() {
                                    @Override public void onClick(android.content.DialogInterface d, int w) {
                                        Router.go(a, com.yuegchat.app.ui.SecureCallActivity.class);
                                    }
                                }).setNegativeButton("复制确认包", new android.content.DialogInterface.OnClickListener() {
                                    @Override public void onClick(android.content.DialogInterface d, int w) {
                                        UiKit.copy(a, "确认包", Handshake.ack(a, peer));
                                    }
                                }).show();
                    } else {
                        UiKit.toast(a, Handshake.ackInfo(p.text));
                    }
                    return true;
                }
                case PAY: {
                    showText(a, "付款码（离线信息码）", p.text);
                    return true;
                }
                default:
                    showText(a, "扫码内容", p.text);
                    return true;
            }
        } catch (Throwable t) {
            com.yuegchat.app.core.AppLog.e("QRIntent.apply", t);
            UiKit.toast(a, "处理失败：" + t.getClass().getSimpleName());
            return true;
        }
    }

    private static void showText(final Activity a, String title, final String text) {
        new android.app.AlertDialog.Builder(a).setTitle(title)
                .setMessage((text == null || text.isEmpty() ? "(空内容)" : text)
                        + "\n\n本地版不联网，纯文本码只做展示与复制。")
                .setPositiveButton("复制内容", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        UiKit.copy(a, "扫码内容", text);
                    }
                }).setNegativeButton("关闭", null).show();
    }

    /** 生成「微信/浏览器能显示文本 + 本 App 能执行动作」的混合内容 */
    public static String readableAdd(String account, String name) {
        // 短可读码：微信/浏览器扫出显示中文 + 账号，本 App 扫一扫用正则提取账号执行
        // 控制在 40 字节内，ZXing 自动选低版本（模块大、任意扫码器都能读）
        String n = name == null ? "" : name;
        if (n.length() > 8) n = n.substring(0, 8);
        return "YUegChat 好友码\n" + n + "\n" + account;
    }

    public static String readableGroup(String gid) {
        return "YUegChat 群邀请\n" + gid;
    }
}
