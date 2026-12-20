package com.yuegchat.app.voip;

import android.Manifest;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.yuegchat.app.core.BaseActivity;
import com.yuegchat.app.core.Icons;
import com.yuegchat.app.ui.UiKit;
import com.yuegchat.app.utils.ProfileStore;

/**
 * 加密语音 / 视频通话界面（1.0.53 形态分离）：来电 / 去电 / 通话中三态，
 * 状态全部来自 VoipManager，Activity 只渲染，不持有呼叫生命周期。
 */
public class VoipCallActivity extends BaseActivity implements VoipManager.Listener {

    private static final int REQ_AUDIO = 8801, REQ_CAMERA = 8802;
    private TextView stateText, timerText, nameText, audioText;
    private LinearLayout incomingRow, activeRow, videoRow;
    private LinearLayout muteBtn, speakerBtn;
    private VoipVideoPreview preview;
    private String peer = "";
    private boolean autoFinishing = false, video = false, diagExpanded = false;
    /** 1.0.54：对端解密帧 → 画面区（引擎已 post 主线程） */
    private final VoipVideoEngine.FrameListener frameListener = new VoipVideoEngine.FrameListener() {
        @Override public void onFrame(android.graphics.Bitmap b) {
            if (preview != null) try { preview.onRemoteFrame(b); } catch (Throwable ignored) {}
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { UiKit.applyImmersive(this); } catch (Throwable ignored) {}
        peer = getIntent().getStringExtra("peer");
        if (peer == null || peer.isEmpty()) peer = VoipManager.get().peer();
        VoipManager mgr = VoipManager.get();

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(UiKit.BG);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        int p = UiKit.dp(this, 20);
        box.setPadding(p, UiKit.dp(this, 40), p, UiKit.dp(this, 36));
        sv.addView(box, new ScrollView.LayoutParams(-1, -2));
        setContentView(sv);

        // 1.0.53：形态由 INVITE/ACCEPT 的 extra 第 4 段决定，主叫与被叫一致
        video = getIntent().getBooleanExtra("video", VoipManager.get().isVideoCall());
        TextView title = UiKit.text(this, video ? "加密视频通话" : "加密语音通话",
                15, video ? com.yuegchat.app.yec.YecUiContract.VIDEO
                          : com.yuegchat.app.yec.YecUiContract.VOICE);
        title.setPadding(0, 0, 0, UiKit.dp(this, 18));
        box.addView(title);
        // 1.0.53：视频通话有独立画面区与摄像头控制；语音通话完全不碰相机
        if (video) {
            preview = new VoipVideoPreview(this, UiKit.dp(this, 190));
            LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(-1, -2);
            vp.bottomMargin = UiKit.dp(this, 14);
            box.addView(preview.view(), vp);
            // 1.0.54：Surface 就绪即把画面区交给视频面；来电先本机预览，接通自动挂网络
            try {
                preview.holder().addCallback(new android.view.SurfaceHolder.Callback() {
                    @Override public void surfaceCreated(android.view.SurfaceHolder h) {
                        ensureCameraThenPreview();
                    }
                    @Override public void surfaceChanged(android.view.SurfaceHolder h, int f, int w, int hh) {}
                    @Override public void surfaceDestroyed(android.view.SurfaceHolder h) {}
                });
            } catch (Throwable ignored) {}
            videoRow = new LinearLayout(this);
            videoRow.setOrientation(LinearLayout.HORIZONTAL);
            videoRow.addView(smallBtn("切换摄像头", com.yuegchat.app.yec.YecUiContract.VIDEO,
                    new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (preview == null) return;
                    String f = preview.switchCamera();
                    UiKit.toast(VoipCallActivity.this, f);
                }
            }), half());
            videoRow.addView(smallBtn("关闭/重开画面", com.yuegchat.app.yec.YecUiContract.MORE,
                    new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (preview == null) return;
                    VoipVideoEngine ve = VoipManager.get().video();
                    if (ve.isEnabled()) {
                        ve.setEnabled(false);
                        preview.setLocalVisible(false);
                        preview.setHint("本机画面已关闭 · 加密音频与对端画面继续");
                    } else {
                        ve.setEnabled(true);
                        preview.setLocalVisible(true);
                        ensureCameraThenPreview();
                    }
                }
            }), half());
            box.addView(videoRow);
        }

        ImageView avatar = new ImageView(this);
        int av = UiKit.dp(this, 92);
        android.graphics.Bitmap ab = null;
        try {
            ProfileStore.Profile pr = ProfileStore.get(this, peer);
            if (pr != null) ab = ProfileStore.avatarBitmap(pr.avatar, av * 2);
        } catch (Throwable ignored) {}
        if (ab != null) avatar.setImageBitmap(ab);
        else avatar.setImageDrawable(new android.graphics.drawable.BitmapDrawable(
                getResources(), Icons.bitmap(Icons.PROFILE, UiKit.accent(this), av)));
        avatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
        avatar.setBackground(UiKit.stroke(UiKit.accent(this), 2, 46, this));
        box.addView(avatar, new LinearLayout.LayoutParams(av, av));

        // 1.0.53：备注名全局生效，通话页与会话列表/资料弹窗同源
        nameText = UiKit.text(this,
                com.yuegchat.app.yec.YecDisplayName.of(this, peer,
                        ProfileStore.displayName(this, peer)), 20, UiKit.TEXT);
        nameText.setTypeface(Typeface.DEFAULT_BOLD);
        nameText.setSingleLine(true);
        nameText.setEllipsize(android.text.TextUtils.TruncateAt.END);
        nameText.setGravity(Gravity.CENTER_HORIZONTAL);
        nameText.setPadding(0, UiKit.dp(this, 18), 0, 0);
        box.addView(nameText);

        stateText = UiKit.text(this, "", 13, UiKit.SUCCESS);
        stateText.setGravity(Gravity.CENTER_HORIZONTAL);
        stateText.setPadding(0, UiKit.dp(this, 12), 0, 0);
        box.addView(stateText);

        timerText = UiKit.text(this, "", 15, UiKit.accent(this));
        timerText.setGravity(Gravity.CENTER_HORIZONTAL);
        timerText.setPadding(0, UiKit.dp(this, 8), 0, 0);
        box.addView(timerText);

        // 1.0.45：音频收发诊断，没声音时可直接看出卡在采集/发送/接收/解密哪一段
        // 1.0.53：诊断默认一行摘要，点击才展开全文（图一刷屏的一大坨重复文本）
        audioText = UiKit.text(this, "音频诊断：等待启动 · 点击展开", 10, UiKit.TEXT_SUB);
        audioText.setGravity(Gravity.CENTER_HORIZONTAL);
        audioText.setPadding(0, UiKit.dp(this, 8), 0, 0);
        audioText.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                diagExpanded = !diagExpanded; renderDiag();
            }
        });
        box.addView(audioText);

        LinearLayout note = UiKit.card(this);
        note.addView(UiKit.text(this,
                "端到端加密 · AES-256-GCM 逐帧认证\n"
              + "复用会话密钥，经 HKDF 派生通话密钥；乱序/回放/篡改帧直接丢弃\n"
              + "音频走局域网 UDP 直连，跨网络需先建立可达地址", 11, UiKit.TEXT_SUB));
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-1, -2);
        nlp.topMargin = UiKit.dp(this, 28);
        box.addView(note, nlp);

        // 来电：拒绝 / 接听
        incomingRow = new LinearLayout(this);
        incomingRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(-1, -2);
        ilp.topMargin = UiKit.dp(this, 34);
        incomingRow.addView(circleBtn(Icons.CLOSE, "拒绝", 0xFFFF3C4D, new View.OnClickListener() {
            @Override public void onClick(View v) { VoipManager.get().reject(VoipCallActivity.this); UiKit.back(VoipCallActivity.this); }
        }), half());
        incomingRow.addView(circleBtn(Icons.PHONE, "接听", UiKit.SUCCESS, new View.OnClickListener() {
            @Override public void onClick(View v) { ensureAudioThenAccept(); }
        }), half());
        box.addView(incomingRow, ilp);

        // 去电/通话中：静音 / 免提 / 挂断
        activeRow = new LinearLayout(this);
        activeRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(-1, -2);
        alp.topMargin = UiKit.dp(this, 34);
        speakerBtn = circleBtn(Icons.GLOBE, "音频输出", UiKit.accent(this), new View.OnClickListener() {
            @Override public void onClick(View v) {
                VoipAudioEngine a = VoipManager.get().audio();
                String route = a.cycleAudioRoute(VoipCallActivity.this);
                setBtnLabel(speakerBtn, route);
                UiKit.toast(VoipCallActivity.this, "已切换到：" + route);
                render(VoipManager.get().state(), VoipManager.get().info());
            }
        });
        muteBtn = circleBtn("🔇", "静音", UiKit.accent(this), new View.OnClickListener() {
            @Override public void onClick(View v) {
                VoipAudioEngine a = VoipManager.get().audio();
                a.setMuted(!a.isMuted());
                setBtnLabel(muteBtn, a.isMuted() ? "取消静音" : "静音");
                setBtnIcon(muteBtn, a.isMuted() ? "🎙" : "🔇");
                UiKit.toast(VoipCallActivity.this, a.isMuted() ? "已静音" : "已恢复麦克风");
            }
        });
        activeRow.addView(muteBtn, third());
        activeRow.addView(speakerBtn, third());
        activeRow.addView(circleBtn(Icons.PHONE, "挂断", 0xFFFF3C4D, new View.OnClickListener() {
            @Override public void onClick(View v) { VoipManager.get().hangup(VoipCallActivity.this); UiKit.back(VoipCallActivity.this); }
        }), third());
        box.addView(activeRow, alp);

        mgr.setListener(this);
        render(mgr.state(), mgr.info());
        if (video && mgr.state() == VoipManager.ACTIVE) ensureCameraThenPreview();
        // 1.0.46：主叫端此前从不申请麦克风权限（只有被叫点「接听」时才申请），
        // 通话接通后 AudioRecord 静默返回负值 → 双方都没有声音。现在进页即申请。
        ensureAudioPermission();
    }

    private void ensureAudioPermission() {
        if (Build.VERSION.SDK_INT >= 23
                && checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                        != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_AUDIO);
        } else {
            VoipManager.get().retryAudio(this);
        }
    }

    private LinearLayout.LayoutParams half() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        lp.leftMargin = UiKit.dp(this, 8); lp.rightMargin = UiKit.dp(this, 8);
        return lp;
    }

    private LinearLayout.LayoutParams third() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        lp.leftMargin = UiKit.dp(this, 4); lp.rightMargin = UiKit.dp(this, 4);
        return lp;
    }

    private LinearLayout circleBtn(String icon, String label, int color, View.OnClickListener click) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        l.setBackground(UiKit.round(UiKit.CARD, 18, this));
        l.setPadding(UiKit.dp(this, 8), UiKit.dp(this, 14), UiKit.dp(this, 8), UiKit.dp(this, 12));
        if (Icons.has(icon)) {
            ImageView iv = Icons.view(this, icon, 24, color);
            iv.setTag("icon");
            l.addView(iv);
        } else {
            TextView ei = UiKit.text(this, icon, 22, color);
            ei.setGravity(Gravity.CENTER);
            ei.setTag("icon");
            l.addView(ei);
        }
        TextView t = UiKit.text(this, label, 12, UiKit.TEXT_SUB);
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        t.setPadding(0, UiKit.dp(this, 8), 0, 0);
        l.addView(t);
        l.setOnClickListener(click);
        UiKit.press(l);
        return l;
    }

    private void setBtnLabel(LinearLayout btn, String text) {
        if (btn != null && btn.getChildCount() > 1 && btn.getChildAt(1) instanceof TextView)
            ((TextView) btn.getChildAt(1)).setText(text);
    }

    private void setBtnIcon(LinearLayout btn, String icon) {
        if (btn == null || btn.getChildCount() == 0) return;
        View v = btn.getChildAt(0);
        if (v == null || !"icon".equals(v.getTag())) return;
        if (v instanceof TextView) try { ((TextView) v).setText(icon); } catch (Throwable ignored) {}
    }

    private LinearLayout smallBtn(String label, int color, View.OnClickListener click) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER);
        l.setBackground(UiKit.round(UiKit.CARD, 14, this));
        l.setPadding(UiKit.dp(this, 8), UiKit.dp(this, 10), UiKit.dp(this, 8), UiKit.dp(this, 10));
        l.addView(UiKit.text(this, label, 12, color));
        l.setOnClickListener(click);
        UiKit.press(l);
        return l;
    }

    private void ensureCameraThenPreview() {
        if (preview == null || !video) return;
        if (android.os.Build.VERSION.SDK_INT >= 23
                && checkSelfPermission(Manifest.permission.CAMERA)
                        != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAMERA);
            return;
        }
        try {
            VoipManager.get().attachVideo(preview.holder(), frameListener);
            VoipVideoEngine ve = VoipManager.get().video();
            if (!ve.isRunning()) preview.setHint("摄像头不可用 · 加密音频通话不受影响");
            else if (VoipManager.get().state() == VoipManager.ACTIVE)
                preview.setHint("画面已接通 · " + ve.status());
        } catch (Throwable t) { preview.setHint("视频面未就绪 · 加密音频通话正常"); }
    }

    /** 一行摘要 / 展开全文，避免诊断文本把通话页刷成一大坨 */
    private void renderDiag() {
        if (audioText == null) return;
        try {
            String d = VoipManager.get().audioDiag();
            String st = VoipManager.get().audio().status();
            String vd = video ? "\n" + VoipManager.get().video().status() : "";
            if (diagExpanded) audioText.setText("音视频诊断（点击收起）：\n" + d + "\n" + st + vd);
            else {
                String brief = st.length() > 46 ? st.substring(0, 46) + "…" : st;
                audioText.setText("音视频诊断：" + brief + " · 点击展开");
            }
        } catch (Throwable ignored) {}
    }

    private void ensureAudioThenAccept() {
        if (Build.VERSION.SDK_INT >= 23
                && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_AUDIO);
            return;
        }
        VoipManager.get().accept(this);
    }

    @Override public void onRequestPermissionsResult(int code, String[] perms, int[] res) {
        super.onRequestPermissionsResult(code, perms, res);
        if (code == REQ_CAMERA) {
            if (res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) ensureCameraThenPreview();
            else if (preview != null) preview.setHint("相机权限未授予 · 加密音频通话正常");
            return;
        }
        if (code == REQ_AUDIO) {
            boolean granted = res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED;
            if (VoipManager.get().state() == VoipManager.INCOMING) {
                if (granted) VoipManager.get().accept(this);
                else {
                    UiKit.toast(this, "麦克风权限被拒绝，无法进行语音通话");
                    VoipManager.get().reject(this);
                    UiKit.back(this);
                }
            } else {
                // 去电/通话中授权完成：立刻重试拉起音频，不再等下次呼叫
                if (granted) { VoipManager.get().retryAudio(this); UiKit.toast(this, "麦克风已授权，正在恢复音频"); }
                else UiKit.toast(this, "麦克风权限被拒绝，通话将没有声音");
            }
        }
    }

    private void render(int state, String info) {
        if (stateText == null) return;
        boolean incoming = state == VoipManager.INCOMING;
        incomingRow.setVisibility(incoming ? View.VISIBLE : View.GONE);
        activeRow.setVisibility(incoming ? View.GONE : View.VISIBLE);
        stateText.setText(info == null ? "" : info);
        if (state == VoipManager.ACTIVE && video && preview != null) try {
            ensureCameraThenPreview();
        } catch (Throwable ignored) {}
        renderDiag();
        stateText.setTextColor(state == VoipManager.ACTIVE
                ? (video ? com.yuegchat.app.yec.YecUiContract.VIDEO
                         : com.yuegchat.app.yec.YecUiContract.VOICE)
                : UiKit.TEXT_SUB);
        if (state == VoipManager.ACTIVE) timerText.setText(fmt(0));
        else timerText.setText("");
        if (state == VoipManager.IDLE) timerText.setText("");
    }

    private String fmt(long sec) {
        return String.format("%02d:%02d", sec / 60, sec % 60);
    }

    @Override public void onState(int state, String info) {
        render(state, info);
        // 1.0.48：对端挂断后不再定格在「通话已结束」页，短暂显示结果后自动返回上一页
        if (state == VoipManager.IDLE && VoipManager.get().consumeRemoteEnd() && !autoFinishing) {
            autoFinishing = true;
            try {
                com.yuegchat.app.core.AppExecutors.mainDelayed(new Runnable() {
                    @Override public void run() {
                        if (!isFinishing()) UiKit.back(VoipCallActivity.this);
                    }
                }, 900L);
            } catch (Throwable ignored) {
                UiKit.back(VoipCallActivity.this);
            }
        }
    }
    @Override public void onTick(long seconds) {
        if (timerText != null) timerText.setText(fmt(seconds));
        renderDiag();
    }

    @Override protected void onResume() {
        super.onResume();
        VoipManager.get().setListener(this);
        // 1.0.35：状态渲染也走帧预算合帧，避免恢复时叠加一帧重绘
        com.yuegchat.app.yec.YecDispatcher.get().schedule("voip-render",
                com.yuegchat.app.yec.YecDispatcher.CRITICAL,
                new Runnable() { @Override public void run() {
                    render(VoipManager.get().state(), VoipManager.get().info());
                }});
    }
    @Override protected void onDestroy() {
        if (video) try { VoipManager.get().video().setEnabled(false); }
        catch (Throwable ignored) {}
        VoipManager.get().setListener(null); super.onDestroy();
    }

    @Override public void onBackPressed() {
        if (VoipManager.get().state() != VoipManager.IDLE) VoipManager.get().hangup(this);
        UiKit.back(this);
    }
}
