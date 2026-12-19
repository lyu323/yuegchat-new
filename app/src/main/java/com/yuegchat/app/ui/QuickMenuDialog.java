package com.yuegchat.app.ui;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.yuegchat.app.R;
import com.yuegchat.app.core.Actions;
import com.yuegchat.app.core.AppLog;
import com.yuegchat.app.core.Icons;
import com.yuegchat.app.core.XmlUi;
import com.yuegchat.app.ui.UiKit;

/**
 * 「快捷功能」弹窗（1.0.24 复原原版外观）。
 *
 * 按原版截图 1:1 复刻：dialog_bg 的青→紫顶部缩进渐变线 + 20dp 圆角描边卡片、
 * 公文包图标标题行与 ✕ 关闭、渐变分隔线、内嵌整块圆角列表卡片
 * （矢量图标 / 主标题 / 副标题 / › 箭头 / 缩进分隔线）、右下角圆角描边「取消」。
 * 不再走 CyberBuilder 通用弹窗路径，避免通用组件迭代把这套版式带偏。
 */
public final class QuickMenuDialog {

    private QuickMenuDialog() {}

    public static Dialog show(final Activity a) {
        final Dialog d = new Dialog(a);
        try {
            d.requestWindowFeature(Window.FEATURE_NO_TITLE);
            int accent = UiKit.accent(a);

            // 外层卡片：dialog_bg 自带「顶部缩进渐变线 + 青色描边 + 圆角」
            LinearLayout card = new LinearLayout(a);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackgroundResource(R.drawable.dialog_bg);

            // 标题行：图标 + 标题 + ✕
            LinearLayout head = new LinearLayout(a);
            head.setOrientation(LinearLayout.HORIZONTAL);
            head.setGravity(Gravity.CENTER_VERTICAL);
            head.setPadding(UiKit.dp(a, 20), UiKit.dp(a, 24), UiKit.dp(a, 16), UiKit.dp(a, 14));
            try { head.addView(Icons.view(a, Icons.TOOLBOX, 22, accent)); } catch (Throwable ignored) {}
            TextView tv = UiKit.text(a, "快捷功能", 17, UiKit.TEXT);
            tv.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, -2, 1f);
            tlp.leftMargin = UiKit.dp(a, 10);
            tv.setLayoutParams(tlp);
            head.addView(tv);
            TextView close = UiKit.text(a, "✕", 16, accent);
            close.setPadding(UiKit.dp(a, 10), UiKit.dp(a, 4), UiKit.dp(a, 4), UiKit.dp(a, 4));
            close.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { safeDismiss(d); }
            });
            UiKit.press(close);
            head.addView(close);
            card.addView(head);

            View div = new View(a);
            GradientDrawable dg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    new int[]{0x0000E5FF, 0x6600E5FF, 0x0000E5FF});
            div.setBackground(dg);
            card.addView(div, new LinearLayout.LayoutParams(-1, UiKit.dp(a, 1)));

            // 内容：整块圆角内卡片里的滚动列表
            ScrollView sv = (ScrollView) XmlUi.quickDialog(a);
            LinearLayout box = XmlUi.v(sv, R.id.quick_box);
            final Dialog[] holder = new Dialog[1];
            holder[0] = d;
            final String[] labels = Actions.labels();
            final String[] icons = Actions.icons();
            final String[] subs = Actions.subs();
            for (int i = 0; i < labels.length; i++) {
                final int idx = i;
                LinearLayout row = (LinearLayout) XmlUi.quickItem(a);
                ImageView ic = XmlUi.v(row, R.id.quick_icon);
                try {
                    ic.setImageDrawable(new android.graphics.drawable.BitmapDrawable(
                            a.getResources(), Icons.bitmap(icons[i], accent, UiKit.dp(a, 22))));
                } catch (Throwable ignored) {}
                ((TextView) XmlUi.v(row, R.id.quick_title)).setText(labels[i]);
                ((TextView) XmlUi.v(row, R.id.quick_sub)).setText(i < subs.length ? subs[i] : "");
                UiKit.press(row);
                row.setOnClickListener(new View.OnClickListener() {
                    @Override public void onClick(View v) {
                        safeDismiss(holder[0]);
                        // 动作分发自带 try/catch 与 Router 兜底，任何异常都不会杀进程
                        Actions.run(a, idx);
                    }
                });
                box.addView(row);
                if (i != labels.length - 1) box.addView(UiKit.xmlDivider(a));
            }
            LinearLayout wrap = new LinearLayout(a);
            wrap.setOrientation(LinearLayout.VERTICAL);
            wrap.setPadding(UiKit.dp(a, 20), UiKit.dp(a, 16), UiKit.dp(a, 20), UiKit.dp(a, 8));
            wrap.addView(sv);
            card.addView(wrap, new LinearLayout.LayoutParams(-1, -2));

            // 底部：右对齐圆角描边「取消」
            LinearLayout btns = new LinearLayout(a);
            btns.setOrientation(LinearLayout.HORIZONTAL);
            btns.setGravity(Gravity.END);
            btns.setPadding(UiKit.dp(a, 18), UiKit.dp(a, 6), UiKit.dp(a, 18), UiKit.dp(a, 18));
            TextView cancel = UiKit.text(a, "取消", 14, UiKit.C_00E5FF);
            cancel.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
            cancel.setGravity(Gravity.CENTER);
            cancel.setPadding(UiKit.dp(a, 22), UiKit.dp(a, 11), UiKit.dp(a, 22), UiKit.dp(a, 11));
            cancel.setBackgroundResource(R.drawable.dialog_btn_outline);
            cancel.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { safeDismiss(d); }
            });
            UiKit.press(cancel);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-2, -2);
            clp.leftMargin = UiKit.dp(a, 8);
            cancel.setLayoutParams(clp);
            btns.addView(cancel);
            card.addView(btns, new LinearLayout.LayoutParams(-1, -2));

            d.setContentView(card);
            Window w = d.getWindow();
            if (w != null) {
                w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
                w.setDimAmount(0.72f);
                int width = (int) (a.getResources().getDisplayMetrics().widthPixels * 0.88);
                w.setLayout(width, LinearLayout.LayoutParams.WRAP_CONTENT);
            }
            d.setCanceledOnTouchOutside(false);
            // 生命周期守卫：Activity 正在结束时 show() 会抛 BadTokenException
            if (a.isFinishing()) return d;
            if (android.os.Build.VERSION.SDK_INT >= 17 && a.isDestroyed()) return d;
            d.show();
        } catch (Throwable t) {
            AppLog.e("QuickMenuDialog", t);
            try { UiKit.toast(a, "菜单打开失败"); } catch (Throwable ignored) {}
        }
        return d;
    }

    private static void safeDismiss(Dialog d) {
        if (d == null) return;
        try { d.dismiss(); } catch (Throwable t) { AppLog.e("QuickMenuDialog.dismiss", t); }
    }
}
