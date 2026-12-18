package com.yuegchat.app;

import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.os.Build;
import android.util.Log;

import com.yuegchat.app.ui.UiKit;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;

/** 全局初始化：崩溃留栈、通知渠道、外观偏好。 */
public class App extends Application {
    public static final String CHANNEL_ID = "yuegchat_messages";
    public static final String CHANNEL_NAME = "消息通知";
    public static final String CRASH_FILE = "yueg_crash.txt";

    @Override
    public void onCreate() {
        super.onCreate();
        try { installCrashHandler(); } catch (Throwable ignored) {}
        try { createNotificationChannel(); } catch (Throwable ignored) {}
        try { installUiHooks(); } catch (Throwable ignored) {}
    }

    @Override
    protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(base);
        try { installCrashHandler(); } catch (Throwable ignored) {}
    }

    /** 统一外观钩子：每个页面创建后自动应用主题色、沉浸式状态栏与字号档位 */
    private void installUiHooks() {
        UiKit.applyTheme(this);
        registerActivityLifecycleCallbacks(new ActivityLifecycleCallbacks() {
            @Override public void onActivityCreated(android.app.Activity a, android.os.Bundle b) {
                try { UiKit.applyTheme(a); UiKit.applyImmersive(a);
                      UiKit.applyTextScale(a, a.getWindow().getDecorView()); } catch (Throwable ignored) {}
            }
            @Override public void onActivityStarted(android.app.Activity a) {}
            @Override public void onActivityResumed(android.app.Activity a) {}
            @Override public void onActivityPaused(android.app.Activity a) {}
            @Override public void onActivityStopped(android.app.Activity a) {}
            @Override public void onActivitySaveInstanceState(android.app.Activity a, android.os.Bundle b) {}
            @Override public void onActivityDestroyed(android.app.Activity a) {}
        });
    }

    private void installCrashHandler() {
        final Thread.UncaughtExceptionHandler old = Thread.getDefaultUncaughtExceptionHandler();
        if (old instanceof CrashHandler) return;
        Thread.setDefaultUncaughtExceptionHandler(new CrashHandler(old));
    }

    private static final class CrashHandler implements Thread.UncaughtExceptionHandler {
        private final Thread.UncaughtExceptionHandler previous;
        CrashHandler(Thread.UncaughtExceptionHandler p) { previous = p; }

        @Override
        public void uncaughtException(Thread thread, Throwable ex) {
            try {
                StringWriter sw = new StringWriter();
                PrintWriter pw = new PrintWriter(sw);
                pw.println("time=" + new java.util.Date());
                pw.println("thread=" + thread.getName());
                ex.printStackTrace(pw);
                Throwable cause = ex.getCause();
                while (cause != null) {
                    pw.println("--- caused by ---");
                    cause.printStackTrace(pw);
                    cause = cause.getCause();
                }
                pw.flush();
                Log.e("YUegChat", "uncaught exception\n" + sw.toString());
                Application app = AppHolder.app;
                if (app != null) {
                    File f = new File(app.getFilesDir(), CRASH_FILE);
                    FileOutputStream out = new FileOutputStream(f, false);
                    out.write(sw.toString().getBytes("UTF-8"));
                    out.flush();
                    out.close();
                }
            } catch (Throwable ignored) {}
            if (previous != null) previous.uncaughtException(thread, ex);
        }
    }

    /** 供崩溃处理器拿到 Application，避免静态强引用泄漏 */
    static final class AppHolder { static Application app; }

    private void createNotificationChannel() {
        AppHolder.app = this;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL_ID, CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("YUegChat 本地消息通知");
            ch.enableVibration(true);
            ch.setShowBadge(true);
            NotificationManager nm = (NotificationManager) getSystemService(NotificationManager.class);
            if (nm != null) nm.createNotificationChannel(ch);
        }
        // 预热外观偏好，避免首帧读取抖动
        UiKit.prefs(this);
    }
}
