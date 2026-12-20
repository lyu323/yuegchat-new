"""YEC/1 · Python 实现（1.0.38）

协议逻辑 100% 纯 Python 标准库：HKDF-SHA256 域分离、棘轮链、身份指纹/SAS、
YEC1 信封组装与头部认证、64 位滑动窗口防重放。
唯一复用：AES-256-GCM 原语通过 ctypes 调用同仓库 C 核心（yec_gcm_seal/open），
因为 Python 标准库不含 AEAD；信封组装、AAD、KDF 全部独立实现，
与 Java / C / C++ / Node.js 实现字节级互通（见 tests/cross_lang.py）。
"""
import base64
import ctypes
import hashlib
import hmac
import json
import os
import struct
import time

VERSION = "YEC/1.0.38"
PREFIX = "YEC1:"
DOMAIN = "YEC/1|"
HEAD = 51
SALT = 16
IV = 12
TAG = 16
WINDOW_MS = 300000
REPLAY_WIDTH = 64

KAT_DERIVE = "8485085096DCD62BD9CA32A4D402EA62D1CB40505E62FBB0C80EA345B8B9B5CF"
KAT_CHAIN0 = "5E87FB52DBC9EBF9F818FF2AF739534F1EDAF35582090C7EC901F8FDE6F810E5"
KAT_CHAIN1 = "5D83D1F16C4FA5EAAD39E30D9ED4249EAF9CCB897D6311B32C77CD55731BF6E2"

PURPOSES = ("msg", "ratchet", "vault", "pay", "voip", "meta",
            "identity", "near", "im", "arch")

CROSS = {
    "secret": "YEC-CROSS-SECRET", "from": "ygA", "to": "ygB",
    "purpose": "msg", "plain": "YEC 跨语言互通测试", "epoch": 7, "seq": 101,
    "salt": bytes((i * 7 + 1) & 0xFF for i in range(16)),
    "iv": bytes((i * 3 + 5) & 0xFF for i in range(12)),
}


class YecError(Exception):
    """校验失败一律抛异常，绝不降级返回明文"""


def _lib():
    here = os.path.dirname(os.path.abspath(__file__))
    cands = [
        os.path.join(here, "..", "..", "c", "libyec.so"),
        os.path.join(here, "..", "libyec.so"),
        os.environ.get("YEC_LIB", ""),
    ]
    for p in cands:
        if p and os.path.exists(p):
            lib = ctypes.CDLL(os.path.abspath(p))
            lib.yec_gcm_seal.argtypes = [
                ctypes.POINTER(ctypes.c_ubyte), ctypes.POINTER(ctypes.c_ubyte),
                ctypes.POINTER(ctypes.c_ubyte), ctypes.c_size_t,
                ctypes.POINTER(ctypes.c_ubyte), ctypes.c_size_t,
                ctypes.POINTER(ctypes.c_ubyte), ctypes.POINTER(ctypes.c_size_t)]
            lib.yec_gcm_seal.restype = ctypes.c_int
            lib.yec_gcm_open.argtypes = lib.yec_gcm_seal.argtypes
            lib.yec_gcm_open.restype = ctypes.c_int
            return lib
    raise YecError("未找到 libyec.so（先执行 make -C yec/c）")


def _ptr(b):
    return (ctypes.c_ubyte * len(b)).from_buffer_copy(b) if b else None


def _gcm_seal(key, iv, aad, plain):
    lib = _lib()
    out = (ctypes.c_ubyte * (len(plain) + TAG + 16))()
    n = ctypes.c_size_t()
    rc = lib.yec_gcm_seal(_ptr(key), _ptr(iv), _ptr(aad), len(aad),
                          _ptr(plain), len(plain), out, ctypes.byref(n))
    if rc != 0:
        raise YecError("AES-256-GCM 封装失败")
    return bytes(out[:n.value])


def _gcm_open(key, iv, aad, ct):
    lib = _lib()
    out = (ctypes.c_ubyte * (len(ct) + 16))()
    n = ctypes.c_size_t()
    rc = lib.yec_gcm_open(_ptr(key), _ptr(iv), _ptr(aad), len(aad),
                          _ptr(ct), len(ct), out, ctypes.byref(n))
    if rc != 0:
        raise YecError("GCM 认证失败（密钥不一致或信封被篡改）")
    return bytes(out[:n.value])


def canonical(a, b):
    """收发两端一致：字典序较小在前。ASCII 账号与 Java String.compareTo 完全一致"""
    a, b = a or "", b or ""
    x, y = (a, b) if a.encode("utf-8") <= b.encode("utf-8") else (b, a)
    return x + "|" + y


def derive(ikm, salt, purpose="msg", epoch=0, ctx=""):
    """HKDF-SHA256：PRK=HMAC(salt,ikm)，OKM=HMAC(PRK, info||0x01)"""
    prk = hmac.new(salt or b"", ikm.encode("utf-8"), hashlib.sha256).digest()
    info = f"{DOMAIN}{purpose}|{epoch}|{ctx}".encode("utf-8") + b"\x01"
    return hmac.new(prk, info, hashlib.sha256).digest()


def epoch_secret(root, epoch, ctx):
    """与 Java YecCipher.epochSecret 一致：hex 字符串再作为下一层 IKM"""
    return derive(root, (DOMAIN + "epoch").encode(), "ratchet", epoch, ctx).hex()


def initial_chain(secret, ctx):
    return derive(secret, (DOMAIN + "chain0").encode(), "ratchet", 0, ctx).hex()


def ratchet_step(chain_hex):
    return hmac.new(bytes.fromhex(chain_hex), (DOMAIN + "ratchet").encode(),
                    hashlib.sha256).hexdigest()


def fingerprint(pub_hex):
    h = hashlib.sha256(pub_hex.encode("utf-8")).hexdigest()[:32].upper()
    return "-".join(h[i:i + 4] for i in range(0, 32, 4))


def sas(shared):
    d = hashlib.sha256(shared.encode("utf-8")).digest()
    v = int.from_bytes(d[:4], "big")
    return "%06d" % abs(v % 1000000)


def _b64e(raw):
    return base64.urlsafe_b64encode(raw).rstrip(b"=").decode("ascii")


def _b64d(s):
    return base64.urlsafe_b64decode(s + "=" * ((4 - len(s) % 4) % 4))


def seal(secret, frm, to, plain, epoch=0, seq=0, flags=0, purpose="msg",
         ts=None, salt=None, iv=None):
    """组装 YEC1 信封：头部 55B + AES-256-GCM 密文，AAD 绑定完整前 51B 头部"""
    if purpose not in PURPOSES:
        raise YecError("未知用途域：" + purpose)
    ctx = canonical(frm, to)
    ek = epoch_secret(secret, epoch, ctx)
    key = derive(ek, salt, purpose, epoch, ctx)
    ts = int(time.time() * 1000) if ts is None else ts
    salt = salt or os.urandom(SALT)
    iv = iv or os.urandom(IV)
    head = (b"YEC1" + bytes((1, 1, flags & 0xFF))
            + struct.pack(">IIQ", epoch & 0xFFFFFFFF, seq & 0xFFFFFFFF, ts)
            + salt + iv)
    aad = head + (DOMAIN + purpose).encode("utf-8") + ctx.encode("utf-8")
    ct = _gcm_seal(key, iv, aad, plain.encode("utf-8"))
    raw = head + struct.pack(">I", len(ct)) + ct
    return PREFIX + _b64e(raw)


def open_env(raw, secret, frm, to, purpose="msg"):
    """解封：五道校验全过才返回 (明文, epoch, seq, ts)"""
    if not raw.startswith(PREFIX):
        raise YecError("非 YEC1 信封")
    allb = _b64d(raw[len(PREFIX):])
    if len(allb) < HEAD + 4 + TAG:
        raise YecError("信封过短")
    head, ctlen = allb[:HEAD], struct.unpack(">I", allb[HEAD:HEAD + 4])[0]
    if head[:4] != b"YEC1" or head[4] != 1 or head[5] != 1:
        raise YecError("MAGIC/VER/ALG 不符")
    flags = head[6]
    epoch, seq, ts = struct.unpack(">IIQ", head[7:23])
    salt, iv = head[23:39], head[39:51]
    ct = allb[HEAD + 4:]
    if ctlen < TAG or ctlen != len(ct):
        raise YecError("密文长度不符")
    if abs(int(time.time() * 1000) - ts) > WINDOW_MS:
        raise YecError("超出 5 分钟有效窗口")
    ctx = canonical(frm, to)
    ek = epoch_secret(secret, epoch, ctx)
    key = derive(ek, salt, purpose, epoch, ctx)
    aad = head + (DOMAIN + purpose).encode("utf-8") + ctx.encode("utf-8")
    plain = _gcm_open(key, iv, aad, ct)
    return plain.decode("utf-8"), epoch, seq, ts, flags


class ReplayWindow:
    """64 位滑动窗口：窗口内乱序到达可接受，认证通过才 commit"""

    def __init__(self):
        self._s = {}

    def accept(self, key, seq):
        if key not in self._s:
            return True
        high, bits = self._s[key]
        if seq > high:
            return True
        d = high - seq
        if d >= REPLAY_WIDTH:
            return False
        return ((bits >> d) & 1) == 0

    def commit(self, key, seq):
        if not self.accept(key, seq):
            return False
        if key not in self._s:
            self._s[key] = (seq, 1)
        else:
            high, bits = self._s[key]
            if seq > high:
                sh = seq - high
                bits = 0 if sh >= REPLAY_WIDTH else bits << sh
                self._s[key] = (seq, bits | 1)
            else:
                self._s[key] = (high, bits | (1 << (high - seq)))
        return True

    def sessions(self):
        return len(self._s)


def kat():
    salt = bytes((i * 7 + 1) & 0xFF for i in range(16))
    d = derive("YEC-KAT-IKM", salt, "msg", 0, "ygKATA|ygKATB").hex().upper()
    c0 = initial_chain("YEC-KAT-IKM", "ygKATA|ygKATB").upper()
    c1 = ratchet_step(c0.lower()).upper()
    return {"lang": "python", "version": VERSION,
            "derive": d, "chain0": c0, "chain1": c1}
