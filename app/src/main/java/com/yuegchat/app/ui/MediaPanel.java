package com.yuegchat.app.ui;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * 1.0.51 · 聊天加号面板（QQ 图 + 微信图结合）。
 *
 * 旧版「发送媒体」是一个居中列表弹窗（CyberBuilder.setItems），只有三项 + 取消，
 * 与 QQ / 微信「输入栏下方展开的图标网格」体验完全不一致。
 * 现在改成贴底的 3×4 网格：图标徽标 + 文案，点外部收起，顶部带 YEC 媒体管线状态。
 *
 * 全部动作都映射到工程里已存在的能力，不做空壳入口：
 * 相册/拍摄/视频/文件走 YecMedia.importUri（加密信封），音视频走加密会话，
 * 钱包/文件传输/收藏/云端数据走既有页面。
 */
public final class MediaPanel {

    public static final int ALBUM = 1, CAMERA = 2, VIDEO = 3, FILE = 4,
            VOICE_CALL = 5, VIDEO_CALL = 6, LOCATION = 7, FILE_HUB = 8,
            RED_PACK = 9, TRANSFER = 10, FAVORITE = 11, CLOUD = 12;

    private static final String[][] ITEMS = {
            {"🖼", "相册", "ALBUM"}, {"📷", "拍摄", "CAMERA"},
            {"🎬", "发送视频", "VIDEO"}, {"📁", "发送文件", "FILE"},
            {"📞", "语音通话", "VOICE_CALL"}, {"📹", "视频通话", "VIDEO_CALL"},
            {"📍", "位置", "LOCATION"}, {"🗂", "文件传输", "FILE_HUB"},
            {"🧧", "红包", "RED_PACK"}, {"💸", "转账", "TRANSFER"},
            {"⭐", "收藏", "FAVORITE"}, {"☁", "云端数据", "CLOUD"},
    };

    public interface Action { void on(int action); }

    private MediaPanel() {}

    public static Dialog show(final Activity a, final Action action) {
        final Dialog d = new Dialog(a);
        try { d.requestWindowFeature(Window.FEATURE_NO_TITLE); } catch (Throwable ignored) {}
        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackground(UiKit.round(UiKit.C_141A26, 18, a));
        int pad = UiKit.dp(a, 14);
        root.setPadding(pad, UiKit.dp(a, 12), pad, UiKit.dp(a, 28));

        // 顶部：标题 + 收起，中间嵌 YEC 媒体管线状态（两系统融入 App 的可观测入口）
        LinearLayout bar = new LinearLayout(a);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        TextView t = UiKit.text(a, "发送媒体", 15, UiKit.TEXT);
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        bar.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        TextView close = UiKit.text(a, "收起 ✕", 12, UiKit.accent(a));
        close.setPadding(UiKit.dp(a, 10), UiKit.dp(a, 4), UiKit.dp(a, 4), UiKit.dp(a, 4));
        close.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { try { d.dismiss(); } catch (Throwable ignored) {} }
        });
        bar.addView(close);
        root.addView(bar);
        TextView tip = UiKit.text(a, "YEC 媒体管线 · 强制加密 · 分块 64KB · 限额与篡改拒绝", 10,
                UiKit.TEXT_FAINT);
        tip.setPadding(0, UiKit.dp(a, 2), 0, UiKit.dp(a, 10));
        root.addView(tip);
        root.addView(UiKit.divider(a));

        // 3 行 × 4 列图标网格
        for (int r = 0; r < 3; r++) {
            LinearLayout row = new LinearLayout(a);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, UiKit.dp(a, 12), 0, UiKit.dp(a, 4));
            for (int col = 0; col < 4; col++) {
                final int idx = r * 4 + col;
                if (idx >= ITEMS.length) {
                    row.addView(new View(a), new LinearLayout.LayoutParams(0, 1, 1f));
                    continue;
                }
                LinearLayout cell = new LinearLayout(a);
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setGravity(Gravity.CENTER_HORIZONTAL);
                TextView icon = UiKit.text(a, ITEMS[idx][0], 22, UiKit.TEXT);
                icon.setGravity(Gravity.CENTER);
                icon.setBackground(UiKit.round(UiKit.C_1C2333, 14, a));
                int sz = UiKit.dp(a, 46);
                cell.addView(icon, new LinearLayout.LayoutParams(sz, sz));
                TextView label = UiKit.text(a, ITEMS[idx][1], 11, UiKit.TEXT_SUB);
                label.setGravity(Gravity.CENTER);
                label.setPadding(0, UiKit.dp(a, 6), 0, 0);
                cell.addView(label);
                final int act = actionOf(ITEMS[idx][2]);
                cell.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        try { d.dismiss(); } catch (Throwable ignored) {}
                        if (action != null) try { action.on(act); } catch (Throwable ignored) {}
                    }
                });
                UiKit.press(cell);
                row.addView(cell, new LinearLayout.LayoutParams(0, -2, 1f));
            }
            root.addView(row);
        }
        d.setContentView(root);
        try {
            Window w = d.getWindow();
            if (w != null) {
                w.setGravity(Gravity.BOTTOM);
                w.setLayout(-1, -2);
                w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                w.setDimAmount(0.55f);
            }
            d.setCanceledOnTouchOutside(true);
        } catch (Throwable ignored) {}
        try { d.show(); } catch (Throwable ignored) {}
        return d;
    }

    private static int actionOf(String k) {
        if ("ALBUM".equals(k)) return ALBUM;
        if ("CAMERA".equals(k)) return CAMERA;
        if ("VIDEO".equals(k)) return VIDEO;
        if ("FILE".equals(k)) return FILE;
        if ("VOICE_CALL".equals(k)) return VOICE_CALL;
        if ("VIDEO_CALL".equals(k)) return VIDEO_CALL;
        if ("LOCATION".equals(k)) return LOCATION;
        if ("FILE_HUB".equals(k)) return FILE_HUB;
        if ("RED_PACK".equals(k)) return RED_PACK;
        if ("TRANSFER".equals(k)) return TRANSFER;
        if ("FAVORITE".equals(k)) return FAVORITE;
        return CLOUD;
    }

    /** 自检用：面板契约（12 格、3×4、动作齐全），不触发任何 UI */
    public static boolean selfTest() {
        return ITEMS.length == 12 && actionOf("ALBUM") == ALBUM
                && actionOf("CLOUD") == CLOUD && actionOf("TRANSFER") == TRANSFER
                && actionOf("VIDEO_CALL") == VIDEO_CALL;
    }

    public static String status() { return "聊天加号面板 · 3×4 网格 12 项 · 贴底可收起"; }
}
