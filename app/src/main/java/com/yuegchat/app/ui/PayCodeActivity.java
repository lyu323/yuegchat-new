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

import com.yuegchat.app.utils.ProfileStore;
import com.yuegchat.app.utils.QRCodeGenerator;
import com.yuegchat.app.utils.WalletStore;
import com.yuegchat.app.utils.SessionManager;
import com.yuegchat.app.core.BaseActivity;

/** 收付款：独立生成离线收款信息码，不再错误跳到二维码中心。 */
public class PayCodeActivity extends BaseActivity {

    private LinearLayout qrBox;
    private TextView caption, contentView;
    private String account, current = "";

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

        box.addView(UiKit.header(this, "收付款",
                "YUEGPAY2 签名收款码 · 10 分钟有效 · 不联网、不结算",
                new View.OnClickListener() { @Override public void onClick(View v) { UiKit.back(PayCodeActivity.this); } }));

        box.addView(UiKit.iconRow(this, "生成收款码", "填写金额与备注，生成标准 QR 码", "生成",
                new View.OnClickListener() { @Override public void onClick(View v) { ask(); } }));
        box.addView(UiKit.iconRow(this, "二维码中心", "加好友码 / 登录码 / 自定义码", "打开",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    UiKit.go(PayCodeActivity.this, QRCenterActivity.class);
                } }));

        box.addView(UiKit.section(this, "收款码"));
        LinearLayout card = UiKit.card(this);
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

        TextView copy = UiKit.primaryButton(this, "复制收款码内容", new View.OnClickListener() {
            @Override public void onClick(View v) { UiKit.copy(PayCodeActivity.this, "收款码", current); }
        });
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2);
        clp.topMargin = UiKit.dp(this, 10);
        box.addView(copy, clp);

        LinearLayout note = UiKit.card(this);
        note.addView(UiKit.text(this,
                "· 收款码为 YUEGPAY2:账号:金额:备注:时间戳:过期:nonce:HMAC，HMAC 防篡改\n"
              + "· 10 分钟有效，过期或改金额都会验签失败；旧 YUEGPAY 码仍兼容\n"
              + "· 本地版没有支付与结算后端，不会产生真实资金往来\n"
              + "· 想跨设备传递文本请用「联网服务」或「近场通信」", 11, UiKit.TEXT_SUB));
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-1, -2);
        nlp.topMargin = UiKit.dp(this, 14);
        box.addView(note, nlp);

        show("0", "收款");
    }

    private void ask() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(UiKit.dp(this, 20), UiKit.dp(this, 12), UiKit.dp(this, 20), 0);
        final EditText amount = new EditText(this);
        amount.setHint("金额（仅作文本）");
        amount.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        amount.setTextColor(UiKit.TEXT); amount.setHintTextColor(UiKit.TEXT_MUTED);
        l.addView(amount);
        final EditText note = new EditText(this);
        note.setHint("备注（可选）");
        note.setTextColor(UiKit.TEXT); note.setHintTextColor(UiKit.TEXT_MUTED);
        l.addView(note);
        new com.yuegchat.app.ui.CyberBuilder(this).setTitle("生成收款码").setView(l)
                .setPositiveButton("生成", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        String a = amount.getText().toString().trim();
                        String n = note.getText().toString().trim().replaceAll("[:\\n]", " ");
                        show(a.isEmpty() ? "0" : a, n.isEmpty() ? "收款" : n);
                        UiKit.toast(PayCodeActivity.this, "已生成（不结算）");
                    }
                }).setNegativeButton("取消", null).show();
    }

    private void show(String amount, String note) {
        long fen = WalletStore.parseYuan(amount);
        current = fen > 0 ? WalletStore.payCode2(account, fen, note)
                : WalletStore.payCode2(account, 0, note);
        qrBox.removeAllViews();
        try {
            int size = (int) (getResources().getDisplayMetrics().widthPixels * 0.62);
            Bitmap bmp = QRCodeGenerator.generateQRCode(current, size);
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(bmp);
            iv.setBackground(UiKit.round(UiKit.C_FFFFFF, 12, this));
            iv.setPadding(UiKit.dp(this, 6), UiKit.dp(this, 6), UiKit.dp(this, 6), UiKit.dp(this, 6));
            qrBox.addView(iv);
        } catch (Throwable t) {
            qrBox.addView(UiKit.text(this, "生成失败：" + t, 12, UiKit.DANGER));
        }
        caption.setText(ProfileStore.displayName(this, account) + " 收款 ¥" + amount + " · " + note
                + "\n· 签名码 · 10 分钟内有效");
        contentView.setText(current);
    }

}
