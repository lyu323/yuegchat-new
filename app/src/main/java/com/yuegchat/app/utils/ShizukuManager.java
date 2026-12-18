package com.yuegchat.app.utils;

import android.content.Context;
import android.os.Build;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.InputStream;
import java.io.InputStreamReader;

/* loaded from: /home/runner/work/yuegchat/yuegchat/unpacked/YUegChat_1_0_1-beatyu_7z/YUegChat_1.0.1-beatyu/classes.dex */
public class ShizukuManager {
    private static final String RISH_DIR = "rish_bin";
    private static String deployedPath;

    public static boolean deploy(Context context) {
        try {
            File file = new File(context.getFilesDir(), RISH_DIR);
            if (!file.exists()) {
                file.mkdirs();
            }
            File file2 = new File(file, "rish");
            File file3 = new File(file, "rish_shizuku.dex");
            if (file2.exists() && file3.exists()) {
                if (!file2.canExecute()) {
                    fixRishPermission(context);
                }
                deployedPath = file2.getAbsolutePath();
                return true;
            }
            copyAsset(context, "rish", file2);
            copyAsset(context, "rish_shizuku.dex", file3);
            fixRishPermission(context);
            fixPkg(file2);
            deployedPath = file2.getAbsolutePath();
            return true;
        } catch (Exception unused) {
            return false;
        }
    }

    public static boolean fixRishPermission(Context context) {
        try {
            File file = new File(getRishPath(context));
            if (!file.exists()) {
                return false;
            }
            file.setExecutable(true, false);
            if (!file.canExecute()) {
                new ProcessBuilder("chmod", "755", file.getAbsolutePath()).start().waitFor();
            }
            if (!file.canExecute()) {
                Runtime.getRuntime().exec(new String[]{"sh", "-c", "chmod 755 " + file.getAbsolutePath()}).waitFor();
            }
            return file.canExecute();
        } catch (Exception unused) {
            return false;
        }
    }

    private static void copyAsset(Context context, String str, File file) throws Exception {
        InputStream open = context.getAssets().open(str);
        FileOutputStream fileOutputStream = new FileOutputStream(file);
        byte[] bArr = new byte[8192];
        while (true) {
            int read = open.read(bArr);
            if (read <= 0) {
                open.close();
                fileOutputStream.close();
                return;
            }
            fileOutputStream.write(bArr, 0, read);
        }
    }

    private static void fixPkg(File file) throws Exception {
        StringBuilder sb = new StringBuilder();
        sb.append("export RISH_APPLICATION_ID=com.yuegchat.app\n");
        BufferedReader bufferedReader = new BufferedReader(new FileReader(file));
        while (true) {
            String readLine = bufferedReader.readLine();
            if (readLine != null) {
                if (readLine.contains("RISH_APPLICATION_ID=")) {
                    readLine = "[ -z \"$RISH_APPLICATION_ID\" ] && export RISH_APPLICATION_ID=\"com.yuegchat.app\"";
                }
                sb.append(readLine);
                sb.append("\n");
            } else {
                bufferedReader.close();
                FileWriter fileWriter = new FileWriter(file);
                fileWriter.write(sb.toString());
                fileWriter.close();
                return;
            }
        }
    }

    public static boolean isAvailable(Context context) {
        if (deployedPath == null || !new File(deployedPath).exists()) {
            return new File(getRishPath(context)).exists();
        }
        return true;
    }

    public static String getRishPath(Context context) {
        String str = deployedPath;
        return str != null ? str : new File(context.getFilesDir(), "rish_bin/rish").getAbsolutePath();
    }

    public static String diagnose(Context context) {
        File file = new File(getRishPath(context));
        StringBuilder sb = new StringBuilder();
        sb.append("══════ Shizuku 诊断 ══════\n");
        sb.append("rish存在: ");
        sb.append(file.exists() ? "✅" : "❌");
        sb.append("\n");
        if (file.exists()) {
            sb.append("可执行: ");
            sb.append(file.canExecute() ? "✅" : "❌ (需chmod)");
            sb.append("\n");
            sb.append("大小: ");
            sb.append(file.length());
            sb.append(" bytes\n");
        }
        sb.append("RISH_APPLICATION_ID: com.yuegchat.app\n");
        sb.append("路径: ");
        sb.append(getRishPath(context));
        sb.append("\n");
        sb.append("设备: ");
        sb.append(Build.MODEL);
        sb.append("\n");
        sb.append("ABI: ");
        sb.append(Build.SUPPORTED_ABIS[0]);
        sb.append("\n\n");
        sb.append("── 快速操作 ──\n");
        if (!file.exists()) {
            sb.append("🔧 点击「部署」按钮\n");
        } else if (!file.canExecute()) {
            sb.append("🔧 点击「部署」修复权限\n");
        } else {
            sb.append("✅ 点击「授权」触发Shizuku弹窗\n");
            sb.append("   授权后点击「诊断」查看状态\n");
        }
        return sb.toString();
    }

    /** 会触发软重启 / adbd 重启 / USB 重配置的命令黑名单 */
    private static String dangerous(String c) {
        if (c == null) return "空命令";
        String s = c.toLowerCase();
        String[] bad = {"reboot", "sys.powerctl", "stop adbd", "start adbd",
                "setprop sys.usb.config", "setprop service.adb.tcp.port",
                "settings put global adb_wifi_enabled", "am restart", "pkill system_server",
                "killall system_server", "svc power", "fastboot", "recovery", "factory_reset"};
        for (String b : bad) if (s.contains(b)) return b;
        return null;
    }

    public static boolean checkShizukuAvailable(Context context) {
        String execute = execute(context, "echo SHIZUKU_OK", 5000);
        return execute != null && execute.contains("SHIZUKU_OK");
    }

    public static String execute(Context context, String str, int i) {
        // 软重启防护：终端允许执行 shell，但拦截会重启 adbd / system_server / 整机的命令
        String danger = dangerous(str);
        if (danger != null) return "✘ 已拦截：" + danger + "\n（此操作会触发系统重启或 adbd 重启，已禁用）";
        StringBuilder sb = new StringBuilder();
        try {
            if (!isAvailable(context)) {
                deploy(context);
                if (!isAvailable(context)) {
                    return "❌ rish未部署，请点击「部署」按钮";
                }
            }
            String rishPath = getRishPath(context);
            File file = new File(rishPath);
            if (!file.canExecute()) {
                fixRishPermission(context);
                if (!file.canExecute()) {
                    return "❌ rish无执行权限，请点击「修复权限」";
                }
            }
            ProcessBuilder processBuilder = new ProcessBuilder("sh", "-c", "export RISH_APPLICATION_ID=com.yuegchat.app && " + rishPath + " -c \"" + str.replace("\"", "\\\"") + "\"");
            processBuilder.environment().put("RISH_APPLICATION_ID", "com.yuegchat.app");
            processBuilder.redirectErrorStream(true);
            Process start = processBuilder.start();
            BufferedReader bufferedReader = new BufferedReader(new InputStreamReader(start.getInputStream()));
            long currentTimeMillis = System.currentTimeMillis();
            while (true) {
                String readLine = bufferedReader.readLine();
                if (readLine == null) {
                    break;
                }
                sb.append(readLine);
                sb.append("\n");
                if (i > 0 && System.currentTimeMillis() - currentTimeMillis > i) {
                    start.destroy();
                    sb.append("[超时]\n");
                    break;
                }
            }
            start.waitFor();
            int exitValue = start.exitValue();
            if (exitValue == 127) {
                sb.append("⚠️ 退出码127：Shizuku未授权或rish不可执行\n");
            } else if (exitValue == 1) {
                sb.append("⚠️ 退出码1：权限不足或命令错误\n");
            } else if (exitValue != 0) {
                sb.append("[退出码: ");
                sb.append(exitValue);
                sb.append("]\n");
            }
        } catch (Exception e) {
            sb.append("异常: ");
            sb.append(e.getMessage());
        }
        return sb.toString().trim();
    }

    public static void triggerAuthorization(final Context context, final Runnable runnable) {
        new Thread(new Runnable() { // from class: com.yuegchat.app.utils.ShizukuManager$$ExternalSyntheticLambda0
            @Override // java.lang.Runnable
            public final void run() {
                ShizukuManager.lambda$triggerAuthorization$1(context, runnable);
            }
        }).start();
    }

    static /* synthetic */ void lambda$triggerAuthorization$1(Context context, final Runnable runnable) {
        deploy(context);
        execute(context, "echo SHIZUKU_OK", 8000).contains("SHIZUKU_OK");
        if (runnable != null) {
            context.getMainExecutor().execute(new Runnable() { // from class: com.yuegchat.app.utils.ShizukuManager$$ExternalSyntheticLambda1
                @Override // java.lang.Runnable
                public final void run() {
                    runnable.run();
                }
            });
        }
    }

    public static String getDeviceInfo(Context context) {
        return "型号: " + Build.MODEL + "\nSDK: " + Build.VERSION.SDK_INT + "\nABI: " + Build.SUPPORTED_ABIS[0] + "\n" + diagnose(context);
    }
}
