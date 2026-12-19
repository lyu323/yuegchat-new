package com.yuegchat.app.ui;

import android.app.Activity;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.yuegchat.app.activities.QRLoginActivity;
import com.yuegchat.app.activities.ScanQRActivity;
import com.yuegchat.app.utils.QRCodeGenerator;
import com.yuegchat.app.utils.ProfileStore;
import com.yuegchat.app.utils.SessionManager;
import com.yuegchat.app.core.BaseActivity;

/**
 * 全局二维码中心：加好友码、扫码登录码、付款码、自定义文本码、扫码入口统一收口。
 * 全部内容本地生成、不联网；付款码只是离线收款信息码，不产生真实支付。
 */
public class QRCenterActivity extends BaseActivity {

    private LinearLayout qrBox;
    private TextView caption, contentView, verifyView;
    private String account, currentContent = "", currentTitle = "";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { UiKit.applyImmersive(this); UiKit.applyTheme(this); } catch (Throwable ignored) {}
        account = SessionManager.getInstance(this).getAccountId();
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(UiKit.BG);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = UiKit.dp(this, 16);
        box.setPadding(p, UiKit.dp(this, 24), p, UiKit.dp(this, 40));
        sv.addView(box, new ScrollView.LayoutParams(-1, -2));
        setContentView(sv);

        box.addView(UiKit.header(this, "二维码中心",
                "加好友 · 扫码登录 · 付款码 · 自定义内容，全部本地生成",
                new View.OnClickListener() { @Override public void onClick(View v) { UiKit.back(QRCenterActivity.this); } }));

        box.addView(UiKit.section(this, "我的二维码"));
        LinearLayout card = UiKit.card(this);
        card.setPadding(UiKit.dp(this, 16), UiKit.dp(this, 20), UiKit.dp(this, 16), UiKit.dp(this, 18));
        qrBox = new LinearLayout(this);
        qrBox.setOrientation(LinearLayout.VERTICAL);
        qrBox.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
        card.addView(qrBox);
        caption = UiKit.text(this, "", 14, UiKit.TEXT);
        caption.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
        caption.setPadding(0, UiKit.dp(this, 12), 0, 0);
        card.addView(caption);
        contentView = UiKit.text(this, "", 11, UiKit.TEXT_MUTED);
        contentView.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
        contentView.setTextIsSelectable(true);
        contentView.setPadding(0, UiKit.dp(this, 6), 0, 0);
        card.addView(contentView);
        verifyView = UiKit.text(this, "", 11, UiKit.SUCCESS);
        verifyView.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
        verifyView.setPadding(0, UiKit.dp(this, 6), 0, 0);
        card.addView(verifyView);
        box.addView(card);

        TextView copy = UiKit.primaryButton(this, "复制二维码内容", new View.OnClickListener() {
            @Override public void onClick(View v) {
                UiKit.copy(QRCenterActivity.this, "二维码内容", currentContent);
            }
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
        clp.topMargin = UiKit.dp(this, 10);
        box.addView(copy, clp);

        TextView save = UiKit.primaryButton(this, "保存二维码到相册", new View.OnClickListener() {
            @Override public void onClick(View v) { saveQr(); }
        });
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
        slp.topMargin = UiKit.dp(this, 8);
        box.addView(save, slp);

        box.addView(UiKit.section(this, "二维码类型"));
        typeRow(box, "▣ 加好友码", "微信/浏览器可显示文本，YUegChat 扫一扫直接添加",
                com.yuegchat.app.utils.QRIntent.readableAdd(account,
                        ProfileStore.displayName(this, account)));
        typeRow(box, "⚿ 扫码登录码", "展示本机账号登录票据（本地版不联网验证）",
                "YUEGCHAT:" + account + ":" + System.currentTimeMillis());
        box.addView(UiKit.iconRow(this, "◈ 付款码", "打开收付款页，填写金额与备注生成离线码", "打开",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    UiKit.go(QRCenterActivity.this, PayCodeActivity.class);
                } }));
        box.addView(UiKit.iconRow(this, "✎ 自定义文本码", "把任意文字生成标准 QR 码", "生成",
                new View.OnClickListener() { @Override public void onClick(View v) { askCustom(); } }));

        typeRow(box, "🔗 邀请码", "机读短码：对方用「扫一扫」识别后直接加好友",
                "yuegchat://add?account=" + account);
        box.addView(UiKit.iconRow(this, "群邀请码", "生成当前群列表首个群的可扫邀请码", "生成",
                new View.OnClickListener() { @Override public void onClick(View v) { showGroupInvite(); } }));
        box.addView(UiKit.iconRow(this, "保存 PNG 无损原图", "无中心 logo、4 模块静区、纯黑白整数倍模块", "保存",
                new View.OnClickListener() { @Override public void onClick(View v) { saveQr(); } }));

        box.addView(UiKit.section(this, "扫码与登录"));
        box.addView(UiKit.iconRow(this, "扫一扫", "内置相机解码，打开即启动扫码", "打开",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    android.content.Intent i = new android.content.Intent(QRCenterActivity.this, ScanQRActivity.class);
                    i.putExtra("auto_scan", true);
                    com.yuegchat.app.core.Router.start(QRCenterActivity.this, i);
                } }));
        box.addView(UiKit.iconRow(this, "从相册识别二维码", "选择二维码图片用内置解码器识别", "打开",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    android.content.Intent i = new android.content.Intent(QRCenterActivity.this, ScanQRActivity.class);
                    i.putExtra("pick_gallery", true);
                    com.yuegchat.app.core.Router.start(QRCenterActivity.this, i);
                } }));
        box.addView(UiKit.iconRow(this, "加密会话密钥", "生成/导入端到端加密通话密钥", "打开",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    UiKit.go(QRCenterActivity.this, SecureCallActivity.class);
                } }));
        box.addView(UiKit.iconRow(this, "扫码登录页", "在其他设备展示登录码", "打开",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    UiKit.go(QRCenterActivity.this, QRLoginActivity.class);
                } }));

        LinearLayout note = UiKit.card(this);
        note.addView(UiKit.text(this,
                "· ZXing 标准 QR Code（UTF-8 / M 级纠错 / 4 模块静区 / 纯黑白），任意扫码器可识别\n"
              + "· 微信/浏览器扫出的是中文可读文本，属正常；要执行加好友/入群动作请用本 App「扫一扫」\n"
              + "· 无中心 logo 遮挡，生成后自动做标准解码器往返校验，保存为 PNG 无损原图\n"
              + "· 付款码仅编码「账号 + 金额 + 备注」文本，不联网、不结算、不涉及真实资金\n"
              + "· 扫码登录码在本地版只用于展示与加好友，不连接任何登录后端",
                11, UiKit.TEXT_SUB));
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-1, -2);
        nlp.topMargin = UiKit.dp(this, 14);
        box.addView(note, nlp);

        show("加好友码", com.yuegchat.app.utils.QRIntent.readableAdd(account,
                ProfileStore.displayName(this, account)));
    }

    /** 保存当前二维码到系统相册：PNG 无损（旧版 insertImage 写 JPEG，压缩伪影会降低扫码率） */
    private void saveQr() {
        try {
            Bitmap bmp = QRCodeGenerator.generateQRCode(currentContent,
                    (int) (getResources().getDisplayMetrics().widthPixels * 0.72));
            if (bmp == null) { UiKit.toast(this, "二维码生成失败，无法保存"); return; }
            String fn = "YUegChat_QR_" + System.currentTimeMillis() + ".png";
            android.content.ContentValues cv = new android.content.ContentValues();
            cv.put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, fn);
            cv.put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png");
            if (android.os.Build.VERSION.SDK_INT >= 29)
                cv.put(android.provider.MediaStore.Images.Media.RELATIVE_PATH,
                        android.os.Environment.DIRECTORY_PICTURES + "/YUegChat");
            android.net.Uri uri = getContentResolver().insert(
                    android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);
            if (uri == null) { UiKit.toast(this, "保存失败：无法创建相册条目"); return; }
            java.io.OutputStream os = getContentResolver().openOutputStream(uri);
            if (os == null) { UiKit.toast(this, "保存失败：无法写入"); return; }
            bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
            os.flush(); os.close();
            UiKit.toast(this, "已保存 PNG 无损原图到相册/Pictures/YUegChat");
        } catch (Throwable t) { UiKit.toast(this, "保存失败：" + t.getClass().getSimpleName()); }
    }

    /** 群邀请码：取本机首个群；没有则提示先建群 */
    private void showGroupInvite() {
        try {
            android.database.Cursor c = DataHubForGroups(this);
            String gid = "";
            if (c != null && c.moveToFirst()) {
                int i = c.getColumnIndex("group_id");
                if (i < 0) i = c.getColumnIndex("gid");
                if (i >= 0) gid = c.getString(i);
                c.close();
            }
            if (gid == null || gid.isEmpty()) {
                UiKit.toast(this, "本机还没有群，请先在消息页创建本地群聊");
                return;
            }
            show("群邀请码", com.yuegchat.app.utils.QRIntent.readableGroup(gid));
        } catch (Throwable t) { UiKit.toast(this, "读取群列表失败"); }
    }

    private static android.database.Cursor DataHubForGroups(android.content.Context c) {
        return com.yuegchat.app.data.DataHub.get(c).groups();
    }

    private void typeRow(LinearLayout box, String title, String sub, final String content) {
        box.addView(UiKit.iconRow(this, title, sub, "显示",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    show(title.replaceAll("^[^ ]+ ", ""), content);
                } }));
    }

    private void show(String title, String content) {
        currentContent = content;
        currentTitle = title;
        qrBox.removeAllViews();
        try {
            int size = (int) (getResources().getDisplayMetrics().widthPixels * 0.72);
            Bitmap bmp = QRCodeGenerator.generateQRCode(content, size);
            if (bmp == null) throw new IllegalStateException("编码器返回空");
            // 生成后立即用标准解码器往返校验，把「能不能扫」变成页面上的可见结论
            String back = QRCodeGenerator.decode(bmp);
            boolean ok = content.equals(back);
            verifyView.setText(ok ? "✔ 标准解码器校验通过 · 任意扫码器可识别"
                    : "⚠ 内容过长或过密，建议缩短后重试");
            verifyView.setTextColor(ok ? UiKit.SUCCESS : UiKit.DANGER);
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(bmp);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iv.setBackground(UiKit.round(UiKit.C_FFFFFF, 12, this));
            iv.setPadding(UiKit.dp(this, 6), UiKit.dp(this, 6), UiKit.dp(this, 6), UiKit.dp(this, 6));
            qrBox.addView(iv);
            TextView meta = UiKit.text(this,
                    "版本自适应 · M 级纠错 · 4 模块静区 · " + bmp.getWidth() + "×" + bmp.getHeight()
                            + " px 纯黑白", 10, UiKit.TEXT_MUTED);
            meta.setGravity(android.view.Gravity.CENTER_HORIZONTAL);
            meta.setPadding(0, UiKit.dp(this, 8), 0, 0);
            qrBox.addView(meta);
        } catch (Throwable t) {
            verifyView.setText("✘ 二维码生成失败：" + t.getClass().getSimpleName());
            verifyView.setTextColor(UiKit.DANGER);
            qrBox.addView(UiKit.text(this, "二维码生成失败：" + t, 12, UiKit.DANGER));
        }
        caption.setText(title + " · " + ProfileStore.displayName(this, account));
        contentView.setText(content);
    }

    private void askPayment() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(UiKit.dp(this, 20), UiKit.dp(this, 12), UiKit.dp(this, 20), 0);
        final EditText amount = new EditText(this);
        amount.setHint("金额（仅作文本，不产生支付）");
        amount.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        amount.setTextColor(UiKit.TEXT);
        amount.setHintTextColor(UiKit.TEXT_MUTED);
        l.addView(amount);
        final EditText note = new EditText(this);
        note.setHint("备注（可选）");
        note.setTextColor(UiKit.TEXT);
        note.setHintTextColor(UiKit.TEXT_MUTED);
        l.addView(note);
        new com.yuegchat.app.ui.CyberBuilder(this).setTitle("付款码（离线信息码）").setView(l)
                .setPositiveButton("生成", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        String a = amount.getText().toString().trim();
                        String n = note.getText().toString().trim().replaceAll("[:\\n]", " ");
                        String content = "YUEGPAY:" + account + ":" + (a.isEmpty() ? "0" : a)
                                + ":" + (n.isEmpty() ? "收款" : n) + ":" + System.currentTimeMillis();
                        show("付款码（离线信息码）", content);
                        UiKit.toast(QRCenterActivity.this, "已生成，仅编码文本不结算");
                    }
                }).setNegativeButton("取消", null).show();
    }

    private void askCustom() {
        final EditText e = new EditText(this);
        e.setHint("输入要编码的文字");
        e.setTextColor(UiKit.TEXT);
        e.setHintTextColor(UiKit.TEXT_MUTED);
        e.setPadding(UiKit.dp(this, 20), UiKit.dp(this, 16), UiKit.dp(this, 20), 0);
        new com.yuegchat.app.ui.CyberBuilder(this).setTitle("自定义文本码").setView(e)
                .setPositiveButton("生成", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        String s = e.getText().toString().trim();
                        if (s.isEmpty()) { UiKit.toast(QRCenterActivity.this, "内容不能为空"); return; }
                        show("自定义文本码", s);
                    }
                }).setNegativeButton("取消", null).show();
    }

}
