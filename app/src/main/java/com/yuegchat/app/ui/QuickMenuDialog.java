package com.yuegchat.app.ui;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;

import com.yuegchat.app.R;
import com.yuegchat.app.core.Actions;
import com.yuegchat.app.core.AppLog;
import com.yuegchat.app.core.Icons;
import com.yuegchat.app.core.XmlUi;
import com.yuegchat.app.ui.UiKit;

/**
 * 「快捷功能」右上角下拉菜单（1.0.25 改为 QQ 式）。
 *
 * 按图二版式：锚定右上角 ＋ 的白底圆角小卡片，黑色单色线性图标 + 16sp 黑字、
 * 无标题 / 无副标题 / 无渐变线 / 无取消按钮 / 无箭头，点项或点外部即消失。
 * 9 项动作与 Actions 动作表同源，功能一个不少；PopupWindow 而非 Dialog，
 * 生命周期与返回键行为都跟随宿主页面，不会出现 BadTokenException。
 */
public final class QuickMenuDialog {

    private static volatile PopupWindow current;

    private QuickMenuDialog() {}

    public static void show(final Activity a, View anchor) {
        if (a == null || a.isFinishing()) return;
        if (android.os.Build.VERSION.SDK_INT >= 17 && a.isDestroyed()) return;
        try { dismiss(); } catch (Throwable ignored) {}
        try {
            View root = LayoutInflater.from(a).inflate(R.layout.popup_quick_menu, null);
            LinearLayout box = XmlUi.v(root, R.id.popup_items);
            final String[] labels = Actions.labels();
            final String[] icons = Actions.icons();
            final PopupWindow[] holder = new PopupWindow[1];
            final int ink = 0xFF1A1A1A;
            int dp22 = UiKit.dp(a, 24);

            for (int i = 0; i < labels.length; i++) {
                final int idx = i;
                LinearLayout row = (LinearLayout) LayoutInflater.from(a)
                        .inflate(R.layout.view_quick_menu_item, null);
                ImageView ic = XmlUi.v(row, R.id.menu_icon);
                try {
                    ic.setImageDrawable(new android.graphics.drawable.BitmapDrawable(
                            a.getResources(), Icons.bitmap(icons[i], ink, dp22)));
                } catch (Throwable ignored) {}
                ((TextView) XmlUi.v(row, R.id.menu_title)).setText(labels[i]);
                row.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        dismiss();
                        // 动作分发自带 try/catch 与 Router 兜底，任何异常都不会杀进程
                        Actions.run(a, idx);
                    }
                });
                box.addView(row);
            }

            final PopupWindow pw = new PopupWindow(root,
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, true);
            pw.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            pw.setOutsideTouchable(true);
            pw.setFocusable(true);
            try { pw.setElevation(UiKit.dp(a, 8)); } catch (Throwable ignored) {}
            // 动画：轻微淡入，不做整屏渐变的重活
            try { pw.setAnimationStyle(android.R.style.Animation_Dialog); } catch (Throwable ignored) {}
            holder[0] = pw;
            current = pw;
            pw.setOnDismissListener(new PopupWindow.OnDismissListener() {
                @Override public void onDismiss() { if (current == holder[0]) current = null; }
            });

            int w = a.getResources().getDisplayMetrics().widthPixels;
            int width = Math.min((int) (w * 0.66f), UiKit.dp(a, 260));
            try { pw.setWidth(width); } catch (Throwable ignored) {}

            // 锚定：右下角对齐 ＋，向右偏移让小箭头一侧贴近屏幕边缘
            int[] loc = new int[2];
            if (anchor != null) { try { anchor.getLocationInWindow(loc); } catch (Throwable ignored) {} }
            int xOff = anchor == null ? -UiKit.dp(a, 12) : -UiKit.dp(a, 6);
            int yOff = anchor == null ? UiKit.dp(a, 48) : UiKit.dp(a, 4);
            try {
                if (anchor != null) pw.showAsDropDown(anchor, xOff, yOff, Gravity.END);
                else pw.showAtLocation(a.getWindow().getDecorView(), Gravity.TOP | Gravity.END, xOff, yOff);
            } catch (Throwable t) {
                AppLog.e("QuickMenuDialog.show", t);
                try { pw.showAtLocation(a.getWindow().getDecorView(), Gravity.TOP | Gravity.END,
                        UiKit.dp(a, 8), UiKit.dp(a, 96)); }
                catch (Throwable t2) { AppLog.e("QuickMenuDialog.fallback", t2); UiKit.toast(a, "菜单打开失败"); }
            }
        } catch (Throwable t) {
            AppLog.e("QuickMenuDialog", t);
            try { UiKit.toast(a, "菜单打开失败"); } catch (Throwable ignored) {}
        }
    }

    /** 页面销毁时由 BaseActivity 统一收掉，避免窗口泄漏 */
    public static void dismiss() {
        PopupWindow p = current;
        current = null;
        if (p != null) { try { p.dismiss(); } catch (Throwable ignored) {} }
    }
}
