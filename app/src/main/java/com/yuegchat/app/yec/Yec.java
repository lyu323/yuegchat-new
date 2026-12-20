package com.yuegchat.app.yec;

/**
 * ============================================================================
 * YEC —— YUegChat Encrypted Core / 高精密流畅架构（自研，1.0.34 引入）
 * ============================================================================
 *
 * 一个门面同时承载两套自研体系：
 *
 * 【YEC 加密系统】YecCipher
 *   统一信封 YEC1（MAGIC/VER/ALG/FLAGS/EPOCH/SEQ/TS/SALT/IV/AAD 认证头），
 *   HKDF-SHA256 域分离派生（msg/ratchet/vault/pay/voip/meta），
 *   对称棘轮 epoch 链、四道防重放、指纹/SAS 身份核对、本地保管库。
 *   不再让六套加密口径各自发明格式；任何失败一律拒绝，不降级发明文。
 *
 * 【YEC 架构】YecBus / YecDispatcher / YecStore / YecGuard / YecMetrics
 *   「单一数据源 → 版本号 → 类型化总线 → 帧预算合帧 → 差异更新」五级流水线：
 *     YecStore.commit(topic) 是写操作唯一通知出口（事务内绝不发通知）
 *     YecBus 按 topic 定向派发，粘性版本号让新页面无需全量重刷
 *     YecDispatcher 每帧最多 3 个任务、同 key 合并、触摸冻结
 *     YecGuard 统一不退出契约，收口此前五处互相打架的生命周期判断
 *     YecMetrics 全程可观测
 *   与既有 MVC/MVP/MVVM 三架构并存：三架构管「页面逻辑分层」，YEC 管
 *   「数据/事件/帧/生命周期的全局精密调度」，由 ArchBus 双向桥接。
 *
 * 零第三方依赖：只用 JCA 与既有 Rust 核心原语（sha256Hex/ctEq/sealCheck/canonical/ratchet）。
 */
public final class Yec {

    public static final String VERSION = "YEC/1.0.35";

    private static final Yec I = new Yec();
    public static Yec get() { return I; }

    private Yec() {}

    /** 由 Application 最早安装：全局 YEC 运行态（幂等） */
    public void install(android.content.Context app) {
        try { YecGuard.get(); YecStore.get(); YecBus.get(); YecDispatcher.get(); } catch (Throwable ignored) {}
        try { com.yuegchat.app.core.AppLog.d("YEC " + VERSION + " installed"); } catch (Throwable ignored) {}
    }

    /** 全局覆盖度：版本号路数、订阅数、加密用途域、帧预算状态 */
    public String coverage() {
        return YecStore.get().version("yec.selftest") >= 0
                ? YecBus.get().status() + " · 域 " + "msg/ratchet/vault/pay/voip/meta"
                : "未初始化";
    }

    public YecStore store() { return YecStore.get(); }
    public YecBus bus() { return YecBus.get(); }
    public YecDispatcher dispatcher() { return YecDispatcher.get(); }
    public YecGuard guard() { return YecGuard.get(); }

    public boolean isForegroundHost(android.app.Activity a) { return YecGuard.get().isForegroundHost(a); }

    /** 触摸事件统一入口（由 BaseActivity.dispatchTouchEvent 调用） */
    public void onTouch(android.view.MotionEvent e) {
        try { YecDispatcher.get().onTouch(e); } catch (Throwable ignored) {}
        try { com.yuegchat.app.ui.GlassClock.get().onTouch(e); } catch (Throwable ignored) {}
    }

    public String status() {
        return VERSION + "\n" + YecCipher.metrics() + "\n" + YecBus.get().status() + "\n"
                + YecDispatcher.get().status() + "\n" + YecGuard.get().status();
    }

    // ---------------------------------------------------------------- 运行时自检

    public static final class Report {
        public int pass, fail;
        public final StringBuilder detail = new StringBuilder();
        void ok(String name, boolean cond) {
            if (cond) pass++; else fail++;
            detail.append(cond ? "✔ " : "✘ ").append(name).append('\n');
        }
    }

    /**
     * 13 项密码学自检：不依赖 Rust so 是否加载，降级路径也必须全过。
     * 用独立会话密钥与序号段，避免污染真实会话的序号水位。
     */
    public Report selfTest() {
        Report r = new Report();
        final String secret = "YEC-SELFTEST-SESSION-KEY-2026";
        final String a = "ygSELFTESTA", b = "ygSELFTESTB";
        byte[] salt = new byte[16];
        for (int i = 0; i < 16; i++) salt[i] = (byte) (i * 7 + 1);

        byte[] k1 = YecCipher.derive(secret, salt, "msg", 0, YecCipher.class.getSimpleName());
        byte[] k2 = YecCipher.derive(secret, salt, "msg", 0, YecCipher.class.getSimpleName());
        byte[] k3 = YecCipher.derive(secret, salt, "vault", 0, YecCipher.class.getSimpleName());
        byte[] k4 = YecCipher.derive(secret, salt, "msg", 1, YecCipher.class.getSimpleName());
        r.ok("HKDF 确定性", java.util.Arrays.equals(k1, k2) && k1.length == 32);
        r.ok("用途/epoch 域分离", !java.util.Arrays.equals(k1, k3) && !java.util.Arrays.equals(k1, k4));

        String cipher = "";
        try {
            cipher = YecCipher.seal(secret, a, b, 7, 101, YecCipher.FLAG_GROUP, "YEC 自研加密系统往返测试 ¥1.00");
            YecCipher.Open o = YecCipher.open(cipher, secret, b, a);
            r.ok("YEC1 信封往返 + 头部绑定",
                    "YEC 自研加密系统往返测试 ¥1.00".equals(o.plain)
                    && o.epoch == 7 && o.seq == 101 && o.flags == YecCipher.FLAG_GROUP && o.ts > 0);
        } catch (Throwable t) { r.ok("YEC1 信封往返 + 头部绑定", false); }

        try {
            int cut = cipher.indexOf(':') + 9;
            String bad = cipher.substring(0, cut)
                    + (cipher.charAt(cut) == 'A' ? 'B' : 'A') + cipher.substring(cut + 1);
            YecCipher.open(bad, secret, a, b);
            r.ok("头部篡改拒绝", false);
        } catch (YecCipher.YecException e) { r.ok("头部篡改拒绝", true); }
        catch (Throwable t) { r.ok("头部篡改拒绝", false); }

        try { YecCipher.open(cipher, "WRONG-SESSION-KEY", a, b); r.ok("错误密钥拒绝", false); }
        catch (YecCipher.YecException e) { r.ok("错误密钥拒绝", true); }
        catch (Throwable t) { r.ok("错误密钥拒绝", false); }

        try { YecCipher.open(cipher, secret, a, b); r.ok("重放 / 序号回退拦截", false); }
        catch (YecCipher.YecException e) { r.ok("重放 / 序号回退拦截", true); }
        catch (Throwable t) { r.ok("重放 / 序号回退拦截", false); }

        String ch0 = YecCipher.initialChain(secret, "selftest");
        String ch1 = YecCipher.ratchetStep(ch0), ch2 = YecCipher.ratchetStep(ch1);
        r.ok("棘轮链单向推进", ch0.length() == 64 && ch1.length() == 64
                && !ch0.equals(ch1) && !ch1.equals(ch2)
                && YecCipher.initialChain(secret, "selftest").equals(ch0));

        String fp = YecCipher.fingerprint("0123456789abcdef0123456789abcdef");
        r.ok("身份指纹", fp.length() == 39 && fp.equals(YecCipher.fingerprint("0123456789abcdef0123456789abcdef")));
        String sas = YecCipher.sas("sharedsecret");
        r.ok("SAS 短认证串", sas.length() == 6 && sas.matches("[0-9]{6}"));

        try {
            String v = YecCipher.vaultSeal("DEVICE-MASTER", "钱包快照机密数据");
            r.ok("YEC 保管库往返", "钱包快照机密数据".equals(YecCipher.vaultOpen("DEVICE-MASTER", v)));
            // 离线持久密文不受在线 5 分钟窗口限制：多次读取都必须成功
            r.ok("保管库离线持久读取",
                    "钱包快照机密数据".equals(YecCipher.vaultOpen("DEVICE-MASTER", v))
                    && "钱包快照机密数据".equals(YecCipher.vaultOpen("DEVICE-MASTER", v)));
            r.ok("保管库前缀隔离", v.startsWith(YecCipher.VAULT_PREFIX) && !v.startsWith(YecCipher.PREFIX));
        } catch (Throwable t) { r.ok("YEC 保管库往返", false); r.ok("保管库离线持久读取", false); r.ok("保管库前缀隔离", false); }

        try {
            YecStore.get().commit("yec.selftest");
            r.ok("架构流水线版本号", YecStore.get().version("yec.selftest") > 0);
        } catch (Throwable t) { r.ok("架构流水线版本号", false); }
        return r;
    }
}
