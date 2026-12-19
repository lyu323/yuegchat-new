//! JNI 桥：Java 侧 com.yuegchat.app.core.RustCore 的 native 实现
//! 只做字符串/标量转换，业务逻辑全部落在 lib.rs 的纯 Rust 模块里。

use jni_sys::{jboolean, jclass, jint, jstring, JNIEnv, JNINativeInterface_};
use std::ffi::{CStr, CString};

use crate::{dedupe, identity, palette, qr, self_check, CORE_VERSION};

type Env = *mut JNIEnv;

unsafe fn fns<'a>(env: Env) -> &'a JNINativeInterface_ { &**env }

unsafe fn to_jstring(env: Env, s: &str) -> jstring {
    let c = CString::new(s).unwrap_or_else(|_| CString::new("").unwrap());
    match fns(env).NewStringUTF {
        Some(f) => f(env, c.as_ptr()),
        None => std::ptr::null_mut(),
    }
}

unsafe fn from_jstring(env: Env, s: jstring) -> String {
    if s.is_null() { return String::new(); }
    let t = fns(env);
    let p = match t.GetStringUTFChars { Some(f) => f(env, s, std::ptr::null_mut()), None => return String::new() };
    if p.is_null() { return String::new(); }
    let out = CStr::from_ptr(p).to_string_lossy().into_owned();
    if let Some(f) = t.ReleaseStringUTFChars { f(env, s, p); }
    out
}

#[no_mangle]
pub extern "C" fn Java_com_yuegchat_app_core_RustCore_versionNative(env: Env, _c: jclass) -> jstring {
    unsafe { to_jstring(env, CORE_VERSION) }
}

#[no_mangle]
pub extern "C" fn Java_com_yuegchat_app_core_RustCore_coreCheckNative(_env: Env, _c: jclass) -> jint {
    self_check()
}

#[no_mangle]
pub extern "C" fn Java_com_yuegchat_app_core_RustCore_accentNative(_env: Env, _c: jclass) -> jint {
    palette::ACCENT
}

#[no_mangle]
pub extern "C" fn Java_com_yuegchat_app_core_RustCore_paletteNative(env: Env, _c: jclass) -> jstring {
    let s = format!("{}{}{}{}{}{}{}", palette::ACCENT as u32, qr::SEP,
        palette::ACCENT_PURPLE as u32, qr::SEP, palette::BG_CARD as u32, qr::SEP,
        palette::DANGER as u32);
    unsafe { to_jstring(env, &s) }
}

#[no_mangle]
pub extern "C" fn Java_com_yuegchat_app_core_RustCore_newMsgIdNative(env: Env, _c: jclass) -> jstring {
    unsafe { to_jstring(env, &identity::new_msg_id()) }
}

#[no_mangle]
pub extern "C" fn Java_com_yuegchat_app_core_RustCore_dedupeNative(env: Env, _c: jclass, id: jstring) -> jboolean {
    let s = unsafe { from_jstring(env, id) };
    if dedupe::first_seen(&s) { 1 } else { 0 }
}

#[no_mangle]
pub extern "C" fn Java_com_yuegchat_app_core_RustCore_seenCountNative(_env: Env, _c: jclass) -> jint {
    dedupe::seen_count() as jint
}

#[no_mangle]
pub extern "C" fn Java_com_yuegchat_app_core_RustCore_qrParseNative(env: Env, _c: jclass, raw: jstring) -> jstring {
    let s = unsafe { from_jstring(env, raw) };
    let out = qr::parse(&s).serialize();
    unsafe { to_jstring(env, &out) }
}

#[no_mangle]
pub extern "C" fn Java_com_yuegchat_app_core_RustCore_readableAddNative(
    env: Env, _c: jclass, account: jstring, name: jstring) -> jstring {
    let a = unsafe { from_jstring(env, account) };
    let n = unsafe { from_jstring(env, name) };
    unsafe { to_jstring(env, &qr::readable_add(&a, &n)) }
}

#[no_mangle]
pub extern "C" fn Java_com_yuegchat_app_core_RustCore_readableGroupNative(
    env: Env, _c: jclass, gid: jstring) -> jstring {
    let g = unsafe { from_jstring(env, gid) };
    unsafe { to_jstring(env, &qr::readable_group(&g)) }
}
