package com.yuegchat.app.ui;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.yuegchat.app.database.DatabaseHelper;
import com.yuegchat.app.net.LocalNetworkServer;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import com.yuegchat.app.core.BaseActivity;
import com.yuegchat.app.data.DataHub;

/** 传文件：本机选文件 → 复制到私有目录 → 记录 → 经联网服务把文件信息投递给远端。 */
public class FileTransferActivity extends BaseActivity {

    private static final int REQ_PICK = 6101;
    private LinearLayout box, listBox;
    private EditText hostInput;
    private DatabaseHelper db;
    private DataHub hub;
    private String lastFile = "";
    private long lastSize = 0L;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { UiKit.applyImmersive(this); UiKit.applyTheme(this); } catch (Throwable ignored) {}
        db = DatabaseHelper.getInstance(this);
        hub = DataHub.get(this);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(UiKit.BG);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = UiKit.dp(this, 16);
        box.setPadding(p, UiKit.dp(this, 24), p, UiKit.dp(this, 40));
        sv.addView(box, new ScrollView.LayoutParams(-1, -2));
        setContentView(sv);

        box.addView(UiKit.header(this, "传文件",
                "本机选文件 · 私有目录留存 · 文件信息经联网服务投递",
                new View.OnClickListener() { @Override public void onClick(View v) { UiKit.back(FileTransferActivity.this); } }));
        box.addView(UiKit.iconRow(this, "选择文件", "从系统文件/相册选择，复制进 App 私有目录", "选择",
                new View.OnClickListener() { @Override public void onClick(View v) { pick(); } }));
        box.addView(UiKit.iconRow(this, "去联网服务", "启动本机服务或连接远端", "打开",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    UiKit.go(FileTransferActivity.this, NetworkActivity.class);
                } }));

        box.addView(UiKit.section(this, "投递目标"));
        hostInput = new EditText(this);
        hostInput.setHint("远端 IP，例如 192.168.1.5");
        hostInput.setSingleLine(true);
        hostInput.setTextColor(UiKit.TEXT);
        hostInput.setHintTextColor(UiKit.TEXT_MUTED);
        hostInput.setBackground(UiKit.round(UiKit.CARD_2, 12, this));
        hostInput.setPadding(UiKit.dp(this, 14), UiKit.dp(this, 12), UiKit.dp(this, 14), UiKit.dp(this, 12));
        box.addView(hostInput, new LinearLayout.LayoutParams(-1, -2));
        box.addView(UiKit.iconRow(this, "发送最新文件信息", "POST /api/message 发送 [文件] 名称与大小", "发送",
                new View.OnClickListener() { @Override public void onClick(View v) { send(); } }));

        box.addView(UiKit.section(this, "本机文件记录"));
        listBox = UiKit.card(this);
        box.addView(listBox);
        refresh();
        // 1.0.35：版本号驱动 + 帧预算合帧，替代 onResume 全量重绘
        yecAuto(com.yuegchat.app.yec.YecStore.FILE, new Runnable() { @Override public void run() { refresh(); } });
    }

    private void pick() {
        try {
            Intent i = new Intent(Intent.ACTION_GET_CONTENT);
            i.setType("*/*");
            i.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(Intent.createChooser(i, "选择文件"), REQ_PICK);
        } catch (Throwable t) { UiKit.toast(this, "无法打开文件选择器"); }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_PICK || res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        InputStream in = null; FileOutputStream out = null;
        try {
            String name = displayName(uri);
            File dir = new File(getFilesDir(), "transfers");
            dir.mkdirs();
            File f = new File(dir, System.currentTimeMillis() + "_" + name.replaceAll("[^A-Za-z0-9._-]", "_"));
            in = getContentResolver().openInputStream(uri);
            if (in == null) throw new Exception("无法读取");
            out = new FileOutputStream(f);
            byte[] buf = new byte[16384];
            int n; long total = 0;
            while ((n = in.read(buf)) > 0 && total < 30L * 1024 * 1024) { out.write(buf, 0, n); total += n; }
            out.flush();
            lastFile = name; lastSize = total;
            hub.addFile(name, f.getAbsolutePath(), total);
            UiKit.toast(this, "已保存：" + name + " (" + (total / 1024) + " KB)");
            refresh();
        } catch (Throwable t) {
            UiKit.toast(this, "导入失败：" + t.getClass().getSimpleName());
        } finally {
            if (in != null) try { in.close(); } catch (Throwable ignored) {}
            if (out != null) try { out.close(); } catch (Throwable ignored) {}
        }
    }

    private String displayName(Uri u) {
        Cursor c = null;
        try {
            c = getContentResolver().query(u, null, null, null, null);
            if (c != null && c.moveToFirst()) {
                int i = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);
                if (i >= 0) { String s = c.getString(i); if (s != null && !s.isEmpty()) return s; }
            }
        } catch (Throwable ignored) {}
        finally { if (c != null) try { c.close(); } catch (Throwable ignored) {} }
        String s = u.getLastPathSegment();
        return s == null || s.isEmpty() ? "file" : s;
    }

    private void send() {
        String host = hostInput.getText().toString().trim();
        if (host.isEmpty()) { UiKit.toast(this, "请填写远端 IP"); return; }
        if (lastFile.isEmpty()) { UiKit.toast(this, "请先选择文件"); return; }
        LocalNetworkServer.get(this).sendHttp(host,
                "[文件] " + lastFile + " (" + (lastSize / 1024) + " KB) · 本机留存");
        UiKit.toast(this, "已提交发送，可在联网服务页查看日志");
    }

    private void refresh() {
        if (listBox == null || isFinishing()) return;
        listBox.removeAllViews();
        Cursor c = null;
        try {
            c = hub.files();
            if (!c.moveToFirst()) {
                listBox.addView(UiKit.text(this, "暂无文件记录", 12, UiKit.TEXT_MUTED));
                return;
            }
            do {
                String name = c.getString(c.getColumnIndex("name"));
                long size = c.getLong(c.getColumnIndex("size"));
                TextView t = UiKit.text(this, "▸ " + name + "  " + (size / 1024) + " KB", 12, UiKit.TEXT_SUB);
                t.setPadding(0, UiKit.dp(this, 5), 0, UiKit.dp(this, 5));
                listBox.addView(t);
            } while (c != null && c.moveToNext());
        } catch (Throwable t) {
            listBox.addView(UiKit.text(this, "读取失败：" + t.getClass().getSimpleName(), 12, UiKit.DANGER));
        } finally { if (c != null) try { c.close(); } catch (Throwable ignored) {} }
    }

    @Override protected void onResume() { super.onResume();  }

}
