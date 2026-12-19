package com.yuegchat.app.ui;

import android.graphics.Bitmap;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.yuegchat.app.activities.QRLoginActivity;
import com.yuegchat.app.activities.ScanQRActivity;
import com.yuegchat.app.core.BaseActivity;
import com.yuegchat.app.core.Router;
import com.yuegchat.app.data.DataHub;
import com.yuegchat.app.utils.ProfileStore;
import com.yuegchat.app.utils.QRCodeGenerator;
import com.yuegchat.app.utils.QRIntent;
import com.yuegchat.app.utils.SessionManager;

/**
 * 全局二维码中心（1.0.30 UI 优化）：
 * 预览卡 / 校验状态 / 内容摘要 / 双按钮操作 / 类型切换 chip 网格 / 扫码入口，一次看全。
 * 全部内容本地生成、不联网；付款码只是离线收款信息码，不产生真实支付。
 */
public class QRCenterActivity extends BaseActivity {

    private LinearLayout qrBox;
    private TextView caption, contentView, verifyView, typeChip;
    private String account, currentContent = "", currentTitle = "";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { UiKit.applyImmersive(this); } catch (Throwable ignored) {}
        account = SessionManager.getInstance(this).getAccountId();

        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(UiKit.BG);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = UiKit.dp(this, 16);
        box.setPadding(p, UiKit.dp(this, 20), p, UiKit.dp(this, 36));
        sv.addView(box, new ScrollView.LayoutParams(-1, -2));
        setContentView(sv);

        box.addView(UiKit.header(this, "二维码中心",
                "加好友 · 扫码登录 · 付款码 · 自定义内容，全部本地生成",
                new View.OnClickListener() { @Override public void onClick(View v) { UiKit.back(QRCenterActivity.this); } }));

        // ---------- 预览卡 ----------
        box.addView(UiKit.section(this, "二维码预览"));
        LinearLayout card = UiKit.card(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(UiKit.dp(this, 14), UiKit.dp(this, 14), UiKit.dp(this, 14), UiKit.dp(this, 16));

        qrBox = new LinearLayout(this);
        qrBox.setOrientation(LinearLayout.VERTICAL);
        qrBox.setGravity(Gravity.CENTER_HORIZONTAL);
        qrBox.setBackground(UiKit.round(UiKit.C_FFFFFF, 16, this));
        qrBox.setPadding(UiKit.dp(this, 10), UiKit.dp(this, 10), UiKit.dp(this, 10), UiKit.dp(this, 8));
        card.addView(qrBox, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout titleRow = new LinearLayout(this);
        titleRow.setOrientation(LinearLayout.HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        caption = UiKit.text(this, "", 15, UiKit.TEXT);
        caption.setSingleLine(true);
        caption.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, -2, 1f);
        titleRow.addView(caption, clp);
        typeChip = UiKit.text(this, "", 10, UiKit.accent(this));
        typeChip.setBackground(UiKit.stroke(UiKit.accent(this), 1, 10, this));
        typeChip.setPadding(UiKit.dp(this, 9), UiKit.dp(this, 4), UiKit.dp(this, 9), UiKit.dp(this, 4));
        titleRow.addView(typeChip);
        LinearLayout.LayoutParams trlp = new LinearLayout.LayoutParams(-1, -2);
        trlp.topMargin = UiKit.dp(this, 12);
        card.addView(titleRow, trlp);

        verifyView = UiKit.text(this, "", 11, UiKit.SUCCESS);
        verifyView.setPadding(0, UiKit.dp(this, 6), 0, 0);
        card.addView(verifyView);

        contentView = UiKit.text(this, "", 11, UiKit.TEXT_MUTED);
        contentView.setMaxLines(2);
        contentView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        contentView.setTextIsSelectable(true);
        contentView.setPadding(0, UiKit.dp(this, 6), 0, 0);
        card.addView(contentView);
        box.addView(card);

        // 双按钮并排，不再上下两块大渐变占满屏
        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams brlp = new LinearLayout.LayoutParams(-1, -2);
        brlp.topMargin = UiKit.dp(this, 10);
        TextView copy = UiKit.primaryButton(this, "复制内容", new View.OnClickListener() {
            @Override public void onClick(View v) { UiKit.copy(QRCenterActivity.this, "二维码内容", currentContent); }
        });
        TextView save = UiKit.primaryButton(this, "保存 PNG", new View.OnClickListener() {
            @Override public void onClick(View v) { saveQr(); }
        });
        LinearLayout.LayoutParams half = new LinearLayout.LayoutParams(0, -2, 1f);
        half.rightMargin = UiKit.dp(this, 5);
        btnRow.addView(copy, half);
        LinearLayout.LayoutParams half2 = new LinearLayout.LayoutParams(0, -2, 1f);
        half2.leftMargin = UiKit.dp(this, 5);
        btnRow.addView(save, half2);
        box.addView(btnRow, brlp);

        // ---------- 类型切换 ----------
        box.addView(UiKit.section(this, "类型切换"));
        final String add = QRIntent.readableAdd(account, ProfileStore.displayName(this, account));
        final String login = "YUEGCHAT:" + account + ":" + System.currentTimeMillis();
        final String invite = "yuegchat://add?account=" + account;
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        addChipRow(grid,
                qrChip("加好友码", new View.OnClickListener() {
                    @Override public void onClick(View v) { show("加好友码", add); } }),
                qrChip("扫码登录码", new View.OnClickListener() {
                    @Override public void onClick(View v) { show("扫码登录码", login); } }));
        addChipRow(grid,
                qrChip("邀请码", new View.OnClickListener() {
                    @Override public void onClick(View v) { show("邀请码", invite); } }),
                qrChip("群邀请码", new View.OnClickListener() {
                    @Override public void onClick(View v) { showGroupInvite(); } }));
        addChipRow(grid,
                qrChip("付款码", new View.OnClickListener() {
                    @Override public void onClick(View v) { UiKit.go(QRCenterActivity.this, PayCodeActivity.class); } }),
                qrChip("自定义文本", new View.OnClickListener() {
                    @Override public void onClick(View v) { askCustom(); } }));
        box.addView(grid);

        // ---------- 扫码与登录 ----------
        box.addView(UiKit.section(this, "扫码与登录"));
        box.addView(UiKit.iconRow(this, "扫一扫", "内置相机解码，打开即启动扫码", "打开",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    android.content.Intent i = new android.content.Intent(QRCenterActivity.this, ScanQRActivity.class);
                    i.putExtra("auto_scan", true);
                    Router.start(QRCenterActivity.this, i);
                } }));
        box.addView(UiKit.iconRow(this, "从相册识别二维码", "选择图片用内置解码器识别", "打开",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    android.content.Intent i = new android.content.Intent(QRCenterActivity.this, ScanQRActivity.class);
                    i.putExtra("pick_gallery", true);
                    Router.start(QRCenterActivity.this, i);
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
              + "· 微信/浏览器扫出中文可读文本属正常；执行加好友/入群请用本 App「扫一扫」\n"
              + "· 无中心 logo 遮挡，生成后自动标准解码器往返校验，保存为 PNG 无损原图\n"
              + "· 付款码仅编码文本，不联网、不结算；扫码登录码本地版不连后端",
                11, UiKit.TEXT_SUB));
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-1, -2);
        nlp.topMargin = UiKit.dp(this, 14);
        box.addView(note, nlp);

        show("加好友码", add);
    }

    /** 统一类型 chip：描边胶囊 + 主题色文字 + 按压反馈 */
    private TextView qrChip(String label, View.OnClickListener click) {
        TextView t = UiKit.text(this, label, 13, UiKit.accent(this));
        t.setBackground(UiKit.stroke(UiKit.accent(this), 1, 12, this));
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        t.setPadding(UiKit.dp(this, 10), UiKit.dp(this, 11), UiKit.dp(this, 10), UiKit.dp(this, 11));
        t.setOnClickListener(click);
        UiKit.press(t);
        return t;
    }

    private void addChipRow(LinearLayout grid, TextView a, TextView b) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        lp.rightMargin = UiKit.dp(this, 5);
        LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(0, -2, 1f);
        lp2.leftMargin = UiKit.dp(this, 5);
        r.addView(a, lp); r.addView(b, lp2);
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2);
        rlp.topMargin = UiKit.dp(this, 8);
        grid.addView(r, rlp);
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
            android.database.Cursor c = DataHub.get(this).groups();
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
            show("群邀请码", QRIntent.readableGroup(gid));
        } catch (Throwable t) { UiKit.toast(this, "读取群列表失败"); }
    }

    private void show(String title, String content) {
        currentContent = content;
        currentTitle = title;
        qrBox.removeAllViews();
        try {
            int size = (int) (getResources().getDisplayMetrics().widthPixels * 0.62);
            Bitmap bmp = QRCodeGenerator.generateQRCode(content, size);
            if (bmp == null) throw new IllegalStateException("编码器返回空");
            String back = QRCodeGenerator.decode(bmp);
            boolean ok = content.equals(back);
            verifyView.setText(ok ? "✔ 标准解码器校验通过 · 任意扫码器可识别"
                    : "⚠ 内容过长或过密，建议缩短后重试");
            verifyView.setTextColor(ok ? UiKit.SUCCESS : UiKit.DANGER);
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(bmp);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            qrBox.addView(iv, new LinearLayout.LayoutParams(size, size));
            TextView meta = UiKit.text(this,
                    "版本自适应 · M 级纠错 · 4 模块静区 · " + bmp.getWidth() + "×" + bmp.getHeight()
                            + " px 纯黑白", 10, 0xFF5C6684);
            meta.setGravity(Gravity.CENTER_HORIZONTAL);
            meta.setPadding(0, UiKit.dp(this, 6), 0, 0);
            qrBox.addView(meta);
        } catch (Throwable t) {
            verifyView.setText("✘ 二维码生成失败：" + t.getClass().getSimpleName());
            verifyView.setTextColor(UiKit.DANGER);
            qrBox.addView(UiKit.text(this, "二维码生成失败：" + t, 12, UiKit.DANGER));
        }
        caption.setText(title + " · " + ProfileStore.displayName(this, account));
        typeChip.setText(currentTitle);
        contentView.setText(content);
    }

    private void askCustom() {
        final EditText e = new EditText(this);
        e.setHint("输入要编码的文字");
        e.setInputType(InputType.TYPE_CLASS_TEXT);
        e.setTextColor(UiKit.TEXT);
        e.setHintTextColor(UiKit.TEXT_MUTED);
        e.setPadding(UiKit.dp(this, 20), UiKit.dp(this, 16), UiKit.dp(this, 20), 0);
        new CyberBuilder(this).setTitle("自定义文本码").setView(e)
                .setPositiveButton("生成", new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface d, int w) {
                        String s = e.getText().toString().trim();
                        if (s.isEmpty()) { UiKit.toast(QRCenterActivity.this, "内容不能为空"); return; }
                        show("自定义文本码", s);
                    }
                }).setNegativeButton("取消", null).show();
    }
}
