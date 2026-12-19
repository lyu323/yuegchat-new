//! YUegChat Rust 核心层
//!
//! 架构分层：
//!   Java UI / 传输层  ──JNI──▶  yuegchat-core (cdylib, Rust)
//!
//! 纯 Rust 模块不依赖 Android 运行时，可在宿主机 `cargo test` 直接验证：
//!   · qr       二维码内容解析与可读码生成（与 QRIntent 同一口径）
//!   · identity msgId 生成
//!   · dedupe   多通道消息去重
//!   · palette  霓虹 UI 色板（弹窗 / 抽屉 / 按钮统一取值）
//! JNI 导出见 jni_bridge.rs，Java 侧统一入口为 core/RustCore.java。

pub mod dedupe;
pub mod identity;
pub mod jni_bridge;
pub mod palette;
pub mod qr;

pub const CORE_VERSION: &str = "yuegchat-core/1.0.0-rust";

/// 核心层自检：返回通过项数（Java 自检页直接展示）
pub fn self_check() -> i32 {
    let mut n = 0;
    let add = qr::readable_add("ygFA10ECCF241A", "林囚宇");
    if qr::parse(&add).kind == qr::ADD_FRIEND { n += 1; }
    if qr::parse(&add).account == "ygFA10ECCF241A" { n += 1; }
    if qr::parse("YUegChat 群邀请\nG48244546").gid == "G48244546" { n += 1; }
    if qr::parse("YUEGCHAT_ADD:ygFA10ECCF241A").kind == qr::ADD_FRIEND { n += 1; }
    if qr::parse("yuegchat://group?gid=G48244546").kind == qr::JOIN_GROUP { n += 1; }
    if qr::parse("随便一段文字").kind == qr::TEXT { n += 1; }
    let id = identity::new_msg_id();
    if dedupe::first_seen(&id) && !dedupe::first_seen(&id) { n += 1; }
    if palette::neon_pair().0 == palette::ACCENT { n += 1; }
    if qr::is_account("ygFA10ECCF241A") && !qr::is_account("ygZZ") { n += 1; }
    if qr::is_gid("G48244546") && !qr::is_gid("G12") { n += 1; }
    n
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn readable_codes_roundtrip() {
        let add = qr::readable_add("ygFA10ECCF241A", "林囚宇");
        let p = qr::parse(&add);
        assert_eq!(p.kind, qr::ADD_FRIEND);
        assert_eq!(p.account, "ygFA10ECCF241A");
        assert!(add.contains("YUegChat"));
        let g = qr::readable_group("G48244546");
        assert_eq!(qr::parse(&g).gid, "G48244546");
    }

    #[test]
    fn protocol_variants() {
        let cases = [
            ("YUEGCHAT_ADD:ygFA10ECCF241A", qr::ADD_FRIEND),
            ("yuegchat://add?account=ygFA10ECCF241A", qr::ADD_FRIEND),
            ("YUEGCHAT:ygFA10ECCF241A:1766123456789", qr::LOGIN),
            ("yuegchat://group?gid=G48244546", qr::JOIN_GROUP),
            ("YUEGPAY:ygFA10ECCF241A:50:收款", qr::PAY),
            ("YGE1:abc", qr::HANDSHAKE),
            ("hello", qr::TEXT),
        ];
        for (raw, k) in cases { assert_eq!(qr::parse(raw).kind, k, "{}", raw); }
    }

    #[test]
    fn dedupe_is_sticky() {
        let a = identity::new_msg_id();
        let b = identity::new_msg_id();
        assert_ne!(a, b);
        assert!(dedupe::first_seen(&a));
        assert!(!dedupe::first_seen(&a));
    }

    #[test]
    fn core_self_check_all_pass() { assert_eq!(self_check(), 10); }
}
