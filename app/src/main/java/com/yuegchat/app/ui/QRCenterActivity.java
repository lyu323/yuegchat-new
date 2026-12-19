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

/**
 * 全局二维码中心：加好友码、扫码登录码、付款码、自定义文本码、扫码入口统一收口。
 * 全部内容本地生成、不联网；付款码只是离线收款信息码，不产生真实支付。
 */
public class QRCenterActivity extends Activity {

    private LinearLayout qrBox;
    private TextView caption, contentView;
    private String account, currentContent = "";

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
        typeRow(box, "▣ 加好友码", "对方用「扫描添加」扫我", "YUEGCHAT_ADD:" + account);
        typeRow(box, "⚿ 扫码登录码", "展示本机账号登录票据（本地版不联网验证）",
                "YUEGCHAT:" + account + ":" + System.currentTimeMillis());
        box.addView(UiKit.row(this, "◈ 付款码", "打开收付款页，填写金额与备注生成离线码", "打开",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    UiKit.go(QRCenterActivity.this, PayCodeActivity.class);
                } }));
        box.addView(UiKit.row(this, "✎ 自定义文本码", "把任意文字生成标准 QR 码", "生成",
                new View.OnClickListener() { @Override public void onClick(View v) { askCustom(); } }));

        typeRow(box, "🔗 邀请码", "对方用「扫一扫」识别后直接加好友",
                "yuegchat://add?account=" + account);

        box.addView(UiKit.section(this, "扫码与登录"));
        box.addView(UiKit.row(this, "扫一扫", "内置相机解码，打开即启动扫码", "打开",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    android.content.Intent i = new android.content.Intent(QRCenterActivity.this, ScanQRActivity.class);
                    i.putExtra("auto_scan", true);
                    startActivity(i);
                } }));
        box.addView(UiKit.row(this, "从相册识别二维码", "选择二维码图片用内置解码器识别", "打开",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    android.content.Intent i = new android.content.Intent(QRCenterActivity.this, ScanQRActivity.class);
                    i.putExtra("pick_gallery", true);
                    startActivity(i);
                } }));
        box.addView(UiKit.row(this, "加密会话密钥", "生成/导入端到端加密通话密钥", "打开",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    UiKit.go(QRCenterActivity.this, SecureCallActivity.class);
                } }));
        box.addView(UiKit.row(this, "扫码登录页", "在其他设备展示登录码", "打开",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    UiKit.go(QRCenterActivity.this, QRLoginActivity.class);
                } }));

        LinearLayout note = UiKit.card(this);
        note.addView(UiKit.text(this,
                "· 标准 QR Code（Model 2 / 纠错等级 H / 4 模块静区），任意扫码器可识别\n"
              + "· 付款码仅编码「账号 + 金额 + 备注」文本，不联网、不结算、不涉及真实资金\n"
              + "· 扫码登录码在本地版只用于展示与加好友，不连接任何登录后端",
                11, UiKit.TEXT_SUB));
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-1, -2);
        nlp.topMargin = UiKit.dp(this, 14);
        box.addView(note, nlp);

        show("加好友码", "YUEGCHAT_ADD:" + account);
    }

    /** 保存当前二维码到系统相册（targetSdk 30，用 MediaStore.insertImage） */
    private void saveQr() {
        try {
            Bitmap bmp = QRCodeGenerator.generateQRCode(currentContent,
                    (int) (getResources().getDisplayMetrics().widthPixels * 0.72));
            String url = android.provider.MediaStore.Images.Media.insertImage(
                    getContentResolver(), bmp, "YUegChat_QR_" + System.currentTimeMillis(), currentContent);
            UiKit.toast(this, url != null ? "已保存到相册" : "保存失败");
        } catch (Throwable t) { UiKit.toast(this, "保存失败：" + t.getClass().getSimpleName()); }
    }

    private void typeRow(LinearLayout box, String title, String sub, final String content) {
        box.addView(UiKit.row(this, title, sub, "显示",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    show(title.replaceAll("^[^ ]+ ", ""), content);
                } }));
    }

    private void show(String title, String content) {
        currentContent = content;
        qrBox.removeAllViews();
        try {
            int size = (int) (getResources().getDisplayMetrics().widthPixels * 0.62);
            Bitmap bmp = QRCodeGenerator.generateQRCode(content, size);
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(bmp);
            iv.setBackground(UiKit.round(UiKit.C_FFFFFF, 12, this));
            iv.setPadding(UiKit.dp(this, 6), UiKit.dp(this, 6), UiKit.dp(this, 6), UiKit.dp(this, 6));
            qrBox.addView(iv);
            if (com.yuegchat.app.utils.QRCode.lastTruncated) {
                TextView warn = UiKit.text(this, "⚠ 内容过长已截断，请缩短文字以保证可扫",
                        11, UiKit.DANGER);
                warn.setPadding(0, UiKit.dp(this, 8), 0, 0);
                qrBox.addView(warn);
            }
        } catch (Throwable t) {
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
        new android.app.AlertDialog.Builder(this).setTitle("付款码（离线信息码）").setView(l)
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
        new android.app.AlertDialog.Builder(this).setTitle("自定义文本码").setView(e)
                .setPositiveButton("生成", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        String s = e.getText().toString().trim();
                        if (s.isEmpty()) { UiKit.toast(QRCenterActivity.this, "内容不能为空"); return; }
                        show("自定义文本码", s);
                    }
                }).setNegativeButton("取消", null).show();
    }
    /** 系统返回键同样回到主页，避免直接退出 App */
    @Override public void onBackPressed() { UiKit.back(this); }


}
