package com.yuegchat.app.plugins;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Iterator;
import java.util.List;
import com.yuegchat.app.ui.UiKit;
import com.yuegchat.app.core.BaseActivity;

/* loaded from: /home/runner/work/yuegchat/yuegchat/unpacked/YUegChat_1_0_1-beatyu_7z/YUegChat_1.0.1-beatyu/classes.dex */
public class PluginActivity extends BaseActivity {
    private static final int REQ_IMPORT = 1001;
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
        textView.setText("🧩 插件管理");
        textView.setTextColor(UiKit.C_00D8C6);
        textView.setTextSize(20.0f);
        textView.setTypeface(null, 1);
        linearLayout2.addView(textView, new LinearLayout.LayoutParams(0, -2, 1.0f));
        TextView textView2 = new TextView(this);
        textView2.setText("插件市场");
        textView2.setTextColor(UiKit.C_FFD700);
        textView2.setTextSize(13.0f);
        textView2.setPadding(dp(12), dp(6), dp(12), dp(6));
        textView2.setBackground(border("#FFD700"));
        textView2.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.plugins.PluginActivity$$ExternalSyntheticLambda2
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                PluginActivity.this.m149lambda$onCreate$0$comyuegchatapppluginsPluginActivity(view);
            }
        });
        linearLayout2.addView(textView2);
        linearLayout.addView(linearLayout2);
        LinearLayout linearLayout3 = new LinearLayout(this);
        linearLayout3.setOrientation(0);
        linearLayout3.setPadding(dp(16), 0, dp(16), dp(12));
        linearLayout3.setGravity(17);
        String[][] strArr = {new String[]{"📥 导入插件", "#00D8C6"}, new String[]{"📖 开发指南", "#297BFF"}, new String[]{"❓ 使用说明", "#FFD700"}};
        int i = 0;
        for (int i2 = strArr.length; i < i2; i2 = strArr.length) {
            String[] strArr2 = strArr[i];
            TextView textView3 = new TextView(this);
            textView3.setText(strArr2[0]);
            textView3.setTextColor(-1);
            textView3.setTextSize(13.0f);
            textView3.setPadding(dp(18), dp(10), dp(18), dp(10));
            textView3.setBackground(bg("#1A" + strArr2[1].substring(1), strArr2[1]));
            final int i3 = strArr2[0].contains("导入") ? 0 : (strArr2[0].contains("使用说明") ? 2 : 1);
            textView3.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.plugins.PluginActivity$$ExternalSyntheticLambda3
                @Override // android.view.View.OnClickListener
                public final void onClick(View view) {
                    PluginActivity.this.m150lambda$onCreate$1$comyuegchatapppluginsPluginActivity(i3, view);
                }
            });
            linearLayout3.addView(textView3);
            i++;
        }
        linearLayout.addView(linearLayout3);
        LinearLayout linearLayout4 = new LinearLayout(this);
        this.listLayout = linearLayout4;
        linearLayout4.setOrientation(1);
        this.listLayout.setPadding(dp(12), 0, dp(12), dp(16));
        linearLayout.addView(this.listLayout);
        refreshList();
    }

    /* renamed from: lambda$onCreate$0$com-yuegchat-app-plugins-PluginActivity, reason: not valid java name */
    public /* synthetic */ void m149lambda$onCreate$0$comyuegchatapppluginsPluginActivity(View view) {
        startActivity(new Intent(this, (Class<?>) PluginMarketActivity.class));
    }

    /* renamed from: lambda$onCreate$1$com-yuegchat-app-plugins-PluginActivity, reason: not valid java name */
    public /* synthetic */ void m150lambda$onCreate$1$comyuegchatapppluginsPluginActivity(int i, View view) {
        if (i == 0) {
            openFilePicker();
        } else if (i == 2) {
            new AlertDialog.Builder(this).setTitle("插件使用说明")
                    .setMessage(PluginChannels.usage("com.yuegchat.hello", "插件"))
                    .setPositiveButton("知道了", null).show();
        } else {
            startActivity(new Intent(this, (Class<?>) PluginDevGuideActivity.class));
        }
    }

    private void refreshList() {
        this.listLayout.removeAllViews();
        List<PluginInfo> list = this.pm.loadedPlugins;
        if (list.isEmpty()) {
            TextView textView = new TextView(this);
            textView.setText("暂无插件\n点击「导入插件」安装.ycplugin文件\n或前往「插件市场」浏览");
            textView.setTextColor(UiKit.C_868FB8);
            textView.setTextSize(13.0f);
            textView.setGravity(17);
            textView.setPadding(0, dp(40), 0, 0);
            this.listLayout.addView(textView);
            return;
        }
        Iterator<PluginInfo> it = list.iterator();
        while (it.hasNext()) {
            this.listLayout.addView(buildCard(it.next()));
        }
    }

    private LinearLayout buildCard(final PluginInfo pluginInfo) {
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setPadding(dp(16), dp(14), dp(16), dp(10));
        linearLayout.setBackground(bg("#131729", "#1A00D8C6"));
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(-1, -2);
        layoutParams.setMargins(0, 0, 0, dp(8));
        linearLayout.setLayoutParams(layoutParams);
        LinearLayout linearLayout2 = new LinearLayout(this);
        linearLayout2.setOrientation(0);
        linearLayout2.setGravity(16);
        TextView textView = new TextView(this);
        textView.setText(pluginInfo.name);
        textView.setTextColor(-1);
        textView.setTextSize(15.0f);
        textView.setTypeface(null, 1);
        linearLayout2.addView(textView, new LinearLayout.LayoutParams(0, -2, 1.0f));
        TextView textView2 = new TextView(this);
        textView2.setText("v" + pluginInfo.version + " | " + pluginInfo.author);
        textView2.setTextColor(UiKit.C_868FB8);
        textView2.setTextSize(11.0f);
        linearLayout2.addView(textView2);
        linearLayout.addView(linearLayout2);
        TextView textView3 = new TextView(this);
        textView3.setText(pluginInfo.description.isEmpty() ? "无描述" : pluginInfo.description);
        textView3.setTextColor(UiKit.C_868FB8);
        textView3.setTextSize(12.0f);
        textView3.setPadding(0, dp(4), 0, dp(4));
        linearLayout.addView(textView3);
        TextView tagView = new TextView(this);
        tagView.setText(PluginChannels.tagLine(pluginInfo.id));
        tagView.setTextColor(PluginChannels.needsShell(pluginInfo.id) ? UiKit.C_FFD700 : UiKit.C_868FB8);
        tagView.setTextSize(10.0f);
        tagView.setPadding(0, 0, 0, dp(4));
        linearLayout.addView(tagView);
        LinearLayout linearLayout3 = new LinearLayout(this);
        linearLayout3.setOrientation(0);
        linearLayout3.setPadding(0, dp(6), 0, 0);
        linearLayout3.setGravity(GravityCompat.END);
        String str = pluginInfo.enable ? "✅ 已启用" : "⏸ 已禁用";
        TextView textView4 = new TextView(this);
        textView4.setText(str);
        textView4.setTextColor(Color.parseColor(pluginInfo.enable ? "#00D8C6" : "#868FB8"));
        textView4.setTextSize(11.0f);
        textView4.setPadding(0, 0, dp(12), 0);
        linearLayout3.addView(textView4);
        TextView textView5 = new TextView(this);
        textView5.setText(pluginInfo.enable ? "禁用" : "启用");
        textView5.setTextColor(Color.parseColor(pluginInfo.enable ? "#FF9100" : "#00D8C6"));
        textView5.setTextSize(12.0f);
        textView5.setPadding(dp(12), dp(5), dp(12), dp(5));
        textView5.setBackground(border(pluginInfo.enable ? "#FF9100" : "#00D8C6"));
        textView5.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.plugins.PluginActivity$$ExternalSyntheticLambda4
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                PluginActivity.this.m145lambda$buildCard$2$comyuegchatapppluginsPluginActivity(pluginInfo, view);
            }
        });
        linearLayout3.addView(textView5);
        TextView textView6 = new TextView(this);
        textView6.setText("卸载");
        textView6.setTextColor(UiKit.C_FF2A48);
        textView6.setTextSize(12.0f);
        textView6.setPadding(dp(12), dp(5), dp(12), dp(5));
        textView6.setBackground(border("#FF2A48"));
        LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(-2, -2);
        layoutParams2.leftMargin = dp(8);
        textView6.setLayoutParams(layoutParams2);
        final String str2 = pluginInfo.id;
        final String str3 = pluginInfo.name;
        textView6.setOnClickListener(new View.OnClickListener() { // from class: com.yuegchat.app.plugins.PluginActivity$$ExternalSyntheticLambda5
            @Override // android.view.View.OnClickListener
            public final void onClick(View view) {
                PluginActivity.this.m147lambda$buildCard$4$comyuegchatapppluginsPluginActivity(str3, str2, view);
            }
        });
        linearLayout3.addView(textView6);
        TextView useView = new TextView(this);
        useView.setText("使用");
        useView.setTextColor(UiKit.C_00D8C6);
        useView.setTextSize(12.0f);
        useView.setPadding(dp(12), dp(5), dp(12), dp(5));
        useView.setBackground(border("#00D8C6"));
        LinearLayout.LayoutParams ulp = new LinearLayout.LayoutParams(-2, -2);
        ulp.leftMargin = dp(8);
        useView.setLayoutParams(ulp);
        useView.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                new AlertDialog.Builder(PluginActivity.this).setTitle("插件用法")
                        .setMessage(PluginChannels.usage(pluginInfo.id, pluginInfo.name))
                        .setPositiveButton("知道了", null).show();
            }
        });
        linearLayout3.addView(useView);
        linearLayout.addView(linearLayout3);
        return linearLayout;
    }

    /* renamed from: lambda$buildCard$2$com-yuegchat-app-plugins-PluginActivity, reason: not valid java name */
    public /* synthetic */ void m145lambda$buildCard$2$comyuegchatapppluginsPluginActivity(PluginInfo pluginInfo, View view) {
        if (pluginInfo.enable) {
            this.pm.disablePlugin(pluginInfo.id);
        } else {
            this.pm.enablePlugin(pluginInfo.id);
        }
        refreshList();
    }

    /* renamed from: lambda$buildCard$4$com-yuegchat-app-plugins-PluginActivity, reason: not valid java name */
    public /* synthetic */ void m147lambda$buildCard$4$comyuegchatapppluginsPluginActivity(String str, final String str2, View view) {
        new AlertDialog.Builder(this).setTitle("卸载插件").setMessage("确定卸载 " + str + "?").setPositiveButton("卸载", new DialogInterface.OnClickListener() { // from class: com.yuegchat.app.plugins.PluginActivity$$ExternalSyntheticLambda1
            @Override // android.content.DialogInterface.OnClickListener
            public final void onClick(DialogInterface dialogInterface, int i) {
                PluginActivity.this.m146lambda$buildCard$3$comyuegchatapppluginsPluginActivity(str2, dialogInterface, i);
            }
        }).setNegativeButton("取消", (DialogInterface.OnClickListener) null).show();
    }

    /* renamed from: lambda$buildCard$3$com-yuegchat-app-plugins-PluginActivity, reason: not valid java name */
    public /* synthetic */ void m146lambda$buildCard$3$comyuegchatapppluginsPluginActivity(String str, DialogInterface dialogInterface, int i) {
        this.pm.uninstallPlugin(str);
        refreshList();
    }

    private void openFilePicker() {
        try {
            startActivityForResult(new Intent("android.intent.action.GET_CONTENT").setType("*/*").addCategory("android.intent.category.OPENABLE"), 1001);
        } catch (Exception unused) {
            manualImport();
        }
    }

    private void manualImport() {
        final EditText editText = new EditText(this);
        editText.setHint("/sdcard/plugin.ycplugin");
        editText.setTextColor(-1);
        editText.setHintTextColor(UiKit.C_868FB8);
        new AlertDialog.Builder(this).setTitle("导入插件").setView(editText).setPositiveButton("安装", new DialogInterface.OnClickListener() { // from class: com.yuegchat.app.plugins.PluginActivity$$ExternalSyntheticLambda0
            @Override // android.content.DialogInterface.OnClickListener
            public final void onClick(DialogInterface dialogInterface, int i) {
                PluginActivity.this.m148lambda$manualImport$5$comyuegchatapppluginsPluginActivity(editText, dialogInterface, i);
            }
        }).setNegativeButton("取消", (DialogInterface.OnClickListener) null).show();
    }

    /* renamed from: lambda$manualImport$5$com-yuegchat-app-plugins-PluginActivity, reason: not valid java name */
    public /* synthetic */ void m148lambda$manualImport$5$comyuegchatapppluginsPluginActivity(EditText editText, DialogInterface dialogInterface, int i) {
        String trim = editText.getText().toString().trim();
        if (trim.isEmpty()) {
            return;
        }
        File file = new File(trim);
        if (!file.exists()) {
            Toast.makeText(this, "文件不存在", 0).show();
            return;
        }
        boolean installPlugin = this.pm.installPlugin(file);
        Toast.makeText(this, installPlugin ? "安装成功" : "安装失败", 0).show();
        if (installPlugin) {
            refreshList();
        }
    }

    @Override // androidx.fragment.app.FragmentActivity, androidx.activity.ComponentActivity, android.app.Activity
    protected void onActivityResult(int i, int i2, Intent intent) {
        super.onActivityResult(i, i2, intent);
        if (i != 1001 || i2 != -1 || intent == null || intent.getData() == null) {
            return;
        }
        try {
            Uri data = intent.getData();
            File file = new File(getCacheDir(), "import_plugin.ycplugin");
            InputStream openInputStream = getContentResolver().openInputStream(data);
            FileOutputStream fileOutputStream = new FileOutputStream(file);
            byte[] bArr = new byte[8192];
            while (true) {
                int read = openInputStream.read(bArr);
                if (read == -1) {
                    break;
                } else {
                    fileOutputStream.write(bArr, 0, read);
                }
            }
            openInputStream.close();
            fileOutputStream.close();
            boolean installPlugin = this.pm.installPlugin(file);
            Toast.makeText(this, installPlugin ? "安装成功" : "安装失败", 0).show();
            if (installPlugin) {
                refreshList();
            }
        } catch (Exception unused) {
            Toast.makeText(this, "读取失败", 0).show();
        }
    }

    private GradientDrawable bg(String str, String str2) {
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(Color.parseColor(str));
        gradientDrawable.setCornerRadius(dp(14));
        gradientDrawable.setStroke(1, Color.parseColor(str2));
        return gradientDrawable;
    }

    private GradientDrawable border(String str) {
        GradientDrawable gradientDrawable = new GradientDrawable();
        gradientDrawable.setColor(0);
        gradientDrawable.setCornerRadius(dp(12));
        gradientDrawable.setStroke(1, Color.parseColor(str));
        return gradientDrawable;
    }

    private int dp(int i) {
        return (int) (i * getResources().getDisplayMetrics().density);
    }
}
