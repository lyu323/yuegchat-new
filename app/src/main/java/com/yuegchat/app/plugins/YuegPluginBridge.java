package com.yuegchat.app.plugins;

import android.content.Context;
import android.util.Log;
import android.widget.Toast;

/* loaded from: /home/runner/work/yuegchat/yuegchat/unpacked/YUegChat_1_0_1-beatyu_7z/YUegChat_1.0.1-beatyu/classes.dex */
public class YuegPluginBridge {
    private static final String TAG = "YuegPluginBridge";
    private final Context context;
    private final PluginInfo pluginInfo;

    public YuegPluginBridge(Context context, PluginInfo pluginInfo) {
        this.context = context;
        this.pluginInfo = pluginInfo;
    }

    public void sendMessage(String str, String str2) {
        Log.d(TAG, "Plugin sendMessage to " + str + ": " + str2);
        Context context = this.context;
        StringBuilder sb = new StringBuilder();
        sb.append("发送消息: ");
        sb.append(str2);
        Toast.makeText(context, sb.toString(), 0).show();
    }

    public String execShell(String str) {
        Log.d(TAG, "Plugin execShell: " + str);
        String[] strArr = {"rm -rf", "format", "wipe", "factory-reset"};
        for (int i = 0; i < 4; i++) {
            if (str.toLowerCase().contains(strArr[i])) {
                Log.w(TAG, "Blocked dangerous command: " + str);
                return "Error: Command blocked for security";
            }
        }
        return (this.pluginInfo.permissions == null || !this.pluginInfo.permissions.contains("shizuku.shell")) ? "Error: Plugin lacks shizuku.shell permission" : "Shell command executed (mock)";
    }

    public void toast(String str) {
        Toast.makeText(this.context, str, 0).show();
    }

    public void log(String str) {
        Log.d("Plugin[" + this.pluginInfo.name + "]", str);
    }

    public void on(String str, Object obj) {
        Log.d(TAG, "Plugin registered event: " + str);
    }
}
