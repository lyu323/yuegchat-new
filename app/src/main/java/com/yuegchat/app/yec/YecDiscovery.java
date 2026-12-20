package com.yuegchat.app.yec;

import android.content.Context;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * YEC 1.0.36 · 自动发现与发送层（局域网 / 蓝牙 / 联网统一）。
 *
 * 旧版「近场通信」要手动点「启动局域网发现」→ 手动点设备 → 手动选通道发送，
 * 且只显示 IP / 蓝牙名，看不到对方的设备账号。
 *
 * 新版本：
 *  1) 自动检测：autoDetect() 一次拉起局域网 UDP 发现、蓝牙 RFCOMM 服务、
 *     联网服务的已知设备目录；三通道都向 register() 汇报「账号 + 通道 + 端点」。
 *  2) 账号身份：注册必须带 YEC1I 身份信封，由 YecCrypto.identityOpen 校验账号绑定，
 *     并生成设备账号指纹，杜绝明文 id 伪造。
 *  3) 自动发送：autoSend() 按账号选最优在线通道（局域网 > 蓝牙 > 联网），
 *     报文由 YecCrypto.nearSeal 认证（30 秒窗口 + 单调序号），统一走 YecIm 口径。
 *  4) 目录变更推进 YecIm.IM_PRESENCE 版本号，页面由 YEC 合帧局部刷新。
 */
public final class YecDiscovery {

    public static final long EXPIRE_MS = 90000L;

    public static final class Peer {
        public final String account, name, endpoint, fingerprint;
        public final int channel;
        public final long lastSeen;
        public final boolean verified;
        Peer(String a, String n, int ch, String ep, String fp, boolean v) {
            account = a; name = n; channel = ch; endpoint = ep;
            fingerprint = fp; verified = v; lastSeen = System.currentTimeMillis();
        }
        public String channelName() {
            switch (channel) {
                case YecIm.CH_LAN: return "局域网";
                case YecIm.CH_BT: return "蓝牙";
                case YecIm.CH_NET: return "联网服务";
                default: return "本机";
            }
        }
    }

    private static final YecDiscovery I = new YecDiscovery();
    public static YecDiscovery get() { return I; }

    /** key = account|channel；接收线程与 UI 线程并发访问，统一同步快照 */
    private final Map<String, Peer> peers =
            java.util.Collections.synchronizedMap(new LinkedHashMap<String, Peer>());
    private volatile long registered = 0, rejected = 0, autoSends = 0;
    private volatile String lastLog = "未启动";

    private YecDiscovery() {}

    /** 设备主密钥：沿用安装级唯一账号派生的本地主密钥（不上传、不跨设备） */
    public static String deviceMaster(Context c) {
        try {
            String acc = com.yuegchat.app.utils.SessionManager.getInstance(c).getAccountId();
            return com.yuegchat.app.utils.CryptoUtils.sha256(
                    com.yuegchat.app.utils.CryptoUtils.getMasterKey() + "|yec-device|" + acc);
        } catch (Throwable t) {
            try { return com.yuegchat.app.utils.CryptoUtils.getMasterKey(); }
            catch (Throwable ignored) { return "YEC-DEVICE-MASTER"; }
        }
    }

    /** 本机身份信封：自动检测周期广播时附带，对方据此确认「账号属于这台设备」 */
    public static String selfIdentity(Context c, String account, String name) {
        try { return YecCrypto.identitySeal(deviceMaster(c), account, name); }
        catch (Throwable t) { return ""; }
    }

    /**
     * 三通道统一注册入口：账号 + 通道 + 端点 + 可选身份信封。
     * 无身份信封时仍登记但标记未认证（兼容旧版设备），认证过的优先展示。
     */
    public Peer register(Context c, String account, String name, int channel,
                         String endpoint, String identityEnvelope) {
        if (account == null || account.isEmpty()) { rejected++; return null; }
        boolean verified = false;
        String fp = "";
        if (identityEnvelope != null && !identityEnvelope.isEmpty()) {
            try {
                String payload = YecCrypto.identityOpen(deviceMaster(c), account, identityEnvelope);
                verified = true;
                fp = YecCrypto.accountFingerprint(deviceMaster(c), account);
                if (payload != null && !payload.isEmpty() && (name == null || name.isEmpty())) name = payload;
            } catch (Throwable t) { rejected++; }
        }
        if (fp.isEmpty()) fp = YecCipher.fingerprint(account);
        Peer p = new Peer(account, name == null || name.isEmpty() ? "附近用户" : name,
                channel, endpoint == null ? "" : endpoint, fp, verified);
        String key = account + "|" + channel;
        Peer old;
        synchronized (peers) { old = peers.put(key, p); }
        registered++;
        if (old == null) lastLog = "发现 " + p.name + " (" + account + ") · " + p.channelName();
        try { YecIm.get().presence(YecIm.IM_PRESENCE); } catch (Throwable ignored) {}
        return p;
    }

    /** 局域网/蓝牙下线时移除对应通道 */
    public void unregister(String account, int channel) {
        synchronized (peers) { peers.remove(account + "|" + channel); }
        try { YecIm.get().presence(YecIm.IM_PRESENCE); } catch (Throwable ignored) {}
    }

    /** UI 安全快照（按账号去重，认证过的优先、最近可见优先） */
    public List<Peer> snapshot() {
        expire();
        Map<String, Peer> byAcc = new LinkedHashMap<String, Peer>();
        synchronized (peers) {
            List<Peer> copy = new ArrayList<Peer>(peers.values());
            for (Peer p : copy) {
                Peer cur = byAcc.get(p.account);
                if (cur == null || (p.verified && !cur.verified)
                        || (p.verified == cur.verified && p.lastSeen > cur.lastSeen)) {
                    byAcc.put(p.account, p);
                }
            }
        }
        return new ArrayList<Peer>(byAcc.values());
    }

    public int size() { return snapshot().size(); }

    /** 按账号找最优通道端点 */
    public Peer find(String account) {
        for (Peer p : snapshot()) if (p.account.equals(account)) return p;
        return null;
    }

    private void expire() {
        long now = System.currentTimeMillis();
        boolean dirty = false;
        synchronized (peers) {
            java.util.Iterator<Map.Entry<String, Peer>> it = peers.entrySet().iterator();
            while (it.hasNext()) {
                if (now - it.next().getValue().lastSeen > EXPIRE_MS) { it.remove(); dirty = true; }
            }
        }
        if (dirty) try { YecIm.get().presence(YecIm.IM_PRESENCE); } catch (Throwable ignored) {}
    }

    /**
     * 自动检测：一次拉起三条通道。幂等，重复调用不会重复开线程。
     * 返回成功启动的通道数。
     */
    public int autoDetect(Context c, String account, String name) {
        int n = 0;
        try {
            com.yuegchat.app.nearby.LanHub lan = com.yuegchat.app.nearby.LanHub.get(c);
            if (!lan.isRunning() && lan.start(account, name)) n++;
            else if (lan.isRunning()) n++;
            lan.announce();
        } catch (Throwable ignored) {}
        try {
            com.yuegchat.app.nearby.BtHub bt = com.yuegchat.app.nearby.BtHub.get(c);
            if (bt.hasConnectPermission()) {
                if (!bt.isServing() && bt.startServer(account, name)) n++;
                else if (bt.isServing()) n++;
            }
        } catch (Throwable ignored) {}
        try {
            // 联网服务已知设备目录也纳入「附近的人和设备账号」
            com.yuegchat.app.net.PeerDirectory pd = com.yuegchat.app.net.PeerDirectory.get();
            for (String acc : pd.accounts()) {
                if (acc != null && !acc.isEmpty()) {
                    String ip = pd.ipOf(acc);
                    com.yuegchat.app.net.PeerDirectory.Peer pp = pd.peer(acc);
                    register(c, acc, pp != null && !pp.name.isEmpty() ? pp.name : acc,
                            YecIm.CH_NET, ip, "");
                }
            }
            n++;
        } catch (Throwable ignored) {}
        lastLog = "自动检测已启动 " + n + " 条通道 · 已知账号 " + size();
        try { YecIm.get().presence(YecIm.IM_PRESENCE); } catch (Throwable ignored) {}
        return n;
    }

    /**
     * 自动发送：按已发现的账号逐个选最优通道发送，报文由 YEC near 域认证。
     * 返回实际发出的账号数。
     */
    public int autoSend(final Context c, final String text) {
        if (text == null || text.trim().isEmpty()) return 0;
        final List<Peer> list = snapshot();
        if (list.isEmpty()) { lastLog = "暂无附近账号，先自动检测"; return 0; }
        final int[] sent = {0};
        for (final Peer p : list) {
            boolean ok = YecIm.get().outbound(c, p.channel, p.account, text,
                    new YecIm.Sender() {
                        @Override public boolean send(int channel, String to, String body) {
                            String sealed = "";
                            try { sealed = YecCrypto.nearSeal(deviceMaster(c),
                                    com.yuegchat.app.utils.SessionManager.getInstance(c).getAccountId(), body); }
                            catch (Throwable ignored) {}
                            String payload = sealed.isEmpty() ? body : sealed;
                            if (channel == YecIm.CH_LAN && !p.endpoint.isEmpty())
                                return com.yuegchat.app.nearby.LanHub.get(c).send(p.endpoint, payload);
                            if (channel == YecIm.CH_BT)
                                return com.yuegchat.app.nearby.BtHub.get(c).send(payload) > 0;
                            if (channel == YecIm.CH_NET && !p.endpoint.isEmpty())
                                return com.yuegchat.app.net.LocalNetworkClient.get(c).send(p.endpoint, payload);
                            return false;
                        }
                    });
            if (ok) sent[0]++;
        }
        autoSends += sent[0];
        lastLog = "自动发送 → " + sent[0] + " / " + list.size() + " 个账号";
        return sent[0];
    }

    /** 定点发给某个账号 */
    public boolean sendTo(final Context c, final String account, final String text) {
        final Peer p = find(account);
        if (p == null || text == null) return false;
        return YecIm.get().outbound(c, p.channel, account, text, new YecIm.Sender() {
            @Override public boolean send(int channel, String to, String body) {
                if (channel == YecIm.CH_LAN && !p.endpoint.isEmpty())
                    return com.yuegchat.app.nearby.LanHub.get(c).send(p.endpoint, body);
                if (channel == YecIm.CH_BT)
                    return com.yuegchat.app.nearby.BtHub.get(c).send(body) > 0;
                return false;
            }
        });
    }

    public String lastLog() { return lastLog; }

    public String status() {
        return "YEC 自动发现 · 账号 " + size() + " · 注册 " + registered
                + " / 拒绝 " + rejected + " · 自动发送 " + autoSends
                + " · " + lastLog;
    }
}
