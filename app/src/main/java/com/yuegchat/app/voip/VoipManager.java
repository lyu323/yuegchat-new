package com.yuegchat.app.voip;

import android.content.Context;
import android.content.Intent;

import com.yuegchat.app.App;
import com.yuegchat.app.core.AppExecutors;
import com.yuegchat.app.utils.SecureSession;
import com.yuegchat.app.utils.SessionManager;

/**
 * VoIP 呼叫状态机（单例）：IDLE → OUTGOING/INCOMING → ACTIVE → IDLE。
 * 信令由 TransportHub 拦截后送进 onSignal；音频面由 VoipAudioEngine 管理。
 * 所有页面跳转与音频启停都收敛在这里，Activity 只做 UI 绑定，避免生命周期散落导致漏挂断。
 */
public final class VoipManager {

    public static final int IDLE = 0, OUTGOING = 1, INCOMING = 2, ACTIVE = 3;

    public interface Listener {
        void onState(int state, String info);
        void onTick(long seconds);
    }

    private static final VoipManager I = new VoipManager();
    public static VoipManager get() { return I; }

    private int state = IDLE;
    private String callId = "", peer = "", remoteAddr = "";
    private String info = "";
    private long activeAt = 0L;
    private Listener listener;
    private Runnable timeout, ticker;
    private final VoipAudioEngine audio = new VoipAudioEngine();

    private VoipManager() {}

    public synchronized int state() { return state; }
    public synchronized String peer() { return peer; }
    public synchronized String info() { return info; }
    public synchronized String callId() { return callId; }
    public synchronized long activeAt() { return activeAt; }

    public synchronized void setListener(Listener l) { listener = l; }

    /** 主叫：发 INVITE（带本机音频地址候选），30 秒无应答自动结束 */
    public void startCall(Context c, String to) {
        if (c == null || to == null || to.isEmpty()) return;
        synchronized (this) {
            if (state != IDLE) { notify(VoipSignaling.BUSY, "已在通话中"); return; }
            state = OUTGOING; peer = to; callId = VoipSignaling.newCallId();
            info = "正在呼叫…";
            remoteAddr = "";
        }
        String me = SessionManager.getInstance(c).getAccountId();
        if (!SecureSession.has(c, to)) {
            info = "未与该联系人建立加密会话密钥，对方接听后将无法解密音频";
        }
        String host = com.yuegchat.app.nearby.LanHub.get(c).localIp();
        String extra = host + ":" + VoipSignaling.AUDIO_PORT;
        VoipSignaling.send(c, to, VoipSignaling.INVITE, callId, extra);
        armTimeout(c);
        openUi(c);
        fire();
    }

    /** 收信令（已在 TransportHub 的收件线程，UI 操作统一 post 主线程） */
    public void onSignal(final Context c, String from, String payload) {
        final String[] f = VoipSignaling.parse(payload);
        if (f == null) return;
        final String type = f[0], cid = f[1], extra = f.length > 4 ? f[4] : "";
        Context ctx = c == null ? null : c.getApplicationContext();
        if (ctx == null) ctx = App.app();
        final Context app = ctx;
        synchronized (this) {
            if (VoipSignaling.INVITE.equals(type)) {
                if (state != IDLE) {
                    VoipSignaling.send(app, from, VoipSignaling.BUSY, cid, "");
                    return;
                }
                state = INCOMING; peer = from; callId = cid; remoteAddr = extra;
                info = "邀请你进行加密语音通话";
                if (!SecureSession.has(app, from)) info += "\n（尚未建立会话密钥，需先导入）";
                VoipSignaling.send(app, from, VoipSignaling.RINGING, cid, "");
                armTimeout(app);
            } else if (VoipSignaling.RINGING.equals(type)) {
                if (state == OUTGOING && cid.equals(callId)) info = "对方已收到呼叫，等待接听…";
            } else if (VoipSignaling.ACCEPT.equals(type)) {
                if (state != OUTGOING || !cid.equals(callId)) return;
                remoteAddr = extra;
                state = ACTIVE; activeAt = System.currentTimeMillis();
                info = "通话中 · 端到端加密";
                cancelTimeout();
                startAudio(app, extra);
                startTicker();
            } else if (VoipSignaling.REJECT.equals(type)) {
                if (!cid.equals(callId)) return;
                info = "对方已拒绝";
                end(app, false);
            } else if (VoipSignaling.BUSY.equals(type)) {
                if (!cid.equals(callId)) return;
                info = "对方忙";
                end(app, false);
            } else if (VoipSignaling.HANGUP.equals(type)) {
                if (!cid.equals(callId)) return;
                info = "通话已结束";
                end(app, false);
            } else return;
        }
        if (VoipSignaling.INVITE.equals(type)) openUi(app);
        fire();
    }

    /** 被叫接听：发 ACCEPT（带本机音频地址），并启动加密音频 */
    public void accept(Context c) {
        Context app = c == null ? App.app() : c.getApplicationContext();
        String cid, to, addr;
        synchronized (this) {
            if (state != INCOMING) return;
            cid = callId; to = peer; addr = remoteAddr;
            state = ACTIVE; activeAt = System.currentTimeMillis();
            info = "通话中 · 端到端加密";
            cancelTimeout();
        }
        String host = com.yuegchat.app.nearby.LanHub.get(app).localIp();
        String mine = host + ":" + VoipSignaling.AUDIO_PORT;
        VoipSignaling.send(app, to, VoipSignaling.ACCEPT, cid, mine);
        startAudio(app, addr);
        startTicker();
        fire();
    }

    public void reject(Context c) {
        Context app = c == null ? App.app() : c.getApplicationContext();
        String cid, to;
        synchronized (this) { if (state == IDLE) return; cid = callId; to = peer; }
        VoipSignaling.send(app, to, VoipSignaling.REJECT, cid, "");
        end(app, false);
    }

    public void hangup(Context c) {
        Context app = c == null ? App.app() : c.getApplicationContext();
        String cid, to;
        synchronized (this) {
            if (state == IDLE) return;
            cid = callId; to = peer;
        }
        VoipSignaling.send(app, to, VoipSignaling.HANGUP, cid, "");
        end(app, false);
    }

    /** 统一收尾：停音频、停计时、清状态，绝不残留采集线程或 UDP socket */
    private synchronized void end(Context c, boolean sendHangup) {
        cancelTimeout(); cancelTicker();
        try { audio.stop(); } catch (Throwable ignored) {}
        state = IDLE; callId = ""; remoteAddr = "";
        activeAt = 0L;
    }

    private void startAudio(Context c, String addr) {
        String key = SecureSession.key(c, peer);
        if (key.isEmpty()) {
            info = "无共享会话密钥，音频未启动（先在「加密会话密钥」导入同一密钥）";
            return;
        }
        String ip = addr; int port = VoipSignaling.AUDIO_PORT;
        try {
            int k = addr.lastIndexOf(':');
            if (k > 0) { ip = addr.substring(0, k); port = Integer.parseInt(addr.substring(k + 1)); }
        } catch (Throwable ignored) {}
        try { audio.start(c, key, ip, port); }
        catch (Throwable t) { info = "音频启动失败：" + t.getClass().getSimpleName(); }
    }

    private void armTimeout(final Context c) {
        cancelTimeout();
        final String cid = callId;
        timeout = new Runnable() { @Override public void run() {
            synchronized (VoipManager.this) {
                if (state == IDLE || !cid.equals(callId)) return;
                if (state == ACTIVE) return;
                info = "呼叫超时，已自动结束";
            }
            VoipSignaling.send(c, peer, VoipSignaling.HANGUP, cid, "");
            end(c, false); fire();
        }};
        AppExecutors.mainDelayed(timeout, VoipSignaling.RING_TIMEOUT_MS);
    }

    private void cancelTimeout() {
        if (timeout != null) { try { AppExecutors.cancel(timeout); } catch (Throwable ignored) {} timeout = null; }
    }

    private void startTicker() {
        cancelTicker();
        ticker = new Runnable() { @Override public void run() {
            if (state != ACTIVE) return;
            Listener l = listener;
            if (l != null) try { l.onTick((System.currentTimeMillis() - activeAt) / 1000L); } catch (Throwable ignored) {}
            AppExecutors.mainDelayed(this, 1000L);
        }};
        AppExecutors.mainDelayed(ticker, 1000L);
    }

    private void cancelTicker() {
        if (ticker != null) { try { AppExecutors.cancel(ticker); } catch (Throwable ignored) {} ticker = null; }
    }

    private void fire() {
        final int s; final String i;
        synchronized (this) { s = state; i = info; }
        AppExecutors.main(new Runnable() { @Override public void run() {
            Listener l = listener;
            if (l != null) try { l.onState(s, i); } catch (Throwable ignored) {}
        }});
    }

    private void notify(String type, String text) {
        info = text;
        fire();
    }

    /** 来电/去电拉起通话页：用 Application + NEW_TASK，避免持有已销毁 Activity */
    private void openUi(Context c) {
        Context app = c == null ? App.app() : c.getApplicationContext();
        if (app == null) return;
        try {
            Intent i = new Intent(app, VoipCallActivity.class);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            com.yuegchat.app.yec.YecGuard.get().guardIntent(i, "voip.incoming");
            i.putExtra("peer", peer);
            app.startActivity(i);
        } catch (Throwable t) { com.yuegchat.app.core.AppLog.e("VoipManager.openUi", t); }
    }

    public VoipAudioEngine audio() { return audio; }
}
