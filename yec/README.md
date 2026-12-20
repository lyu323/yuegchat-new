# YEC/1 多语言实现（1.0.38）

把 YEC 从「只有 Java 一套」扩成 **6 套实现 / 运行共一份协议规范**：
`spec/kat.json` 是唯一规范锚点，`tests/cross_lang.py` 是唯一互通裁判。

## 目录

```
yec/
├── spec/kat.json                规范锚点：KAT 向量、用途域、CROSS 参数、布局常量
├── c/
│   ├── yec.h                    C ABI（原语 / 信封 / 滑动窗口）
│   ├── yec.c                    纯 C 实现：SHA-256、HMAC/HKDF、AES-256-GCM、Base64url、棘轮、指纹/SAS、窗口
│   └── yec_cli.c                CLI：kat | seal | open | window
├── cpp/
│   ├── yec.hpp                  C++17 RAII 封装（std::string/vector、异常、自定义 deleter）
│   └── yec_demo.cpp             CLI/demo：kat | seal | open | window
├── python/
│   ├── yec_py/__init__.py       Python 实现：协议逻辑纯标准库，AEAD 经 ctypes 复用 C 的 GCM 原语
│   └── yec_cli.py               CLI：kat | seal | open | window
├── js/yec.mjs                   Node.js 实现：node:crypto 独立实现全部协议（含 AES-256-GCM）
├── tests/cross_lang.py          跨语言互通测试（46 项 / 16 组交叉）
└── Makefile                     lib / cli / cpp / cross / clean
```

另有仓库内既有两套：
- `app/src/main/java/com/yuegchat/app/yec/` —— Java 运行时（APK 内完整 YEC：加密 + 架构 + IM + 自动发现 + 不退出契约），`YecInterop.java` 是跨语言规范锚点。
- `rust/yuegchat-core/` —— Rust 原语核心（SHA-256/HMAC/HKDF/X25519/棘轮/防重放，编进 4 ABI 的 `.so`，由 JNI 供 Java 调用）。

## 构建与测试

```bash
make -C yec all          # 编译 libyec.so、C CLI、C++ CLI，并跑跨语言互通测试
make -C yec cross        # 只跑跨语言互通测试
```

CI 里 `make -C yec all` 是独立步骤，日志写入 `yec-cross.log`；Android APK 仍由 Gradle 编译，Rust `.so` 仍由 cargo 交叉编译。

`cross_lang.py` 校验：
1. Java 源码里的 KAT / PURPOSES / CROSS / 布局常量 == `spec/kat.json`（任一语言改动会被 CI 拦下）；
2. C / C++ / Python / Node.js 四套 CLI 的 `kat` 输出 == 规范三向量；
3. 4×4 交叉矩阵：任一套 `seal` 出的 `YEC1:` 信封，任一套 `open` 都还原同一明文；
4. 篡改信封（翻转一个字符）四套都拒绝；
5. 四套滑动窗口的乱序接受 / 窗口内重放拒绝 / 滑出窗口拒绝行为一致。

## 各实现分工（诚实说明）

| 实现 | 独立程度 | 用途 |
|---|---|---|
| Java | 完整协议 + 架构/IM/发现/生命周期 | Android APK 运行时，唯一进 dex 的 YEC |
| Rust | 原语核心（非完整信封组装） | 4 ABI `.so`，JNI 供 Java 用 |
| C | 完整协议独立实现（含手写 AES-256-GCM） | 宿主/后端/嵌入式可复用核心，Python 借它的 GCM 原语 |
| C++ | 完整协议封装（RAII 层，复用 C ABI） | 原生层安全调用示例，杜绝裸缓冲与越界 |
| Python | 协议逻辑纯标准库，AEAD 复用 C 原语 | 后端/工具链/测试编排；信封组装与 KDF 独立实现 |
| Node.js | 完整协议独立实现（node:crypto） | 前端/脚本/服务端同协议收发 |

> Python 标准库不含 AEAD，所以 `yec_py` 通过 ctypes 调 `libyec.so` 的 `yec_gcm_seal/open`；
> **信封组装、AAD、HKDF、棘轮、指纹、SAS、滑动窗口全部是 Python 自己写的**，
> 因此交叉矩阵里 Python 的 seal/open 是真正独立的协议路径，不是简单绑定。

## 边界

- 不是字面意义的「所有语言」：本版覆盖 6 种语言/运行时。Go、Kotlin、WebAssembly、Swift 等**未实装**，`spec/kat.json` 与统一 CLI 契约已为它们留好扩展位。
- C/C++/Python/Node 实现是**宿主侧**（CI/后端/工具），APK 内仍是 Java + Rust `.so`；没有把 C 核心塞进 Android 包（避免新增 ABI 与 NDK 构建链）。
- `canonical()` 在 ASCII 账号下与 Java `String.compareTo` 完全一致；非 ASCII 账号的跨语言字典序尚无差分测试（列入风险）。
- 时间窗 ±300s 依赖各机时钟，未处理大幅偏移/回滚。
- 仍无外部密码学审查；C 的 AES-GCM 是手写实现，已用 Python `cryptography`、Node `crypto`、Java 协议三方交叉验证，但上线高价值场景前建议替换为经审计的库实现或做完整 fuzzing。
