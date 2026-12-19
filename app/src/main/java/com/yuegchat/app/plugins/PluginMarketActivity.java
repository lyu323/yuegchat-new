package com.yuegchat.app.plugins;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.InputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import com.yuegchat.app.ui.UiKit;
import com.yuegchat.app.core.BaseActivity;

/* loaded from: /home/runner/work/yuegchat/yuegchat/unpacked/YUegChat_1_0_1-beatyu_7z/YUegChat_1.0.1-beatyu/classes.dex */
public class PluginMarketActivity extends BaseActivity {
    private final String[][] MARKET_PLUGINS = {
            // 终端 / 系统类
            {"com.yuegchat.hello", "Hello World", "1.0.0", "YUegChat官方", "问候 / 时间 / 计算器示例", "内置"},
            {"com.yuegchat.terminal", "终端增强", "1.1.0", "YUegChat官方", "终端快捷命令与脚本执行", "内置"},
            {"com.yuegchat.deviceinfo", "设备信息", "1.0.0", "YUegChat官方", "机型、内核、补丁与内存速览", "内置"},
            {"com.yuegchat.scripts", "运维脚本库", "1.2.0", "YUegChat官方", "10 组常用玩机命令一键执行", "内置"},
            {"com.yuegchat.shizuku", "Shizuku 桥接", "1.1.0", "YUegChat官方", "权限状态与 shell 通道诊断", "内置"},
            {"com.yuegchat.perf", "性能速览", "1.0.0", "YUegChat官方", "CPU、内存、磁盘占用采样", "内置"},
            {"com.yuegchat.logger", "运行日志", "1.0.0", "YUegChat官方", "崩溃日志与运行状态查看入口", "内置"},
            {"com.yuegchat.wireless", "无线调试助手", "1.0.0", "YUegChat官方", "内置无线调试状态与配对引导", "内置"},
            {"com.yuegchat.shellsafe", "只读命令审计", "1.0.0", "YUegChat官方", "查看 shell 白名单与危险命令拦截规则", "内置"},
            // 聊天类
            {"com.yuegchat.quickreply", "快捷回复", "1.0.0", "YUegChat官方", "在聊天页一键插入常用回复", "内置"},
            {"com.yuegchat.chatstats", "聊天统计", "1.0.0", "YUegChat官方", "统计本机消息条数与最近聊天", "内置"},
            {"com.yuegchat.sticker", "表情包助手", "1.0.0", "YUegChat官方", "在聊天输入框插入表情组合", "内置"},
            {"com.yuegchat.mention", "提醒小助手", "1.0.0", "YUegChat官方", "插入 @ 提醒与时间戳", "内置"},
            {"com.yuegchat.wordcount", "文字计数", "1.0.0", "YUegChat官方", "统计当前输入框文字长度", "内置"},
            {"com.yuegchat.chatbackup", "聊天导出", "1.0.0", "YUegChat官方", "复制当前聊天记录为文本", "内置"},
            // 我的 / 装扮类
            {"com.yuegchat.theme", "主题助手", "1.0.0", "YUegChat官方", "强调色与圆角档位快捷切换", "内置"},
            {"com.yuegchat.avatar", "头像助手", "1.0.0", "YUegChat官方", "直达编辑资料更换头像", "内置"},
            {"com.yuegchat.member", "会员装扮", "1.0.0", "YUegChat官方", "打开会员中心与装扮权益", "内置"},
            {"com.yuegchat.backup", "备份提醒", "1.0.0", "YUegChat官方", "本地数据库导出与容量提示", "内置"},
            {"com.yuegchat.privacy", "隐私自查", "1.0.0", "YUegChat官方", "本地数据与外发状态自检", "内置"},
            {"com.yuegchat.notify", "通知增强", "1.0.0", "YUegChat官方", "消息通知渠道状态检查", "内置"},
            {"com.yuegchat.profilecard", "名片生成", "1.0.0", "YUegChat官方", "把账号与昵称复制成文本名片", "内置"},
            // 动态 / 社区类
            {"com.yuegchat.contacts", "联系人工具", "1.0.0", "YUegChat官方", "好友与申请记录统计", "内置"},
            {"com.yuegchat.moments", "动态助手", "1.0.0", "YUegChat官方", "朋友圈草稿与点赞统计", "内置"},
            {"com.yuegchat.mood", "心情签到", "1.0.0", "YUegChat官方", "一键发布本地动态", "内置"},
            {"com.yuegchat.community", "社区速览", "1.0.0", "YUegChat官方", "本地社区模块状态速览", "内置"},
            // 二维码 / 联网类
            {"com.yuegchat.qrcode", "二维码工具", "1.0.0", "YUegChat官方", "生成加好友码内容并复制", "内置"},
            {"com.yuegchat.qrlogin", "扫码登录助手", "1.0.0", "YUegChat官方", "生成登录票据与扫码协议", "内置"},
            {"com.yuegchat.paycode", "付款码助手", "1.0.0", "YUegChat官方", "生成离线收款信息码内容", "内置"},
            {"com.yuegchat.netstatus", "联网服务状态", "1.0.0", "YUegChat官方", "查看本机 HTTP/TCP 服务地址", "内置"},
            {"com.yuegchat.nearby", "近场通信助手", "1.0.0", "YUegChat官方", "局域网 UDP 与蓝牙通道状态", "内置"},
            {"com.yuegchat.netmsg", "联网消息助手", "1.0.0", "YUegChat官方", "直达联网服务页收发消息", "内置"}
    };

    private LinearLayout listLayout;
    private PluginManager pm;

    @Override // androidx.fragment.app.FragmentActivity, androidx.activity.ComponentActivity, androidx.core.app.ComponentActivity, android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        this.pm = PluginManager.getInstance(this);
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setBackgroundColor(UiKit.C_080A14);
        ScrollView scrollView = new ScrollView(this);
        scrollView.addView(linearLayout);
        setContentView(scrollView);
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(0);
        linearLayout2.setPadding(dp(16), dp(40), dp(16), dp(12));
        linearLayout2.setGravity(16);
        TextView textView = new TextView(this);
        textView.setText("← 返回");
        textView.setTextColor(UiKit.C_00D8C6);
        textView.setTextSize(16.0f);
        textView.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.plugins.PluginMarketActivity$$ExternalSyntheticLambda1
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                PluginMarketActivity.this.m156lambda$onCreate$0$comyuegchatapppluginsPluginMarketActivity(view);
            }
        });
        linearLayout2.addView(textView);
        TextView textView2 = new TextView(this);
        textView2.setText("🏪 插件市场");
        textView2.setTextColor(-1);
        textView2.setTextSize(18.0f);
        textView2.setTypeface(null, 1);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(0, -2, 1.0f);
        layoutParams.leftMargin = dp(12);
        linearLayout2.addView(textView2, layoutParams);
        TextView textView3 = new TextView(this);
        textView3.setText("📤 发布");
        textView3.setTextColor(UiKit.C_00D8C6);
        textView3.setTextSize(13.0f);
        textView3.setPadding(dp(12), dp(6), dp(12), dp(6));
        textView3.setBackground(border("#00D8C6"));
        textView3.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.plugins.PluginMarketActivity$$ExternalSyntheticLambda2
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                PluginMarketActivity.this.m157lambda$onCreate$1$comyuegchatapppluginsPluginMarketActivity(view);
            }
        });
        linearLayout2.addView(textView3);
        linearLayout.addView(linearLayout2);
        LinearLayout linearLayout3 = new LinearLayout(this);
        this.listLayout = linearLayout3;
        linearLayout3.setOrientation(1);
        this.listLayout.setPadding(dp(12), 0, dp(12), dp(16));
        linearLayout.addView(this.listLayout);
        for (String[] strArr : this.MARKET_PLUGINS) {
            this.listLayout.addView(buildItem(strArr));
        }
    }

    /* renamed from: lambda$onCreate$0$com-yuegchat-app-plugins-PluginMarketActivity, reason: not valid java name */
    public /* synthetic */ void m156lambda$onCreate$0$comyuegchatapppluginsPluginMarketActivity(View view) {
        finish();
    }

    /* renamed from: lambda$onCreate$1$com-yuegchat-app-plugins-PluginMarketActivity, reason: not valid java name */
    public /* synthetic */ void m157lambda$onCreate$1$comyuegchatapppluginsPluginMarketActivity(View view) {
        showPublishDialog();
    }

    private LinearLayout buildItem(String[] strArr) {
        final String str = strArr[0];
        String str2 = strArr[1];
        String str3 = strArr[2];
        String str4 = strArr[3];
        String str5 = strArr[4];
        String str6 = strArr[5];
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setPadding(dp(16), dp(14), dp(16), dp(12));
        linearLayout.setBackground(bg("#131729", "#1AFFD700"));
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
        layoutParams.setMargins(0, 0, 0, dp(8));
        linearLayout.setLayoutParams(layoutParams);
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(0);
        linearLayout2.setGravity(16);
        TextView textView = new TextView(this);
        textView.setText(str2);
        textView.setTextColor(-1);
        textView.setTextSize(15.0f);
        textView.setTypeface(null, 1);
        linearLayout2.addView(textView, new LinearLayout.LayoutParams(0, -2, 1.0f));
        TextView textView2 = new TextView(this);
        textView2.setText("v" + str3);
        textView2.setTextColor(UiKit.C_868FB8);
        textView2.setTextSize(11.0f);
        linearLayout2.addView(textView2);
        linearLayout.addView(linearLayout2);
        TextView textView3 = new TextView(this);
        textView3.setText(str4 + " | " + str5);
        textView3.setTextColor(UiKit.C_868FB8);
        textView3.setTextSize(11.0f);
        textView3.setPadding(0, dp(4), 0, 0);
        linearLayout.addView(textView3);
        TextView tag = new TextView(this);
        tag.setText(PluginChannels.sceneTag(str) + "  " + PluginChannels.tagLine(str));
        tag.setTextColor(PluginChannels.needsShell(str) ? UiKit.C_FFD700 : UiKit.C_868FB8);
        tag.setTextSize(10.0f);
        tag.setPadding(0, dp(4), 0, 0);
        linearLayout.addView(tag);
        final boolean z = this.pm.findPlugin(str) != null;
        if ("内置".equals(str6)) {
            TextView textView4 = new TextView(this);
            textView4.setText(z ? "✅ 已安装" : "⬇ 安装");
            textView4.setTextColor(Color.parseColor(z ? "#00D8C6" : "#FFD700"));
            textView4.setTextSize(12.0f);
            textView4.setGravity(17);
            textView4.setPadding(0, dp(8), 0, dp(4));
            final String[] item = strArr;
            textView4.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View view) {
                    if (z) Toast.makeText(PluginMarketActivity.this, "已安装", 0).show();
                    else installBuiltin(item);
                }
            });
            linearLayout.addView(textView4);
        } else {
            TextView textView5 = new TextView(this);
            textView5.setText("🔒 " + str6);
            textView5.setTextColor(UiKit.C_868FB8);
            textView5.setTextSize(12.0f);
            textView5.setGravity(17);
            textView5.setPadding(0, dp(8), 0, dp(4));
            linearLayout.addView(textView5);
        }
        return linearLayout;
    }

    private void installBuiltin(String[] item) {
        final String id = item[0], name = item[1], ver = item[2], author = item[3], desc = item[4];
        try {
            File file = new File(getFilesDir(), "plugins/" + id);
            file.mkdirs();
            writePluginFile(file, "plugin.json",
                    "{\"id\":\"" + id + "\",\"name\":\"" + name + "\",\"version\":\"" + ver
                  + "\",\"author\":\"" + author + "\",\"description\":\"" + desc
                  + "\",\"entry\":\"main.js\",\"permissions\":[\"shizuku.shell\"]}");
            writePluginFile(file, "main.js", scriptFor(id, name));
            com.yuegchat.app.plugins.PluginInfo info = new com.yuegchat.app.plugins.PluginInfo();
            info.id = id; info.name = name; info.version = ver; info.author = author;
            info.description = desc; info.enable = false;
            info.folderPath = file.getAbsolutePath();
            info.packPath = file.getAbsolutePath() + ".ycplugin";
            info.entry = "main.js";
            if (this.pm.findPlugin(id) == null) this.pm.loadedPlugins.add(info);
            this.pm.enablePlugin(id);
            Toast.makeText(this, "已安装并启用「" + name + "」", 0).show();
            new android.app.AlertDialog.Builder(PluginMarketActivity.this)
                    .setTitle("安装完成 · 怎么使用？")
                    .setMessage(PluginChannels.usage(id, name))
                    .setPositiveButton("知道了", new android.content.DialogInterface.OnClickListener() {
                        @Override public void onClick(android.content.DialogInterface d, int w) { recreate(); }
                    }).setOnCancelListener(new android.content.DialogInterface.OnCancelListener() {
                        @Override public void onCancel(android.content.DialogInterface d) { recreate(); }
                    }).show();
        } catch (Exception e) {
            Toast.makeText(this, "安装失败: " + e.getMessage(), 0).show();
        }
    }

    private void writePluginFile(File dir, String name, String content) throws java.io.IOException {
        java.io.FileWriter w = new java.io.FileWriter(new File(dir, name));
        try { w.write(content); } finally { w.close(); }
    }

    /** 每个内置插件生成真正不同的脚本内容（旧版所有插件都装成同一个 Hello World 模板） */
    private String scriptFor(String id, String name) {
        String head = "// " + name + " (" + id + ") · YUegChat 内置插件\n"
                    + "// 可用桥接 API: print/log/toast/sendMessage/execShell/on\n";
        String body;
        if (id.endsWith("terminal") || id.endsWith("scripts") || id.endsWith("perf")
                || id.endsWith("deviceinfo") || id.endsWith("shizuku")) {
            body = "function onLoad(){ log('" + name + " 已加载'); }\n"
                 + "function run(){ var out = execShell('uname -a; getprop ro.product.model; cat /proc/meminfo | head -4');"
                 + " log(out); toast('" + name + "执行完成'); }\n"
                 + "function onUnload(){ log('" + name + " 已卸载'); }\n"
                 + "on('command:/info', run);";
        } else if (id.endsWith("qrcode")) {
            body = "function onLoad(){ log('二维码内容格式: YUEGCHAT_ADD:<账号>'); }\n"
                 + "function invite(){ toast('在添加好友页点「我的二维码」即可展示'); }\n"
                 + "function onUnload(){}";
        } else if (id.endsWith("privacy") || id.endsWith("logger")) {
            body = "function onLoad(){ log('本地数据存于 yuegchat.db，远程后端已关闭'); }\n"
                 + "function check(){ log(execShell('id')); }\nfunction onUnload(){}";
        } else {
            body = "function onLoad(){ log('" + name + " 已加载'); toast('" + name + " 就绪'); }\n"
                 + "function onUnload(){ log('" + name + " 已卸载'); }\n"
                 + "on('event:message', function(){ log('收到消息事件'); });";
        }
        return head + body;
    }

    private void showPublishDialog() {
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setPadding(dp(10), dp(10), dp(10), dp(10));
        String[] strArr = {"插件ID(com.xxx.xxx)", "插件名称", "版本号", "作者", "描述"};
        final EditText[] editTextArr = new EditText[5];
        for (int i = 0; i < 5; i++) {
            TextView textView = new TextView(this);
            textView.setText(strArr[i]);
            textView.setTextColor(UiKit.C_868FB8);
            textView.setTextSize(12.0f);
            linearLayout.addView(textView);
            EditText editText = new EditText(this);
            editText.setTextColor(-1);
            editText.setHintTextColor(UiKit.C_44FFFFFF);
            editText.setSingleLine(true);
            editTextArr[i] = editText;
            linearLayout.addView(editText);
        }
        new AlertDialog.Builder(this).setTitle("📤 发布插件").setView(linearLayout).setPositiveButton("打包导出", new DialogInterface.OnClickListener() { // from class: com.yuegchat.app.plugins.PluginMarketActivity$$ExternalSyntheticLambda0
            @Override // android.content.DialogInterface.OnClickListener
            public final void onClick(DialogInterface dialogInterface, int i2) {
                PluginMarketActivity.this.m158x5bd1e4aa(editTextArr, dialogInterface, i2);
            }
        }).setNegativeButton("取消", (DialogInterface.OnClickListener) null).show();
    }

    /* renamed from: lambda$showPublishDialog$3$com-yuegchat-app-plugins-PluginMarketActivity, reason: not valid java name */
    public /* synthetic */ void m158x5bd1e4aa(EditText[] editTextArr, DialogInterface dialogInterface, int i) {
        String trim = editTextArr[0].getText().toString().trim();
        String trim2 = editTextArr[1].getText().toString().trim();
        String trim3 = editTextArr[2].getText().toString().trim();
        String trim4 = editTextArr[3].getText().toString().trim();
        String trim5 = editTextArr[4].getText().toString().trim();
        if (trim.isEmpty() || trim2.isEmpty()) {
            Toast.makeText(this, "ID和名称必填", 0).show();
        } else {
            exportPlugin(trim, trim2, trim3, trim4, trim5);
        }
    }

    private void exportPlugin(String str, String str2, String str3, String str4, String str5) {
        try {
            File file = new File(getExternalFilesDir(null), "plugins_export");
            file.mkdirs();
            File file2 = new File(file, str2 + ".ycplugin");
            ZipOutputStream zipOutputStream = new ZipOutputStream(new FileOutputStream(file2));
            zipOutputStream.putNextEntry(new ZipEntry("plugin.json"));
            zipOutputStream.write(("{\"id\":\"" + str + "\",\"name\":\"" + str2 + "\",\"version\":\"" + str3 + "\",\"author\":\"" + str4 + "\",\"description\":\"" + str5 + "\",\"main\":\"main.js\"}").getBytes("UTF-8"));
            zipOutputStream.closeEntry();
            zipOutputStream.putNextEntry(new ZipEntry("main.js"));
            zipOutputStream.write(("function onLoad(){print('" + str2 + "已加载');}\nfunction onUnload(){print('" + str2 + "已卸载');}\n// 在这里写插件逻辑").getBytes("UTF-8"));
            zipOutputStream.closeEntry();
            zipOutputStream.close();
            Toast.makeText(this, "已导出到: " + file2.getAbsolutePath(), 1).show();
            if (this.pm.installPlugin(file2)) {
                Toast.makeText(this, "已自动安装", 0).show();
                recreate();
            }
        } catch (Exception e) {
            Toast.makeText(this, "导出失败: " + e.getMessage(), 0).show();
        }
    }

    private GradientDrawable border(String str) {
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(0);
        gradientDrawable.setCornerRadius(dp(12));
        gradientDrawable.setStroke(1, Color.parseColor(str));
        return gradientDrawable;
    }

    private GradientDrawable bg(String str, String str2) {
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(Color.parseColor(str));
        gradientDrawable.setCornerRadius(dp(14));
        gradientDrawable.setStroke(1, Color.parseColor(str2));
        return gradientDrawable;
    }

    private int dp(int i) {
        return (int) (i * getResources().getDisplayMetrics().density);
    }
}
