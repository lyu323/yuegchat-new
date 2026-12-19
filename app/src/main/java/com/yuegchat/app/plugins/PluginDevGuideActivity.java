package com.yuegchat.app.plugins;

import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.yuegchat.app.ui.UiKit;
import com.yuegchat.app.core.BaseActivity;

/* loaded from: /home/runner/work/yuegchat/yuegchat/unpacked/YUegChat_1_0_1-beatyu_7z/YUegChat_1.0.1-beatyu/classes.dex */
public class PluginDevGuideActivity extends BaseActivity {
    @Override // androidx.fragment.app.FragmentActivity, androidx.activity.ComponentActivity, androidx.core.app.ComponentActivity, android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        LinearLayout linearLayout = new LinearLayout(this);
        linearLayout.setOrientation(1);
        linearLayout.setBackgroundColor(UiKit.C_080A14);
        ScrollView scrollView = new ScrollView(this);
        scrollView.addView(linearLayout);
        setContentView(scrollView);
        TextView textView = new TextView(this);
        textView.setText("🧩 YUegChat 插件开发指南");
        textView.setTextColor(UiKit.C_00D8C6);
        textView.setTextSize(20.0f);
        textView.setPadding(dp(16), dp(40), dp(16), dp(12));
        linearLayout.addView(textView);
        addSection(linearLayout, "📦 插件结构", "插件是一个 .ycplugin 文件（实际是 ZIP），包含：\n\nplugin.json — 插件元信息\nmain.js — 插件主逻辑（JavaScript）\n可选：icon.png — 插件图标");
        addSection(linearLayout, "📝 plugin.json 格式", "{\n  \"id\": \"com.example.myplugin\",\n  \"name\": \"我的插件\",\n  \"version\": \"1.0.0\",\n  \"author\": \"你的名字\",\n  \"description\": \"插件描述\",\n  \"main\": \"main.js\",\n  \"permissions\": [\"terminal\",\"storage\"]\n}");
        addSection(linearLayout, "⚡ main.js 模板", "// YUegChat 插件模板\nfunction onLoad() {\n  print('插件已加载！');\n  // 注册命令\n  registerCommand('hello', (args)=>{\n    return 'Hello, '+args.join(' ');\n  });\n}\n\nfunction onUnload() {\n  print('插件已卸载');\n}\n\n// 可用API：\n// print(msg) — 输出到终端\n// registerCommand(name, handler) — 注册命令\n// getStorage() / setStorage(key,val) — 持久化存储\n// httpGet(url) / httpPost(url,body) — 网络请求");
        addSection(linearLayout, "🔧 可用权限", "terminal — 终端访问\nstorage — 文件存储\nnetwork — 网络请求\nnotification — 发送通知");
        addSection(linearLayout, "📤 如何打包", "1. 创建上述文件结构\n2. 用 ZIP 打包：zip myplugin.ycplugin plugin.json main.js\n3. 在 YUegChat 插件管理 → 导入插件\n4. 选择 .ycplugin 文件即可安装");
        addSection(linearLayout, "💡 示例插件", "// 问候插件 - 发送问候语\nfunction onLoad(){\n  registerCommand('greet',(args)=>{\n    let name=args[0]||'世界';\n    return '你好，'+name+'！';\n  });\n}");
    }

    private void addSection(LinearLayout linearLayout, String str, String str2) {
        TextView textView = new TextView(this);
        textView.setText(str);
        textView.setTextColor(UiKit.C_00D8C6);
        textView.setTextSize(16.0f);
        textView.setPadding(dp(16), dp(16), dp(16), dp(4));
        linearLayout.addView(textView);
        TextView textView2 = new TextView(this);
        textView2.setText(str2);
        textView2.setTextColor(UiKit.C_868FB8);
        textView2.setTextSize(12.0f);
        textView2.setPadding(dp(16), dp(4), dp(16), dp(10));
        textView2.setBackgroundColor(UiKit.C_111520);
        textView2.setTypeface(Typeface.MONOSPACE);
        linearLayout.addView(textView2);
    }

    private int dp(int i) {
        return (int) (i * getResources().getDisplayMetrics().density);
    }
}
