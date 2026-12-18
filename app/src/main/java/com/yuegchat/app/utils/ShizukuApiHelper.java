package com.yuegchat.app.utils;

import android.app.Activity;
import android.content.Context;
import android.widget.Toast;
import java.io.File;

/* loaded from: /home/runner/work/yuegchat/yuegchat/unpacked/YUegChat_1_0_1-beatyu_7z/YUegChat_1.0.1-beatyu/classes.dex */
public class ShizukuApiHelper {
    private static final String PERMISSION = "moe.shizuku.manager.permission.API";
    private static final String SHIZUKU_SERVICE = "moe.shizuku.privileged.api";
    private static boolean bound = false;

    public static boolean isShizukuRunning() {
        try {
            try {
                Object invoke = Class.forName("moe.shizuku.api.ShizukuClient").getMethod("pingBinder", new Class[0]).invoke(null, new Object[0]);
                if (invoke instanceof Boolean) {
                    if (((Boolean) invoke).booleanValue()) {
                        return true;
                    }
                }
                return false;
            } catch (Exception unused) {
                return false;
            }
        } catch (Exception unused2) {
            try {
                Object invoke2 = Class.forName("rikka.shizuku.Shizuku").getMethod("pingBinder", new Class[0]).invoke(null, new Object[0]);
                if (invoke2 instanceof Boolean) {
                    if (((Boolean) invoke2).booleanValue()) {
                        return true;
                    }
                }
            } catch (Exception ignored) {}
            return false;
        }
    }

    public static void requestPermission(Activity activity) {
        try {
            try {
                if (isPermissionGranted()) {
                    Toast.makeText(activity, "已授权，无需重复申请", 0).show();
                } else if (!isShizukuRunning()) {
                    Toast.makeText(activity, "请先打开Shizuku App启动服务", 1).show();
                } else {
                    Class.forName("rikka.shizuku.Shizuku").getMethod("requestPermission", Integer.TYPE).invoke(null, 10086);
                }
            } catch (Exception unused) {
                ShizukuManager.triggerAuthorization(activity, null);
            }
        } catch (Exception unused2) {
            try {
                Class.forName("moe.shizuku.api.ShizukuClient").getMethod("requestPermission", Integer.TYPE).invoke(null, 10086);
            } catch (Exception ignored) {}
        }
    }

    public static boolean isPermissionGranted() {
        try {
            try {
                return ((Integer) Class.forName("rikka.shizuku.Shizuku").getMethod("checkSelfPermission", new Class[0]).invoke(null, new Object[0])).intValue() == 0;
            } catch (Exception unused) {
                return false;
            }
        } catch (Exception unused2) {
            try {
                return ((Integer) Class.forName("moe.shizuku.api.ShizukuClient").getMethod("checkSelfPermission", new Class[0]).invoke(null, new Object[0])).intValue() == 0;
            } catch (Exception ignored) {
                return false;
            }
        }
    }

    public static String getStatus(Context context) {
        StringBuilder sb = new StringBuilder();
        sb.append("═══ Shizuku 状态 ═══\n");
        sb.append("服务运行: ");
        sb.append(isShizukuRunning() ? "✅" : "❌");
        sb.append("\n");
        sb.append("SDK授权: ");
        sb.append(isPermissionGranted() ? "✅" : "❌");
        sb.append("\n");
        File file = new File(ShizukuManager.getRishPath(context));
        sb.append("rish文件: ");
        sb.append(file.exists() ? "✅" : "❌");
        sb.append("\n");
        if (file.exists()) {
            sb.append("rish权限: ");
            sb.append(file.canExecute() ? "✅" : "❌需chmod");
            sb.append("\n");
        }
        sb.append("RISH_ID: com.yuegchat.app\n");
        if (file.exists() && file.canExecute()) {
            String execute = ShizukuManager.execute(context, "echo SHIZUKU_OK", 5000);
            sb.append("连接测试: ");
            sb.append((execute == null || !execute.contains("SHIZUKU_OK")) ? "❌ 授权问题" : "✅ 正常");
            sb.append("\n");
        }
        return sb.toString();
    }
}
