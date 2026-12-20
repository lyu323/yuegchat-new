package com.yuegchat.app.core;

import android.app.Activity;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.EditText;
import android.widget.TextView;

import com.yuegchat.app.R;
import com.yuegchat.app.ui.GlassClock;
import com.yuegchat.app.ui.GlassKit;
import com.yuegchat.app.ui.UiKit;

import java.util.WeakHashMap;

/**
 * 全局外观引擎（1.0.32 去闪重写）：
 * 旧版 OnGlobalLayout 每 220ms 就对整棵视图树做三趟全量遍历（字号、图标、玻璃），
 * 且对每片已叠层玻璃无条件 configure() + invalidateSelf()。
 * 于是「所有玻璃同时重绘 → 一次全屏闪」会周期性发生；叠加 draw() 每帧
 * 新建十余个 Shader，掉帧与 GC 抖动让闪感更明显；任意页面 pause 还会把
 * 全部页面的 animator 一起停掉 —— 这就是用户反复反馈的「全局一闪一闪」。
 *
 * 现在：
 *   · 布局回调先算轻量配置/结构指纹，指纹未变直接 return（连遍历都不做）
 *   · 只有指纹变化或显式 repaint 才做一次全树重活
 *   · 字号只在档位变化时应用；玻璃叠层只在配置签名变化时重新着色
 *   · attach 注册的监听在 detach 时移除，后台页不再持续扫描
 *   · pause/resume 按 Activity 归属，不影响其它页面
 */
public final class UiEngine {

    private static final int MAX_NODES = com.yuegchat.app.yec.YecConstants.MAX_NODES;
    private static final WeakHashMap<Activity, Long> LAST_SCAN = new WeakHashMap<Activity, Long>();
    private static final WeakHashMap<Activity, Boolean> ATTACHED = new WeakHashMap<Activity, Boolean>();
    private static final WeakHashMap<Activity, ViewTreeObserver.OnGlobalLayoutListener> LISTENERS =
            new WeakHashMap<Activity, ViewTreeObserver.OnGlobalLayoutListener>();
    private static final WeakHashMap<Activity, Integer> SIGNATURES = new WeakHashMap<Activity, Integer>();

    private UiEngine() {}

    public static void attach(final Activity a) {
        if (a == null || a.getWindow() == null) return;
        synchronized (ATTACHED) {
            if (ATTACHED.containsKey(a)) return;
            ATTACHED.put(a, Boolean.TRUE);
        }
        final View root = a.getWindow().getDecorView();
        try {
            ViewTreeObserver obs = root.getViewTreeObserver();
            if (obs != null && obs.isAlive()) {
                ViewTreeObserver.OnGlobalLayoutListener l = new ViewTreeObserver.OnGlobalLayoutListener() {
                    @Override public void onGlobalLayout() {
                        try { scan(a, root, false); } catch (Throwable t) { AppLog.e("UiEngine.layout", t); }
                    }
                };
                obs.addOnGlobalLayoutListener(l);
                synchronized (LISTENERS) { LISTENERS.put(a, l); }
            }
        } catch (Throwable t) { AppLog.e("UiEngine.observe", t); }
        root.post(new Runnable() { @Override public void run() {
            try { scan(a, root, true); } catch (Throwable t) { AppLog.e("UiEngine.first", t); }
        }});
    }

    /**
     * 主题/字号/圆角切换后重扫一次（1.0.33 差异合批）。
     * 旧版点任意设置行都无条件 reconfigureAll（N 片玻璃 configure+invalidateSelf）
     * + IconStamp.reset（全树重新 stamp，setText 又触发 layout）+ 强制 scan +
     * decorView.invalidate —— 一次点击就是满屏重绘两三遍，正是「点按钮就闪一下」。
     * 现在：只在偏好指纹真的变化时做对应动作，且合批到下一帧执行一次。
     */
    private static final WeakHashMap<Activity, Integer> REPAINT_SIG = new WeakHashMap<Activity, Integer>();
    private static final WeakHashMap<Activity, Boolean> PENDING = new WeakHashMap<Activity, Boolean>();

    public static void repaint(Activity a) {
        if (a == null || a.getWindow() == null) return;
        int sig = prefSig(a);
        synchronized (REPAINT_SIG) {
            Integer prev = REPAINT_SIG.get(a);
            if (prev != null && prev.intValue() == sig) return;   // 偏好没变：什么都不做
            REPAINT_SIG.put(a, sig);
        }
        synchronized (PENDING) {
            if (PENDING.containsKey(a)) return;                   // 同一帧内多次点击只跑一次
            PENDING.put(a, Boolean.TRUE);
        }
        a.getWindow().getDecorView().post(new Runnable() {
            @Override public void run() {
                try {
                    synchronized (PENDING) { PENDING.remove(a); }
                    if (a.isFinishing() || a.isDestroyed()) return;
                    GlassKit.reconfigureAll(a);      // 内部已按 themeSig 跳过无变化的叠层
                    synchronized (SIGNATURES) { SIGNATURES.remove(a); }
                    scan(a, a.getWindow().getDecorView(), true);
                } catch (Throwable ignored) {}
            }
        });
    }

    /** 1.0.40：当前是否有输入框持有焦点（软键盘正在输入） */
    private static boolean inputActive(View root) {
        try {
            return root.findFocus() instanceof EditText;
        } catch (Throwable ignored) { return false; }
    }

    private static int prefSig(Activity a) {
        int h = GlassKit.mode(a);
        h = h * 31 + UiKit.accent(a);
        h = h * 31 + UiKit.prefs(a).getInt("radius", 1);
        h = h * 31 + UiKit.prefs(a).getInt("text_scale", 1);
        return h;
    }

    public static void resume(Activity a) {
        try { GlassKit.resumeFor(a, a); } catch (Throwable ignored) {}
        if (a != null && a.getWindow() != null) {
            try { scan(a, a.getWindow().getDecorView(), false); } catch (Throwable ignored) {}
        }
    }

    public static void pause(Activity a) {
        try { GlassKit.pauseFor(a); } catch (Throwable ignored) {}
    }

    public static void detach(Activity a) {
        if (a == null) return;
        synchronized (ATTACHED) { ATTACHED.remove(a); }
        synchronized (LAST_SCAN) { LAST_SCAN.remove(a); }
        synchronized (SIGNATURES) { SIGNATURES.remove(a); }
        // 1.0.32：旧版监听器从不移除 → 后台页仍在跑全树扫描，是持续重绘/耗电的隐藏源
        try {
            ViewTreeObserver.OnGlobalLayoutListener l;
            synchronized (LISTENERS) { l = LISTENERS.remove(a); }
            if (l != null && a.getWindow() != null) {
                ViewTreeObserver obs = a.getWindow().getDecorView().getViewTreeObserver();
                if (obs != null && obs.isAlive()) obs.removeOnGlobalLayoutListener(l);
            }
        } catch (Throwable ignored) {}
        try { GlassKit.detach(a); } catch (Throwable ignored) {}
        try { com.yuegchat.app.ui.QuickMenuDialog.dismiss(a); } catch (Throwable ignored) {}
    }

    /** 配置/结构指纹：外观偏好 + 视图树规模，O(1) 偏好读取 + 一次轻量节点计数 */
    private static int signature(Activity a, View root) {
        int h = GlassKit.mode(a);
        h = h * 31 + UiKit.accent(a);
        h = h * 31 + UiKit.prefs(a).getInt("radius", 1);
        h = h * 31 + UiKit.prefs(a).getInt("text_scale", 1);
        h = h * 31 + (UiKit.animation(a) ? 1 : 0);
        h = h * 31 + (GlassKit.animated(a) ? 1 : 0);
        h = h * 31 + nodeCount(root, new int[]{0});
        return h;
    }

    private static int nodeCount(View v, int[] budget) {
        if (v == null || budget[0]++ > MAX_NODES) return 0;
        int n = 1;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) n += nodeCount(g.getChildAt(i), budget);
        }
        return n;
    }

    private static void scan(Activity a, View root, boolean force) {
        // 1.0.40 打字修复：输入框持有焦点（IME 打开）时，软键盘弹起/收起、
        // 候选栏变化会持续触发 OnGlobalLayout；此时一律不做全树重活，
        // 否则 applyTextScale / IconStamp / 玻璃叠层会反复重建输入法连接、
        // 改写合成文本，表现为「打字输入不了、输入丢字、卡顿」。
        // 输入结束后下一次布局回调再做一次补齐（指纹仍在，不会漏外观）。
        if (!force && inputActive(root)) return;
        // 1.0.34：先做时间节流再算指纹。旧版每次布局回调都先全树 nodeCount（O(N)），
        // 节流检查却在指纹之后，滑动引起的布局风暴仍会持续消耗主线程。
        if (!force) {
            long now = android.os.SystemClock.elapsedRealtime();
            synchronized (LAST_SCAN) {
                Long last = LAST_SCAN.get(a);
                if (last != null && now - last < com.yuegchat.app.yec.YecConstants.SCAN_THROTTLE_MS) return;
                LAST_SCAN.put(a, now);
            }
        }
        int sig = signature(a, root);
        synchronized (SIGNATURES) {
            Integer prev = SIGNATURES.get(a);
            if (!force && prev != null && prev.intValue() == sig) return;   // 指纹未变：零遍历
            SIGNATURES.put(a, sig);
        }
        // 字号档位变化时由 repaint/指纹变化触发一次，不再每 220ms 全树 setTextSize 检查
        // force（切主题）时若正在输入，跳过文本类重活，保留玻璃外观更新
        boolean typing = inputActive(root);
        if (!typing) {
            UiKit.applyTextScale(a, root);
            IconStamp.apply(a);   // 仅在指纹变化时执行，且不触发自己的布局监听
        }
        if (!GlassKit.enabled(a)) return;
        glassWalk(root, a, new int[]{0});
    }

    /** 只挑「卡片型」View 叠玻璃，避免给每个 TextView / 分割线都套一层造成过度绘制 */
    private static void glassWalk(View v, Activity a, int[] budget) {
        if (v == null || budget[0]++ > MAX_NODES) return;
        if (isCard(v)) {
            try { GlassKit.overlay(v, a); } catch (Throwable ignored) {}
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) glassWalk(g.getChildAt(i), a, budget);
        }
    }

    private static boolean isCard(View v) {
        if (v instanceof TextView) return false;
        if (v.getTag(R.id.glass_tag) != null) return false;   // 页面显式跳过（如二维码白卡）
        Drawable d = v.getBackground();
        if (d == null) return false;
        if (d instanceof GlassKit.FrostDrawable) return false;
        if (d instanceof android.graphics.drawable.LayerDrawable) return false;
        boolean shaped = d instanceof GradientDrawable
                || d instanceof android.graphics.drawable.ColorDrawable
                || d instanceof android.graphics.drawable.ShapeDrawable;
        if (!shaped) return false;
        int w = v.getWidth(), h = v.getHeight();
        if (w < UiKit.dp(v.getContext(), 44) || h < UiKit.dp(v.getContext(), 28)) return false;
        if (h <= UiKit.dp(v.getContext(), 3) || w <= UiKit.dp(v.getContext(), 3)) return false;
        return true;
    }

    public static String status(Activity a) {
        return GlassKit.summary(a) + " · 视图树监听 " + attachedCount() + " 页\n"
                + GlassClock.get().status();
    }

    private static int attachedCount() {
        synchronized (ATTACHED) { return ATTACHED.size(); }
    }
}
