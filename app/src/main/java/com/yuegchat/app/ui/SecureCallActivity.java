package com.yuegchat.app.ui;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.yuegchat.app.database.DatabaseHelper;
import com.yuegchat.app.net.LocalNetworkServer;
import com.yuegchat.app.utils.CryptoUtils;
import com.yuegchat.app.utils.MessageCodec;
import com.yuegchat.app.utils.ProfileStore;
import com.yuegchat.app.utils.QRCodeGenerator;
import com.yuegchat.app.utils.SecureSession;
import com.yuegchat.app.utils.SessionManager;

import java.util.ArrayList;
import java.util.List;

/**
 * 加密通话 / 加密会话：会话密钥 + 指纹比对 + 端到端加密消息（AES-256）。
 * 本地版没有实时音频信令后端，因此把「加密通话」落实为可投递、可落库、可在聊天页解密查看的
 * 端到端加密会话消息通道，而不是弹一句「不可用」的空壳。
 */
public class SecureCallActivity extends Activity {

    private static final String TAG = "SECURE1:";

    private LinearLayout box, statusBox, msgBox;
    private EditText input, hostInput;
    private String account, peer = "";
    private DatabaseHelper db;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { UiKit.applyImmersive(this); UiKit.applyTheme(this); } catch (Throwable ignored) {}
        account = SessionManager.getInstance(this).getAccountId();
        db = DatabaseHelper.getInstance(this);
        String p = getIntent().getStringExtra("peer");
        if (p != null && !p.isEmpty()) peer = p;

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(UiKit.BG);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = UiKit.dp(this, 16);
        box.setPadding(pad, UiKit.dp(this, 24), pad, UiKit.dp(this, 40));
        sv.addView(box, new ScrollView.LayoutParams(-1, -2));
        setContentView(sv);

        box.addView(UiKit.header(this, "加密通话",
                "会话密钥 · 指纹比对 · 端到端加密消息（AES-256）",
                new View.OnClickListener() { @Override public void onClick(View v) { UiKit.back(SecureCallActivity.this); } }));

        box.addView(UiKit.section(this, "会话状态"));
        LinearLayout card = UiKit.card(this);
        statusBox = new LinearLayout(this);
        statusBox.setOrientation(LinearLayout.VERTICAL);
        card.addView(statusBox);
        box.addView(card);

        box.addView(UiKit.row(this, "选择会话对象", "从本地好友里选，密钥按对端独立保存", "选择",
                new View.OnClickListener() { @Override public void onClick(View v) { choosePeer(); } }));
        box.addView(UiKit.row(this, "生成新会话密钥", "32 字节随机密钥，覆盖当前对端旧密钥", "生成",
                new View.OnClickListener() { @Override public void onClick(View v) { genKey(); } }));
        box.addView(UiKit.row(this, "导入对方密钥", "粘贴 YUEGSEC: 内容或纯密钥文本", "导入",
                new View.OnClickListener() { @Override public void onClick(View v) { importKey(); } }));
        box.addView(UiKit.row(this, "展示密钥二维码", "对方用「扫一扫」导入同一密钥", "显示",
                new View.OnClickListener() { @Override public void onClick(View v) { showKeyQr(); } }));
        box.addView(UiKit.row(this, "复制会话密钥", "通过其他渠道发给对方并核对指纹", "复制",
                new View.OnClickListener() { @Override public void onClick(View v) { copyKey(); } }));
        box.addView(UiKit.row(this, "结束会话", "清除本机的该对端会话密钥", "结束",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    if (!checkPeer()) return;
                    SecureSession.end(SecureCallActivity.this, peer);
                    UiKit.toast(SecureCallActivity.this, "会话已结束");
                    refresh();
                } }));

        box.addView(UiKit.section(this, "加密消息"));
        input = new EditText(this);
        input.setHint("输入加密消息内容");
        input.setTextColor(UiKit.TEXT);
        input.setHintTextColor(UiKit.TEXT_MUTED);
        input.setBackground(UiKit.round(UiKit.CARD_2, 12, this));
        input.setPadding(UiKit.dp(this, 14), UiKit.dp(this, 12), UiKit.dp(this, 14), UiKit.dp(this, 12));
        box.addView(input, new LinearLayout.LayoutParams(-1, -2));
        hostInput = new EditText(this);
        hostInput.setHint("远端 IP（可选，填了才经联网服务投递）");
        hostInput.setSingleLine(true);
        hostInput.setTextColor(UiKit.TEXT);
        hostInput.setHintTextColor(UiKit.TEXT_MUTED);
        hostInput.setBackground(UiKit.round(UiKit.CARD_2, 12, this));
        hostInput.setPadding(UiKit.dp(this, 14), UiKit.dp(this, 12), UiKit.dp(this, 14), UiKit.dp(this, 12));
        box.addView(hostInput, new LinearLayout.LayoutParams(-1, -2));
        box.addView(UiKit.row(this, "发送加密消息", "用会话密钥加密后落库，并可选经联网服务投递", "发送",
                new View.OnClickListener() { @Override public void onClick(View v) { sendSecure(); } }));
        box.addView(UiKit.row(this, "经近场通信发送密文", "用局域网/蓝牙通道投递密文（不经过服务器）", "发送",
                new View.OnClickListener() { @Override public void onClick(View v) { sendNearby(); } }));
        box.addView(UiKit.row(this, "打开聊天页", "消息在聊天页以 🔐 前缀直接解密显示", "打开",
                new View.OnClickListener() { @Override public void onClick(View v) { openChat(); } }));

        box.addView(UiKit.section(this, "最近加密消息"));
        LinearLayout mc = UiKit.card(this);
        msgBox = new LinearLayout(this);
        msgBox.setOrientation(LinearLayout.VERTICAL);
        mc.addView(msgBox);
        box.addView(mc);

        LinearLayout note = UiKit.card(this);
        note.addView(UiKit.text(this,
                "· 会话密钥只存本机，不经服务器；双方导入同一密钥后指纹应完全一致\n"
              + "· 密文以 SECURE1: 前缀存入本地消息表，聊天页/消息列表会用会话密钥解密\n"
              + "· 经联网服务投递时只发密文文本，服务端不保存密钥，无法解密内容\n"
              + "· 本地版没有实时音频/视频信令后端：这里实现的是端到端加密的通话消息通道",
                11, UiKit.TEXT_SUB));
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-1, -2);
        nlp.topMargin = UiKit.dp(this, 14);
        box.addView(note, nlp);
        refresh();
    }

    private boolean checkPeer() {
        if (peer.isEmpty()) { UiKit.toast(this, "请先选择会话对象"); return false; }
        return true;
    }

    private void refresh() {
        if (statusBox == null || isFinishing()) return;
        statusBox.removeAllViews();
        String k = SecureSession.key(this, peer);
        addLine("会话对象：" + (peer.isEmpty() ? "未选择" : ProfileStore.displayName(this, peer) + " (" + peer + ")"));
        addLine("会话状态：" + (k.isEmpty() ? "○ 未建立 / 未导入密钥" : "✔ 端到端加密已就绪"));
        addLine("密钥指纹：" + SecureSession.fingerprint(k));
        addLine("算法：AES-256-CBC（SHA-256 派生密钥）· 每条消息随机 IV");
        loadMessages();
    }

    private void addLine(String s) {
        TextView t = UiKit.text(this, s, 12, UiKit.TEXT_SUB);
        t.setPadding(0, UiKit.dp(this, 3), 0, UiKit.dp(this, 3));
        statusBox.addView(t);
    }

    private void choosePeer() {
        final List<String> ids = new ArrayList<String>();
        final List<CharSequence> names = new ArrayList<CharSequence>();
        Cursor c = null;
        try {
            c = db.getFriends(account);
            while (c.moveToNext()) {
                String id = c.getString(c.getColumnIndex(DatabaseHelper.COL_FRIEND_ID));
                String nm = c.getString(c.getColumnIndex(DatabaseHelper.COL_USERNAME));
                ids.add(id); names.add(nm == null || nm.isEmpty() ? id : nm);
            }
        } catch (Throwable ignored) {}
        finally { if (c != null) try { c.close(); } catch (Throwable ignored) {} }
        if (ids.isEmpty()) {
            new android.app.AlertDialog.Builder(this).setTitle("选择会话对象")
                    .setMessage("本地还没有好友，先添加好友后才能建立加密会话。")
                    .setPositiveButton("去添加好友", new android.content.DialogInterface.OnClickListener() {
                        @Override public void onClick(android.content.DialogInterface d, int w) {
                            UiKit.go(SecureCallActivity.this,
                                    com.yuegchat.app.activities.AddFriendActivity.class);
                        }
                    }).setNegativeButton("取消", null).show();
            return;
        }
        CharSequence[] arr = names.toArray(new CharSequence[0]);
        new android.app.AlertDialog.Builder(this).setTitle("选择会话对象")
                .setItems(arr, new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        peer = ids.get(w);
                        UiKit.toast(SecureCallActivity.this, "已选择 " + names.get(w));
                        refresh();
                    }
                }).show();
    }

    private void genKey() {
        if (!checkPeer()) return;
        String k = SecureSession.generate(this, peer);
        UiKit.toast(this, "新会话密钥已生成\n指纹 " + SecureSession.fingerprint(k));
        refresh();
    }

    private void importKey() {
        if (!checkPeer()) return;
        final EditText e = new EditText(this);
        e.setHint("粘贴 YUEGSEC:… 或纯密钥文本");
        e.setTextColor(UiKit.TEXT); e.setHintTextColor(UiKit.TEXT_MUTED);
        e.setPadding(UiKit.dp(this, 20), UiKit.dp(this, 16), UiKit.dp(this, 20), 0);
        new android.app.AlertDialog.Builder(this).setTitle("导入会话密钥").setView(e)
                .setPositiveButton("导入", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        boolean ok = SecureSession.importKey(SecureCallActivity.this, peer,
                                e.getText().toString());
                        UiKit.toast(SecureCallActivity.this, ok ? "密钥已导入，请核对指纹" : "密钥格式不正确");
                        refresh();
                    }
                }).setNegativeButton("取消", null).show();
    }

    private void copyKey() {
        if (!checkPeer()) return;
        String k = SecureSession.key(this, peer);
        if (k.isEmpty()) { UiKit.toast(this, "请先生成或导入密钥"); return; }
        UiKit.copy(this, "会话密钥", SecureSession.payload(k));
    }

    private void showKeyQr() {
        if (!checkPeer()) return;
        String k = SecureSession.key(this, peer);
        if (k.isEmpty()) { UiKit.toast(this, "请先生成或导入密钥"); return; }
        String content = "YUEGSEC:" + peer + ":" + k;
        try {
            int size = (int) (getResources().getDisplayMetrics().widthPixels * 0.62);
            Bitmap bmp = QRCodeGenerator.generateQRCode(content, size);
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(bmp);
            iv.setBackground(UiKit.round(UiKit.C_FFFFFF, 12, this));
            iv.setPadding(UiKit.dp(this, 6), UiKit.dp(this, 6), UiKit.dp(this, 6), UiKit.dp(this, 6));
            LinearLayout l = new LinearLayout(this);
            l.setOrientation(LinearLayout.VERTICAL);
            l.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
            l.setPadding(0, UiKit.dp(this, 16), 0, 0);
            l.addView(iv);
            TextView t = UiKit.text(this, "指纹 " + SecureSession.fingerprint(k)
                    + "\n对方用「扫一扫」导入", 12, UiKit.TEXT_SUB);
            t.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
            t.setPadding(0, UiKit.dp(this, 12), 0, 0);
            l.addView(t);
            new android.app.AlertDialog.Builder(this).setTitle("会话密钥二维码").setView(l)
                    .setPositiveButton("关闭", null).show();
        } catch (Throwable t) { UiKit.toast(this, "二维码生成失败"); }
    }

    private void sendSecure() {
        if (!checkPeer()) return;
        String k = SecureSession.key(this, peer);
        if (k.isEmpty()) { UiKit.toast(this, "请先生成或导入会话密钥"); return; }
        String plain = input.getText().toString().trim();
        if (plain.isEmpty()) { UiKit.toast(this, "请输入消息"); return; }
        try {
            String cipher = TAG + CryptoUtils.encryptMessage(plain, k);
            db.insertMessage(account, peer, cipher, System.currentTimeMillis(), 1);
            String host = hostInput.getText().toString().trim();
            if (!host.isEmpty()) LocalNetworkServer.get(this).sendHttp(host, cipher);
            input.setText("");
            UiKit.toast(this, host.isEmpty() ? "加密消息已存本机" : "加密消息已存本机并投递");
            loadMessages();
        } catch (Throwable t) { UiKit.toast(this, "加密失败：" + t.getClass().getSimpleName()); }
    }

    /** 密文经近场通道投递：对端 LanHub/BtHub 收到后原样落库，用同一会话密钥解密 */
    private void sendNearby() {
        if (!checkPeer()) return;
        String k = SecureSession.key(this, peer);
        if (k.isEmpty()) { UiKit.toast(this, "请先生成或导入会话密钥"); return; }
        String plain = input.getText().toString().trim();
        if (plain.isEmpty()) { UiKit.toast(this, "请输入消息"); return; }
        try {
            String cipher = TAG + CryptoUtils.encryptMessage(plain, k);
            db.insertMessage(account, peer, cipher, System.currentTimeMillis(), 1);
            com.yuegchat.app.nearby.LanHub lan = com.yuegchat.app.nearby.LanHub.get(this);
            com.yuegchat.app.nearby.BtHub bt = com.yuegchat.app.nearby.BtHub.get(this);
            int n = 0;
            if (lan.isRunning()) { lan.announce(); for (String ip : lan.snapshot().keySet()) if (lan.send(ip, cipher)) n++; }
            if (bt.isServing()) n += bt.send(cipher);
            input.setText("");
            UiKit.toast(this, n > 0 ? "密文已投递 " + n + " 个近场目标，并已存本机" : "密文已存本机（近场未启动，可去近场通信页开启）");
            loadMessages();
        } catch (Throwable t) { UiKit.toast(this, "加密失败：" + t.getClass().getSimpleName()); }
    }

    private void openChat() {
        if (!checkPeer()) return;
        Intent i = new Intent(this, com.yuegchat.app.activities.ChatActivity.class);
        i.putExtra(DatabaseHelper.COL_FRIEND_ID, peer);
        i.putExtra(DatabaseHelper.COL_FRIEND_NAME, ProfileStore.displayName(this, peer));
        try { startActivity(i); } catch (Throwable t) { UiKit.toast(this, "打开失败"); }
    }

    private void loadMessages() {
        if (msgBox == null || isFinishing()) return;
        msgBox.removeAllViews();
        if (peer.isEmpty()) {
            msgBox.addView(UiKit.text(this, "请先选择会话对象", 12, UiKit.TEXT_MUTED));
            return;
        }
        Cursor c = null;
        int shown = 0;
        try {
            c = db.getMessages(account, peer);
            java.util.List<String> rows = new java.util.ArrayList<String>();
            while (c.moveToNext()) {
                String stored = c.getString(c.getColumnIndex(DatabaseHelper.COL_CONTENT));
                if (stored == null || !stored.startsWith(TAG)) continue;
                String sender = c.getString(c.getColumnIndex(DatabaseHelper.COL_SENDER_ID));
                String text = MessageCodec.decode(stored, peer);
                rows.add((sender != null && sender.equals(account) ? "我 → " : "对方 → ") + text);
            }
            for (int i = Math.max(0, rows.size() - 12); i < rows.size(); i++) {
                TextView t = UiKit.text(this, "▸ " + rows.get(i), 12, UiKit.TEXT_SUB);
                t.setPadding(0, UiKit.dp(this, 4), 0, UiKit.dp(this, 4));
                msgBox.addView(t);
                shown++;
            }
        } catch (Throwable ignored) {}
        finally { if (c != null) try { c.close(); } catch (Throwable ignored) {} }
        if (shown == 0) msgBox.addView(UiKit.text(this, "还没有加密消息", 12, UiKit.TEXT_MUTED));
    }

    @Override protected void onResume() { super.onResume(); refresh(); }
    /** 系统返回键同样回到主页，避免直接退出 App */
    @Override public void onBackPressed() { UiKit.back(this); }


}
