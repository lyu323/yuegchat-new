package com.yuegchat.app.core;

import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import com.yuegchat.app.ui.UiKit;

/**
 * 全 App 页面基类：统一沉浸式、主题色板、返回行为、刷新总线注册、异常兜底与便捷跳转。
 * 旧版 39 个页面各自在 onCreate 里重复 applyImmersive / applyTheme、各自写 onBackPressed、
 * 各自 new Handler，口径不一。子类照常 super.onCreate(b) 即自动获得这些能力。
 */
public class BaseActivity extends AppCompatActivity implements RefreshBus.Client {

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        // 应用锁启用后防截屏 / 最近任务缩略图泄露（钱包、密钥、聊天均受益）
        try { if (com.yuegchat.app.utils.AppLock.secureFlag(this))
                getWindow().setFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE,
                        android.view.WindowManager.LayoutParams.FLAG_SECURE); } catch (Throwable ignored) {}
        try { UiKit.applyImmersive(this); } catch (Throwable t) { AppLog.e("BaseActivity.immersive", t); }
        try { UiKit.applyTheme(this); } catch (Throwable t) { AppLog.e("BaseActivity.theme", t); }
        RefreshBus.register(this);
    }

    @Override protected void onResume() {
        super.onResume();
        // 1.0.30：色板是全局静态的，主题切换由设置页显式 applyTheme + UiEngine.repaint 完成。
        // 这里再调一次会重置图标缓存并触发全树重扫，返回页面时肉眼可见「闪一下」。
        try { UiKit.applyThemeIfNeeded(this); } catch (Throwable t) { AppLog.e("BaseActivity.resumeTheme", t); }
    }

    @Override protected void onDestroy() {
        RefreshBus.unregister(this);
        // 1.0.25：下拉菜单是 PopupWindow，页面销毁时必须主动收掉，避免窗口泄漏
        try { com.yuegchat.app.ui.QuickMenuDialog.dismiss(this); } catch (Throwable ignored) {}
        // 1.0.27：由全局外观引擎统一收尾（animator / 监听 / 菜单）
        try { com.yuegchat.app.core.UiEngine.detach(this); } catch (Throwable ignored) {}
        super.onDestroy();
    }

    /** 统一系统返回：二级页回主页而不是退桌面。子类有特殊逻辑可覆盖 */
    @Override public void onBackPressed() { UiKit.back(this); }

    /** 数据层变更后由 RefreshBus 回调，子类覆写做局部刷新（不再整页重建） */
    @Override public void onRefresh(int type) {}

    /** 生命周期守卫：页面已结束/销毁时不再做 UI 操作 */
    protected boolean alive() {
        if (isFinishing()) return false;
        return !(android.os.Build.VERSION.SDK_INT >= 17 && isDestroyed());
    }

    /** 统一异常兜底：单个刷新/加载失败不影响整页 */
    protected void safe(String tag, Runnable r) {
        try { if (r != null) r.run(); }
        catch (Throwable t) {
            AppLog.e("BaseActivity." + tag, t);
            try { UiKit.toast(this, tag + " 加载异常，已跳过"); } catch (Throwable ignored) {}
        }
    }

    protected void navigate(Class<?> cls) { Router.go(this, cls); }

    protected void navigate(String route) { Router.go(this, route); }

    protected void toast(String s) { UiKit.toast(this, s); }
}
