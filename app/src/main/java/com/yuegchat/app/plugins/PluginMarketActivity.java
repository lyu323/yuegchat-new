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

/* loaded from: /home/runner/work/yuegchat/yuegchat/unpacked/YUegChat_1_0_1-beatyu_7z/YUegChat_1.0.1-beatyu/classes.dex */
public class PluginMarketActivity extends AppCompatActivity {
    private final String[][] MARKET_PLUGINS = {new String[]{"com.yuegchat.hello", "Hello World", "1.0.0", "YUegChat官方", "问候/时间/计算器示例插件", "内置"}, new String[]{"com.yuegchat.terminal", "终端增强", "1.0.0", "YUegChat官方", "终端快捷命令/脚本执行", "内置"}, new String[]{"com.yuegchat.filemgr", "文件管理器", "0.9.0", "社区", "SD卡文件浏览与管理", "即将上线"}, new String[]{"com.yuegchat.vibrate", "震动反馈", "1.0.1", "社区", "自定义震动模式/通知震动", "即将上线"}};
    private LinearLayout listLayout;
    private PluginManager pm;

    @Override // androidx.fragment.app.FragmentActivity, androidx.activity.ComponentActivity, androidx.core.app.ComponentActivity, android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        this.pm = PluginManager.getInstance(this);
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setBackgroundColor(Color.parseColor("#080A14"));
        ScrollView scrollView = new ScrollView(this);
        scrollView.addView(linearLayout);
        setContentView(scrollView);
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(0);
        linearLayout2.setPadding(dp(16), dp(40), dp(16), dp(12));
        linearLayout2.setGravity(16);
        TextView textView = new TextView(this);
        textView.setText("← 返回");
        textView.setTextColor(Color.parseColor("#00D8C6"));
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
        textView3.setTextColor(Color.parseColor("#00D8C6"));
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
        textView2.setTextColor(Color.parseColor("#868FB8"));
        textView2.setTextSize(11.0f);
        linearLayout2.addView(textView2);
        linearLayout.addView(linearLayout2);
        TextView textView3 = new TextView(this);
        textView3.setText(str4 + " | " + str5);
        textView3.setTextColor(Color.parseColor("#868FB8"));
        textView3.setTextSize(11.0f);
        textView3.setPadding(0, dp(4), 0, 0);
        linearLayout.addView(textView3);
        final boolean z = this.pm.findPlugin(str) != null;
        if ("内置".equals(str6)) {
            TextView textView4 = new TextView(this);
            textView4.setText(z ? "✅ 已安装" : "⬇ 安装");
            textView4.setTextColor(Color.parseColor(z ? "#00D8C6" : "#FFD700"));
            textView4.setTextSize(12.0f);
            textView4.setGravity(17);
            textView4.setPadding(0, dp(8), 0, dp(4));
            textView4.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.plugins.PluginMarketActivity$$ExternalSyntheticLambda3
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    PluginMarketActivity.this.m155lambda$buildItem$2$comyuegchatapppluginsPluginMarketActivity(z, str, view);
                }
            });
            linearLayout.addView(textView4);
        } else {
            TextView textView5 = new TextView(this);
            textView5.setText("🔒 " + str6);
            textView5.setTextColor(Color.parseColor("#868FB8"));
            textView5.setTextSize(12.0f);
            textView5.setGravity(17);
            textView5.setPadding(0, dp(8), 0, dp(4));
            linearLayout.addView(textView5);
        }
        return linearLayout;
    }

    /* renamed from: lambda$buildItem$2$com-yuegchat-app-plugins-PluginMarketActivity, reason: not valid java name */
    public /* synthetic */ void m155lambda$buildItem$2$comyuegchatapppluginsPluginMarketActivity(boolean z, String str, View view) {
        if (z) {
            Toast.makeText(this, "已安装", 0).show();
        } else {
            installBuiltin(str);
        }
    }

    private void installBuiltin(String str) {
        try {
            String[] strArr = {"plugin.json", "main.js"};
            File file = new File(getFilesDir(), "plugins/" + str);
            file.mkdirs();
            for (int i = 0; i < 2; i++) {
                String str2 = strArr[i];
                try {
                    InputStream open = getAssets().open("plugin_template/" + str2);
                    FileOutputStream fileOutputStream = new FileOutputStream(new File(file, str2));
                    byte[] bArr = new byte[4096];
                    while (true) {
                        int read = open.read(bArr);
                        if (read == -1) {
                            break;
                        } else {
                            fileOutputStream.write(bArr, 0, read);
                        }
                    }
                    open.close();
                    fileOutputStream.close();
                } catch (Exception unused) {
                    if (str2.equals("plugin.json")) {
                        new FileWriter(new File(file, str2)).append((CharSequence) ("{\"id\":\"" + str + "\",\"name\":\"Hello World\",\"version\":\"1.0.0\",\"author\":\"YUegChat\",\"description\":\"示例插件\"}")).close();
                    } else {
                        new FileWriter(new File(file, str2)).append((CharSequence) "function onLoad(){print('Plugin loaded');}\nfunction onUnload(){print('Plugin unloaded');}").close();
                    }
                }
            }
            PluginInfo pluginInfo = new PluginInfo();
            pluginInfo.id = str;
            pluginInfo.name = "Hello World";
            pluginInfo.version = "1.0.0";
            pluginInfo.author = "YUegChat";
            pluginInfo.description = "内置示例插件";
            pluginInfo.enable = false;
            pluginInfo.folderPath = file.getAbsolutePath();
            pluginInfo.packPath = file.getAbsolutePath() + ".ycplugin";
            pluginInfo.entry = "main.js";
            this.pm.loadedPlugins.add(pluginInfo);
            this.pm.enablePlugin(str);
            Toast.makeText(this, "安装成功！已自动启用", 0).show();
            recreate();
        } catch (Exception e) {
            Toast.makeText(this, "安装失败: " + e.getMessage(), 0).show();
        }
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
            textView.setTextColor(Color.parseColor("#868FB8"));
            textView.setTextSize(12.0f);
            linearLayout.addView(textView);
            EditText editText = new EditText(this);
            editText.setTextColor(-1);
            editText.setHintTextColor(Color.parseColor("#444"));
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
