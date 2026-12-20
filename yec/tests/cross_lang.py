#!/usr/bin/env python3
"""YEC/1 跨语言互通测试（1.0.38）

校验三件事：
 1. 规范锚点：Java 源码里的 KAT / PURPOSES / CROSS / 布局常量 == spec/kat.json
 2. 向量一致：C / C++ / Python / Node.js 四套 CLI 的 kat 输出 == 规范 KAT
 3. 信封互通：4x4 交叉矩阵（任一实现 seal 的信封，任一实现都能 open 出同一明文）
    + 篡改拒绝 + 各语言滑动窗口乱序/重放行为一致
"""
import json
import os
import re
import subprocess
import sys

TESTS = os.path.dirname(os.path.abspath(__file__))
YEC = os.path.dirname(TESTS)
ROOT = os.path.dirname(YEC)
SPEC = json.load(open(os.path.join(YEC, "spec", "kat.json"), encoding="utf-8"))

CLIS = {
    "c":       [os.path.join(YEC, "c", "yec-cli")],
    "cpp":     [os.path.join(YEC, "cpp", "yec-cpp")],
    "python":  [sys.executable, os.path.join(YEC, "python", "yec_cli.py")],
    "node":    ["node", os.path.join(YEC, "js", "yec.mjs")],
}

results = []
def ok(name, cond, detail=""):
    results.append((name, bool(cond), detail))
    print(("✔ " if cond else "✘ ") + name + (" · " + detail if detail else ""))
    return bool(cond)

def run(lang, *args):
    p = subprocess.run(CLIS[lang] + list(args), capture_output=True, text=True, timeout=60)
    return p.returncode, p.stdout.strip(), p.stderr.strip()

# ---------------------------------------------------------------- 1 规范锚点
JAVA_YEC = os.path.join(ROOT, "app", "src", "main", "java", "com", "yuegchat", "app", "yec", "Yec.java")
JAVA_INTEROP = os.path.join(ROOT, "app", "src", "main", "java", "com", "yuegchat", "app", "yec", "YecInterop.java")
ys = open(JAVA_YEC, encoding="utf-8").read()
ins = open(JAVA_INTEROP, encoding="utf-8").read()
for key, const in (("derive", "KAT_DERIVE"), ("chain0", "KAT_CHAIN0"), ("chain1", "KAT_CHAIN1")):
    m = re.search(r'%s\s*=\s*"([0-9A-Fa-f]+)"' % const, ys)
    ok("规范锚点 · Java " + const, m is not None and m.group(1).upper() == SPEC["kat"][key])
ok("规范锚点 · Java VERSION", 'VERSION = "YEC/1.0.38"' in ys)
ok("规范锚点 · PURPOSES 十域",
   all(('"%s"' % p) in ins for p in SPEC["purposes"]) and "PURPOSES.length" in ys)
ok("规范锚点 · CROSS 参数",
   all(('"%s"' % SPEC["cross"][k]) in ins for k in ("secret", "from", "to", "purpose", "plain")))
ok("规范锚点 · 布局常量",
   all(("%s = %d" % (n.upper(), SPEC["layout"][n])) in ins
       for n in ("aad_head", "salt_len", "iv_len", "tag_len", "replay_width"))
   and ("HEAD_LEN = %d" % SPEC["layout"]["head_len"]) in ins)
ok("规范锚点 · 六套实现", 'LANGUAGES = { "java", "rust", "c", "cpp", "python", "node" }' in ins)
ok("规范锚点 · Rust 原语核心存在",
   os.path.exists(os.path.join(ROOT, "rust", "yuegchat-core", "src", "crypto.rs")))
for lang in CLIS:
    ok("实现文件存在 · " + lang, os.path.exists(CLIS[lang][-1]))

# ---------------------------------------------------------------- 2 KAT 与窗口
kats = {}
for lang in CLIS:
    rc, out, err = run(lang, "kat")
    try:
        j = json.loads(out)
        kats[lang] = j
        good = (rc == 0 and j.get("version") == "YEC/1.0.38"
                and all(j.get(k, "").lower() == SPEC["kat"][k].lower()
                        for k in ("derive", "chain0", "chain1")))
        ok("KAT 向量一致 · " + lang, good, j.get("derive", err)[:16] + "…")
    except Exception as e:
        ok("KAT 向量一致 · " + lang, False, err or str(e))
for lang in CLIS:
    rc, out, err = run(lang, "window")
    try:
        j = json.loads(out)
        ok("滑动窗口乱序/重放 · " + lang, rc == 0 and j.get("window") is True, out)
    except Exception:
        ok("滑动窗口乱序/重放 · " + lang, False, err or out)

# ---------------------------------------------------------------- 3 信封交叉矩阵
envs = {}
for lang in CLIS:
    rc, out, err = run(lang, "seal")
    good = rc == 0 and out.startswith("YEC1:")
    ok("生成信封 · " + lang, good, out[:24] + "…" if good else err)
    envs[lang] = out

matrix = 0
for src, env in envs.items():
    if not env.startswith("YEC1:"):
        continue
    for dst in CLIS:
        rc, out, err = run(dst, "open", env)
        good = rc == 0 and out == SPEC["cross"]["plain"]
        ok("互通 %s → %s" % (src, dst), good, "" if good else (err or out))
        matrix += 1 if good else 0
ok("交叉矩阵完整", matrix == len(CLIS) * len(CLIS), "%d/%d 组合" % (matrix, len(CLIS) ** 2))

# 篡改拒绝：改一个字符，所有实现都不得还原明文
if envs:
    base = next(iter(envs.values()))
    if len(base) > 20:
        pos = base.index(":") + 9
        bad = base[:pos] + ("A" if base[pos] != "A" else "B") + base[pos + 1:]
        for lang in CLIS:
            rc, out, _ = run(lang, "open", bad)
            ok("篡改信封拒绝 · " + lang, rc != 0 and out != SPEC["cross"]["plain"])

failed = [n for n, c, _ in results if not c]
print("\n== YEC 跨语言汇总 ==")
print("检查 %d 项 · 通过 %d · 失败 %d · 交叉组合 %d/%d · 实现 %d 套 + Java/Rust"
      % (len(results), len(results) - len(failed), len(failed), matrix,
         len(CLIS) ** 2, len(CLIS)))
if failed:
    print("失败项：" + " / ".join(failed))
    sys.exit(1)
print("YEC/1 跨语言互通全部通过")
