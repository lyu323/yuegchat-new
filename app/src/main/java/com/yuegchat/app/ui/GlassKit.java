package com.yuegchat.app.ui;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.animation.LinearInterpolator;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

/**
 * 毛玻璃 / 液态动态玻璃 / 动态特效主题引擎（1.0.26）。
 *
 * 纯 Canvas 自绘，不依赖系统 blur（RenderEffect 仅 API 31+ 且对本 View 生效，
 * BlurMaskFilter 在硬件加速下不可用），因此全版本一致、零第三方库：
 *   · 半透明叠层 + 顶部高光 + 细描边 → 毛玻璃质感
 *   · 多枚光斑随相位流动、圆角呼吸 → 液态动态玻璃
 *   · 追加流动光带与扫描线 → 动态特效主题
 *
 * 约束（吸取前面「卡一下退桌面」的教训）：
 *   · 30fps 节流，不在每帧 invalidate 整屏；
 *   · 遵守「界面动效」开关与启动降级/安全模式，降级时只画静态玻璃；
 *   · 所有 animator 登记在弱引用表，页面暂停/销毁时统一 pause / release，不留后台线程。
 */
public final class GlassKit {

    public static final int CLASSIC = 0, FROST = 1, LIQUID = 2, DYNAMIC = 3, AURORA = 4;
    public static final int MODE_COUNT = 5;

    private static final String KEY = "glass_mode";
    private static final List<WeakReference<FrostDrawable>> LIVE =
            new ArrayList<WeakReference<FrostDrawable>>();
    // 1.0.29：24fps，降低光带/光斑的闪烁感（用户反馈「过于晃眼」）
    private static final long FRAME_MS = 42L;

    private GlassKit() {}

    public static int mode(Context c) {
        try { return UiKit.prefs(c).getInt(KEY, CLASSIC) % MODE_COUNT; }
        catch (Throwable t) { return CLASSIC; }
    }

    public static void cycle(Context c) {
        try { UiKit.prefs(c).edit().putInt(KEY, (mode(c) + 1) % MODE_COUNT).apply(); }
        catch (Throwable ignored) {}
        onThemeChanged(c);
    }

    public static String modeName(Context c) {
        switch (mode(c)) {
            case FROST: return "毛玻璃";
            case LIQUID: return "液态动态玻璃";
            case DYNAMIC: return "动态特效";
            case AURORA: return "极光流光";
            default: return "经典霓虹";
        }
    }

    /** 是否启用玻璃叠层（动效关闭 / 启动降级时仍可显示静态玻璃，但不启动 animator） */
    public static boolean enabled(Context c) { return mode(c) != CLASSIC; }

    public static boolean animated(Context c) {
        if (!enabled(c) || !UiKit.animation(c)) return false;
        try { return !com.yuegchat.app.core.StartupGuard.degraded(); }
        catch (Throwable t) { return false; }
    }

    /** 给任意 View 套上玻璃背景，返回 drawable 便于释放；经典模式返回 null */
    public static FrostDrawable decorate(View v, Context c) {
        return decorate(v, c, 18);
    }

    public static FrostDrawable decorate(View v, Context c, int radiusDp) {
        if (v == null || c == null || !enabled(c)) return null;
        try {
            FrostDrawable d = new FrostDrawable(c, mode(c), radiusDp, animated(c));
            v.setBackground(d);
            register(d);
            return d;
        } catch (Throwable t) { return null; }
    }

    public static void onThemeChanged(Context c) {
        synchronized (LIVE) {
            for (WeakReference<FrostDrawable> w : LIVE) {
                FrostDrawable d = w.get();
                if (d != null) { try { d.configure(c, mode(c), animated(c)); } catch (Throwable ignored) {} }
            }
        }
    }

    public static void pauseAll() {
        synchronized (LIVE) {
            for (WeakReference<FrostDrawable> w : LIVE) {
                FrostDrawable d = w.get();
                if (d != null) { try { d.pause(); } catch (Throwable ignored) {} }
            }
        }
    }

    public static void resumeAll(Context c) {
        if (!animated(c)) return;
        synchronized (LIVE) {
            for (WeakReference<FrostDrawable> w : LIVE) {
                FrostDrawable d = w.get();
                if (d != null) { try { d.resume(); } catch (Throwable ignored) {} }
            }
        }
    }

    public static void detach(Activity a) {
        // 页面销毁时清掉已失效的弱引用，避免表无限增长；animator 由 onDetachedFromWindow 兜底
        synchronized (LIVE) {
            java.util.Iterator<WeakReference<FrostDrawable>> it = LIVE.iterator();
            while (it.hasNext()) {
                FrostDrawable d = it.next().get();
                if (d == null) { it.remove(); continue; }
                if (d.owner != null && d.owner.get() == a) { d.release(); it.remove(); }
            }
            if (LIVE.size() > 96) {
                List<WeakReference<FrostDrawable>> keep = new ArrayList<WeakReference<FrostDrawable>>();
                for (int i = Math.max(0, LIVE.size() - 48); i < LIVE.size(); i++) keep.add(LIVE.get(i));
                LIVE.clear(); LIVE.addAll(keep);
            }
        }
    }

    private static void register(FrostDrawable d) { synchronized (LIVE) { LIVE.add(new WeakReference<FrostDrawable>(d)); } }

    public static String summary(Context c) {
        int n = 0;
        synchronized (LIVE) {
            for (WeakReference<FrostDrawable> w : LIVE) if (w.get() != null) n++;
        }
        return modeName(c) + " · 全局叠层 " + n + " 处 · 动效 " + (animated(c) ? "30fps" : "静态/关闭");
    }

    /** 已实际叠层的 View 数（自检页/设置页展示，用来证明「全局生效」而非只改了几个容器） */
    public static int overlayCount() {
        int n = 0;
        synchronized (LIVE) {
            for (WeakReference<FrostDrawable> w : LIVE) if (w.get() != null) n++;
        }
        return n;
    }

    /**
     * 全局叠加核心：保留 View 原有背景作为底层，把玻璃层作为 LayerDrawable 上层叠上去。
     * 这样 44 个页面里直接 setBackgroundColor / GradientDrawable 画的卡片也全部吃到主题，
     * 且不会破坏原背景色层级、点击事件、按压反馈与 XML 行结构。
     * 已叠加过的 View 只做重新着色，不重复套娃。
     */
    public static boolean overlay(View v, Context c) {
        if (v == null || c == null || !enabled(c)) return false;
        try {
            Object tag = v.getTag(com.yuegchat.app.R.id.glass_tag);
            if (tag instanceof FrostDrawable) {
                ((FrostDrawable) tag).configure(c, mode(c), animated(c));
                // 切主题后底层也同步淡化到位，避免残留上一档的不透明底色
                android.graphics.drawable.Drawable bg = v.getBackground();
                if (bg instanceof android.graphics.drawable.LayerDrawable) {
                    try { ((android.graphics.drawable.LayerDrawable) bg).getDrawable(0)
                            .setAlpha(fadeAlpha(mode(c))); } catch (Throwable ignored) {}
                }
                return false;
            }
            android.graphics.drawable.Drawable oldBg = v.getBackground();
            // 关键修复：旧版把「不透明原背景」原样放进 LayerDrawable 第一层再叠玻璃，
            // 下层内容被实色挡死 → 资料页/抽屉看起来和图二那种透明玻璃完全不一样。
            // 现在先把原背景淡化成半透明副本，再叠玻璃层，背后内容真正透得出来。
            android.graphics.drawable.Drawable faded = fadeCopy(oldBg, mode(c));
            FrostDrawable glass = new FrostDrawable(c, mode(c), 16, animated(c));
            android.graphics.drawable.LayerDrawable layer = new android.graphics.drawable.LayerDrawable(
                    new android.graphics.drawable.Drawable[]{faded, glass});
            // 不手动 setBounds：View.setBackground 会按自身尺寸 (0,0,w,h) 设置，
            // 传父坐标系的 left/top 会让玻璃层整体偏移，看起来像「没生效」
            v.setBackground(layer);
            v.setTag(com.yuegchat.app.R.id.glass_tag, glass);
            register(glass);
            return true;
        } catch (Throwable t) { return false; }
    }

    /** 原背景淡化强度：模式越「动态」越透，保证下层内容可见 */
    private static int fadeAlpha(int m) {
        if (m == FROST) return 0x72;
        if (m == LIQUID) return 0x5E;
        if (m == DYNAMIC) return 0x54;
        return 0x48;   // 极光流光
    }

    /** 生成半透明副本，不修改页面自己持有的原 drawable（避免污染复用对象） */
    private static android.graphics.drawable.Drawable fadeCopy(
            android.graphics.drawable.Drawable src, int m) {
        if (src == null) return new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT);
        try {
            android.graphics.drawable.Drawable.ConstantState cs = src.getConstantState();
            android.graphics.drawable.Drawable d = cs == null ? src.mutate() : cs.newDrawable();
            d.setAlpha(fadeAlpha(m));
            return d;
        } catch (Throwable t) {
            try { android.graphics.drawable.Drawable d = src.mutate(); d.setAlpha(fadeAlpha(m)); return d; }
            catch (Throwable t2) { return new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT); }
        }
    }

    /** 切主题后让所有现存叠层立即重新着色，无需 recreate 页面 */
    public static void reconfigureAll(Context c) {
        onThemeChanged(c);
    }

    /** 自绘玻璃 Drawable：渐变底 + 高光边 + 流动光斑 + 可选光带 */
    public static final class FrostDrawable extends Drawable {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint blob = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint band = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint scatter = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private final Path clip = new Path();
        private int mode = FROST;
        private int accent = 0xFF00D8C6;
        private float strength = 1f;
        private float radius = 24f, phase = 0f;
        private boolean animate = false, released = false;
        private ValueAnimator animator;
        private long lastFrame = 0L;
        WeakReference<Context> owner;

        FrostDrawable(Context c, int mode, int radiusDp, boolean animate) {
            owner = new WeakReference<Context>(c);
            this.radius = UiKit.dp(c, radiusDp);
            fill.setStyle(Paint.Style.FILL);
            edge.setStyle(Paint.Style.STROKE);
            blob.setStyle(Paint.Style.FILL);
            band.setStyle(Paint.Style.FILL);
            scatter.setStyle(Paint.Style.FILL);
            configure(c, mode, animate);
        }

        void configure(Context c, int m, boolean anim) {
            this.mode = m;
            this.accent = UiKit.accent(c);
            // 1.0.30：圆角档位切换后现存叠层同步更新，不必 recreate 页面（避免整页黑闪）
            this.radius = UiKit.dp(c, (int) (16 * UiKit.radiusScale(c)));
            this.strength = (m == FROST ? 0.75f : m == LIQUID ? 1.15f : m == DYNAMIC ? 1.45f : 1.75f);
            if (anim && !released) start(); else stop();
            invalidateSelf();
        }

        private void start() {
            if (animator != null) return;
            animate = true;
            animator = ValueAnimator.ofFloat(0f, 1f);
            animator.setDuration(mode == DYNAMIC ? 9000L : mode == AURORA ? 11000L : 9000L);
            animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setInterpolator(new LinearInterpolator());
            animator.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() {
                @Override public void onAnimationUpdate(ValueAnimator a) {
                    if (released) return;
                    phase = (Float) a.getAnimatedValue();
                    long now = android.os.SystemClock.elapsedRealtime();
                    if (now - lastFrame >= FRAME_MS) { lastFrame = now; invalidateSelf(); }
                }
            });
            try { animator.start(); } catch (Throwable t) { stop(); }
        }

        private void stop() {
            animate = false;
            if (animator != null) { try { animator.cancel(); } catch (Throwable ignored) {} animator = null; }
        }

        void pause() { if (animator != null) { try { animator.pause(); } catch (Throwable ignored) {} } }

        void resume() { if (animator != null) { try { animator.resume(); } catch (Throwable ignored) {} } }

        void release() { released = true; stop(); }

        @Override protected void onBoundsChange(android.graphics.Rect bounds) { super.onBoundsChange(bounds); }

        @Override public void draw(Canvas canvas) {
            android.graphics.Rect b = getBounds();
            float w = b.width(), h = b.height();
            if (w <= 0 || h <= 0) return;
            rect.set(0, 0, w, h);
            float r = Math.min(radius, Math.min(w, h) / 2f);
            canvas.save();
            clip.reset();
            clip.addRoundRect(rect, r, r, Path.Direction.CW);
            // 部分 ROM 硬件加速下 clipPath 可能不支持：降级为矩形裁剪，绝不因渲染异常拖垮页面
            try { canvas.clipPath(clip); } catch (Throwable ignored) { canvas.clipRect(rect); }

            // 底层：半透明暗色渐变（毛玻璃"雾化"感）
            int ar = Color.red(accent), ag = Color.green(accent), ab = Color.blue(accent);
            // 1.0.28：底色改半透明（旧版 0xE2/0xD6 几乎实色，挡死下层 → 没有玻璃感）
            int base = mode == FROST ? 0x8A1B2231 : 0x7E18202E;
            int mist = (int) (0x16 + 0x18 * strength);
            fill.setShader(new LinearGradient(0, 0, w, h,
                    Color.argb(Math.min(0x88, mist + 0x24), 0x1B, 0x22, 0x31),
                    base, Shader.TileMode.CLAMP));
            canvas.drawRect(rect, fill);
            fill.setShader(null);

            // 1.0.29 散射模糊层：纯 Canvas 拿不到下层像素做真高斯模糊，
            // 用「多层大半径、低对比的冷灰白径向渐变」把背景色块均匀化、边界柔化，
            // 视觉上接近图三系统毛玻璃那种「背景被虚化 + 一层灰白雾」的观感。
            // 层数固定 3，不随动画帧变化，24fps 下开销可控。
            int scatAlpha = mode == FROST ? 0x22 : 0x18;
            for (int i = 0; i < 3; i++) {
                float px = w * (0.2f + 0.3f * i), py = h * (0.25f + 0.25f * (i % 2));
                float rad = Math.max(w, h) * (0.72f + 0.12f * i);
                scatter.setShader(new RadialGradient(px, py, rad,
                        Color.argb(scatAlpha, 0xE6, 0xEE, 0xF6),
                        Color.TRANSPARENT, Shader.TileMode.CLAMP));
                canvas.drawRect(rect, scatter);
            }
            scatter.setShader(null);
            // 磨砂颗粒：极淡的横向细线，模拟散射质感，不用随机噪声避免每帧抖动
            scatter.setColor(Color.argb(0x0A, 0xFF, 0xFF, 0xFF));
            for (float y = 0; y < h; y += 6f) canvas.drawRect(0, y, w, y + 0.6f, scatter);

            float t = phase * (float) (Math.PI * 2);
            if (mode == LIQUID || mode == DYNAMIC || mode == AURORA) {
                // 液态光斑：沿不同相位漂移；极光档用多色相循环，观感更丰富但不脏
                int count = mode == AURORA ? 4 : 3;
                for (int i = 0; i < count; i++) {
                    // 1.0.29：漂移幅度与速度都收一半，避免大面积亮块来回扫造成晃眼
                    float tt = t * 0.5f;
                    float px = w * (0.5f + 0.22f * (float) Math.cos(tt + i * 2.1f));
                    float py = h * (0.5f + 0.24f * (float) Math.sin(tt * (i == 1 ? 1.3f : 0.8f) + i));
                    float rad = Math.max(w, h) * (0.40f + 0.03f * (float) Math.sin(tt + i));
                    int cr, cg, cb;
                    if (mode == AURORA) {
                        float hue = (phase * 360f + i * 85f) % 360f;
                        int hsv = Color.HSVToColor(0xFF, new float[]{hue, 0.42f, 1f});
                        cr = Color.red(hsv); cg = Color.green(hsv); cb = Color.blue(hsv);
                    } else {
                        // 混入冷白减少暖色主题下的棕黄浑浊块，观感更接近图二的清透玻璃
                        cr = (ar + 0xE8) / 2; cg = (ag + 0xF4) / 2; cb = (ab + 0xFF) / 2;
                    }
                    blob.setShader(new RadialGradient(px, py, rad,
                            Color.argb((int) ((i == 0 ? 22 : 12) * strength), cr, cg, cb),
                            Color.TRANSPARENT, Shader.TileMode.CLAMP));
                    canvas.drawRect(rect, blob);
                }
                blob.setShader(null);
            }
            if (mode == AURORA) {
                // 极光流光：三条斜向渐变光带缓慢横移
                for (int i = 0; i < 3; i++) {
                    float off = w * ((phase + i * 0.33f) % 1f) - w * 0.25f;
                    band.setShader(new LinearGradient(off - w * 0.22f, 0, off + w * 0.22f, h,
                            Color.TRANSPARENT, Color.argb(7, ar, ag, ab), Shader.TileMode.CLAMP));
                    canvas.drawRect(rect, band);
                }
                band.setShader(null);
            }
            if (mode == DYNAMIC) {
                // 流动光带 + 扫描线（叠加而非重绘整屏）
                float y = h * (0.15f + 0.7f * (0.5f + 0.5f * (float) Math.sin(t * 0.5f)));
                band.setShader(new LinearGradient(0, y - h * 0.12f, 0, y + h * 0.12f,
                        Color.TRANSPARENT, Color.argb((int) (6 * strength), ar, ag, ab),
                        Shader.TileMode.CLAMP));
                canvas.drawRect(rect, band);
                band.setShader(null);
                band.setColor(Color.argb(5, 0xFF, 0xFF, 0xFF));
                canvas.drawRect(0, y, w, y + 1.2f, band);
            }

            // 顶部高光 + 细描边（玻璃边缘）
            edge.setShader(new LinearGradient(0, 0, w, 0,
                    Color.argb(0, 0xFF, 0xFF, 0xFF), Color.argb(22, ar, ag, ab),
                    Shader.TileMode.CLAMP));
            edge.setStrokeWidth(2.2f);
            canvas.drawLine(r, 1.2f, w - r, 1.2f, edge);
            edge.setShader(null);
            edge.setColor(Color.argb(20, ar, ag, ab));
            edge.setStrokeWidth(1.4f);
            canvas.drawRoundRect(rect, r, r, edge);
            canvas.restore();
        }

        @Override public void setAlpha(int a) { fill.setAlpha(a); }
        @Override public void setColorFilter(ColorFilter cf) { fill.setColorFilter(cf); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
