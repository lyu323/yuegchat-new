package com.yuegchat.app.ui;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.yuegchat.app.utils.ProfileStore;
import com.yuegchat.app.utils.SessionManager;
import com.yuegchat.app.core.BaseActivity;

/** 会员中心 / 装扮中心：本地版的外观权益页，不再错误跳到二维码中心。 */
public class MemberCenterActivity extends BaseActivity {

    private LinearLayout box;
    private TextView valueTheme, valueRadius, valueStatus;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { UiKit.applyImmersive(this); UiKit.applyTheme(this); } catch (Throwable ignored) {}
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(UiKit.BG);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = UiKit.dp(this, 16);
        box.setPadding(p, UiKit.dp(this, 24), p, UiKit.dp(this, 40));
        sv.addView(box, new ScrollView.LayoutParams(-1, -2));
        setContentView(sv);

        box.addView(UiKit.header(this, "会员中心",
                "本地装扮 · 主题外观 · 权益状态，全部本机生效",
                new View.OnClickListener() { @Override public void onClick(View v) { UiKit.back(MemberCenterActivity.this); } }));

        String account = SessionManager.getInstance(this).getAccountId();
        LinearLayout head = UiKit.card(this);
        head.addView(UiKit.text(this, "👑  " + ProfileStore.displayName(this, account), 18, UiKit.TEXT));
        TextView sub = UiKit.text(this, "账号 " + account + " · 本地访客 VIP 展示", 12, UiKit.TEXT_MUTED);
        sub.setPadding(0, UiKit.dp(this, 6), 0, 0);
        head.addView(sub);
        box.addView(head);

        box.addView(UiKit.section(this, "主题与装扮"));
        valueTheme = UiKit.text(this, "", 12, UiKit.TEXT_SUB);
        LinearLayout tc = UiKit.card(this); tc.addView(valueTheme); box.addView(tc);
        box.addView(UiKit.iconRow(this, "切换主题强调色", "6 套配色，全 App 统一换色", UiKit.accentName(this),
                new View.OnClickListener() { @Override public void onClick(View v) {
                    int cur = UiKit.prefs(MemberCenterActivity.this).getInt("accent", 0);
                    UiKit.prefs(MemberCenterActivity.this).edit().putInt("accent", (cur + 1) % UiKit.ACCENT_COUNT).commit();
                    UiKit.applyTheme(MemberCenterActivity.this);
                    UiKit.toast(MemberCenterActivity.this, "已切换为「" + UiKit.accentName(MemberCenterActivity.this) + "」");
                    recreate();
                } }));
        valueRadius = UiKit.text(this, "", 12, UiKit.TEXT_SUB);
        LinearLayout rc = UiKit.card(this); rc.addView(valueRadius); box.addView(rc);
        box.addView(UiKit.iconRow(this, "卡片圆角风格", "紧凑 / 标准 / 圆润 / 胶囊", UiKit.radiusName(this),
                new View.OnClickListener() { @Override public void onClick(View v) {
                    int cur = UiKit.prefs(MemberCenterActivity.this).getInt("radius", 1);
                    UiKit.prefs(MemberCenterActivity.this).edit().putInt("radius", (cur + 1) % UiKit.RADIUS_COUNT).commit();
                    UiKit.toast(MemberCenterActivity.this, "已切换为「" + UiKit.radiusName(MemberCenterActivity.this) + "」");
                    recreate();
                } }));
        box.addView(UiKit.iconRow(this, "界面字号", "小 / 标准 / 大 / 特大", UiKit.textScaleName(this),
                new View.OnClickListener() { @Override public void onClick(View v) {
                    int cur = UiKit.prefs(MemberCenterActivity.this).getInt("text_scale", 1);
                    UiKit.prefs(MemberCenterActivity.this).edit().putInt("text_scale", (cur + 1) % 4).commit();
                    recreate();
                } }));
        box.addView(UiKit.iconRow(this, "我的二维码", "前往二维码中心查看加好友码 / 付款码", "打开",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    UiKit.go(MemberCenterActivity.this, QRCenterActivity.class);
                } }));

        box.addView(UiKit.section(this, "权益状态"));
        valueStatus = UiKit.text(this, "", 12, UiKit.TEXT_SUB);
        LinearLayout sc = UiKit.card(this); sc.addView(valueStatus); box.addView(sc);
        box.addView(UiKit.iconRow(this, "专属装扮", "本地主题配色已全部开放，无需联网", "已开放", null));
        box.addView(UiKit.iconRow(this, "云端数据", "本地版远程后端已关闭，数据只存本机", "离线", null));
        box.addView(UiKit.iconRow(this, "备份与还原", "导出 / 导入本地数据", "打开",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    try { com.yuegchat.app.core.Router.start(MemberCenterActivity.this, new android.content.Intent(MemberCenterActivity.this,
                            com.yuegchat.app.activities.BackupRestoreActivity.class)); }
                    catch (Throwable t) { UiKit.toast(MemberCenterActivity.this, "打开失败"); }
                } }));

        LinearLayout note = UiKit.card(this);
        note.addView(UiKit.text(this,
                "「开通会员」在本地版只是展示入口：本 App 没有支付与账号后端，\n"
              + "不会产生任何扣费，也不上传资料。主题、圆角、字号等装扮权益已全部可用。",
                11, UiKit.TEXT_SUB));
        LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-1, -2);
        nlp.topMargin = UiKit.dp(this, 14);
        box.addView(note, nlp);
        refresh();
    }

    private void refresh() {
        if (valueTheme != null)
            valueTheme.setText("当前主题：" + UiKit.accentName(this) + " · 第 "
                    + (UiKit.prefs(this).getInt("accent", 0) + 1) + "/" + UiKit.ACCENT_COUNT + " 套");
        if (valueRadius != null)
            valueRadius.setText("当前圆角：" + UiKit.radiusName(this) + " · 卡片/按钮/输入框统一生效");
        if (valueStatus != null)
            valueStatus.setText("会员标识：VIP会员（本地展示）\n网络状态：离线，数据不出本机");
    }

}
