package com.yuegchat.app;

import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.os.Build;
import com.yuegchat.app.ui.UiKit;


/** 全局初始化：崩溃留栈、通知渠道、外观偏好。 */
public class App extends Application {
    public static final String CHANNEL_ID = "yuegchat_messages";
    public static final String CHANNEL_NAME = "消息通知";
    public static final String CRASH_FILE = "yueg_crash.txt";

    public static android.app.Application app() { return AppHolder.app; }

    @Override
    public void onCreate() {
        super.onCreate();
        AppHolder.app = this;
        // 最早生成安装级唯一账号：所有页面拿到的都不是共享的 teg00000000
        try { com.yuegchat.app.utils.SessionManager.ensureUniqueAccount(this); }
        catch (Throwable t) { com.yuegchat.app.core.AppLog.e("ensureUniqueAccount", t); }
        // 1.0.13：升级为设备级稳定账号（卸载重装不换号），旧账号数据自动迁移
        try { com.yuegchat.app.core.Identity.ensureStable(this); }
        catch (Throwable t) { com.yuegchat.app.core.AppLog.e("ensureStable", t); }
        try { installCrashHandler(); } catch (Throwable ignored) {}
        // 1.0.22：主线程 Looper 守卫，点击/刷新回调抛异常不再导致进程被杀
        try { com.yuegchat.app.core.MainLooperGuard.install(this); } catch (Throwable ignored) {}
        try { createNotificationChannel(); } catch (Throwable ignored) {}
        try { com.yuegchat.app.core.AppLog.d("RustCore " + com.yuegchat.app.core.RustCore.version()); } catch (Throwable ignored) {}
        // 启动即拉起局域网 / 本机服务 / 蓝牙，用户不必先去工具页手动点「启动」
        try { com.yuegchat.app.net.TransportHub.init(this); } catch (Throwable ignored) {}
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
                      UiKit.applyTextScale(a, a.getWindow().getDecorView());
                      com.yuegchat.app.core.IconStamp.watch(a); } catch (Throwable ignored) {}
            }
            @Override public void onActivityStarted(android.app.Activity a) {}
            @Override public void onActivityResumed(android.app.Activity a) {
                try { com.yuegchat.app.core.IconStamp.watch(a); } catch (Throwable ignored) {}
            }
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
            final android.app.Application app = AppHolder.app;
            // 统一留痕（主线程由 MainLooperGuard 记录，这里主要接后台线程）
            try { com.yuegchat.app.core.CrashLog.write(app,
                    "uncaught/" + (thread == null ? "?" : thread.getName()), ex); }
            catch (Throwable ignored) {}

            // 非主线程崩溃：默认处理器会杀掉整个进程，正是「点个功能 App 突然消失」的元凶。
            // 这里只记录并让该线程自然结束，进程与界面保持存活。
            boolean main = thread != null && thread == android.os.Looper.getMainLooper().getThread();
            if (!main) {
                if (app != null) {
                    final String msg = "后台任务异常已隔离：" + com.yuegchat.app.core.CrashLog.shortCause(ex);
                    try { com.yuegchat.app.core.AppExecutors.main(new Runnable() {
                        @Override public void run() {
                            try { com.yuegchat.app.ui.UiKit.toast(app, msg); } catch (Throwable ignored) {}
                        }
                    }); } catch (Throwable ignored) {}
                }
                return;
            }

            // 主线程兜底：guard 已安装时不会走到这里；万一走到，尝试恢复主页但绝不 killProcess
            if (app != null && !crashLoop(app)) {
                try {
                    android.content.Intent i = new android.content.Intent(app,
                            com.yuegchat.app.activities.HomeActivity.class);
                    i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK
                            | android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    i.putExtra("crash_recover", true);
                    app.startActivity(i);
                    return;
                } catch (Throwable ignored) {}
            }
            if (previous != null) previous.uncaughtException(thread, ex);
        }

        /** 60 秒内 3 次以上视为崩溃循环，不再自动重启 */
        private boolean crashLoop(android.content.Context c) {
            try {
                android.content.SharedPreferences sp =
                        c.getSharedPreferences("yuegchat_crash", android.content.Context.MODE_PRIVATE);
                long now = System.currentTimeMillis();
                long last = sp.getLong("window_start", 0L);
                int n = sp.getInt("count", 0);
                if (now - last > 60000L) { n = 0; last = now; }
                n++;
                sp.edit().putLong("window_start", last).putInt("count", n).commit();
                return n > 3;
            } catch (Throwable t) { return true; }
        }

        private String shortCause(Throwable ex) {
            return com.yuegchat.app.core.CrashLog.shortCause(ex);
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
