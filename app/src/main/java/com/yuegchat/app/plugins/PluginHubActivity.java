package com.yuegchat.app.plugins;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.yuegchat.app.ui.UiKit;

import java.util.List;

/** 插件快捷动作：把已启用插件按使用场景铺开，点一下立刻执行真实动作。 */
public class PluginHubActivity extends Activity {

    private LinearLayout box, resultBox;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try { UiKit.applyImmersive(this); UiKit.applyTheme(this); } catch (Throwable ignored) {}
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(UiKit.BG);
        box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = UiKit.dp(this, 16);
        box.setPadding(pad, UiKit.dp(this, 24), pad, UiKit.dp(this, 40));
        sv.addView(box, new ScrollView.LayoutParams(-1, -2));
        setContentView(sv);

        box.addView(UiKit.header(this, "插件快捷动作",
                "聊天 / 我的 / 动态 / 二维码 / 终端，点一下立即生效",
                new View.OnClickListener() { @Override public void onClick(View v) { UiKit.back(PluginHubActivity.this); } }));

        box.addView(UiKit.row(this, "插件市场", "共 32 个内置插件，安装更多", "打开",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    UiKit.go(PluginHubActivity.this, PluginMarketActivity.class);
                } }));
        box.addView(UiKit.row(this, "插件管理", "启用 / 禁用 / 卸载 / 使用说明", "打开",
                new View.OnClickListener() { @Override public void onClick(View v) {
                    UiKit.go(PluginHubActivity.this, PluginActivity.class);
                } }));

        List<PluginInfo> all = PluginActions.enabled(this);
        String[] scenes = {"聊天", "我的", "动态", "二维码/联网", "终端", "全局"};
        for (final String sc : scenes) {
            List<PluginInfo> group = new java.util.ArrayList<PluginInfo>();
            for (PluginInfo p : all) if (sc.equals(PluginChannels.scene(p.id))) group.add(p);
            if (group.isEmpty()) continue;
            box.addView(UiKit.section(this, "场景 · " + sc + "（" + group.size() + "）"));
            for (final PluginInfo p : group) {
                box.addView(UiKit.row(this, "▸ " + p.name,
                        PluginChannels.tagLine(p.id) + "  " + (p.description == null ? "" : p.description),
                        "执行", new View.OnClickListener() {
                            @Override public void onClick(View v) { execute(p); }
                        }));
                gap();
            }
        }
        if (all.isEmpty()) {
            LinearLayout card = UiKit.card(this);
            card.addView(UiKit.text(this, "还没有已启用的插件。\n到「插件市场」安装后，这里会按场景列出并可直接执行。",
                    13, UiKit.TEXT_SUB));
            box.addView(card);
        }

        box.addView(UiKit.section(this, "执行结果"));
        resultBox = UiKit.card(this);
        resultBox.addView(UiKit.text(this, "点击任意插件查看结果", 12, UiKit.TEXT_MUTED));
        box.addView(resultBox);
    }

    private void gap() {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(-1, UiKit.dp(this, 6)));
        box.addView(v);
    }

    private void execute(final PluginInfo p) {
        final PluginActions.Result r = PluginActions.run(this, p.id, "");
        if (r.insert != null && !r.insert.isEmpty()) {
            // 快捷动作页没有输入框，插入类动作改成复制到剪贴板
            UiKit.copy(this, p.name, r.insert);
        }
        if (r.toast != null && !r.toast.isEmpty()) UiKit.toast(this, r.toast);
        resultBox.removeAllViews();
        resultBox.addView(UiKit.text(this, "▸ " + p.name + " · [" + PluginChannels.scene(p.id) + "]",
                13, UiKit.accent(this)));
        TextView out = UiKit.text(this, r.message == null || r.message.isEmpty()
                ? (r.insert == null || r.insert.isEmpty() ? "动作已执行" : "已复制：" + r.insert) : r.message,
                12, UiKit.TEXT_SUB);
        out.setTextIsSelectable(true);
        out.setPadding(0, UiKit.dp(this, 8), 0, 0);
        resultBox.addView(out);
    }
    /** 系统返回键同样回到主页，避免直接退出 App */
    @Override public void onBackPressed() { UiKit.back(this); }


}
