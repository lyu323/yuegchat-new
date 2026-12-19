# YUegChat 局域网后端代码

**可选组件**：App 本身是 P2P（每台手机自带 HTTP/TCP 服务端），不装这个后端也能局域网通信。这个后端用于：一台常开的机器（手机/树莓派/PC）做**消息中转 + 设备发现 + 离线队列**，让不同 Wi-Fi 时段、蓝牙与局域网通道的消息能汇合。

## 文件
| 文件 | 说明 |
|---|---|
| `server.py` | Python 3.8+ 零依赖主服务（HTTP + TCP + SQLite 离线队列 + 去重 + TTL + 心跳 + 可选 token） |
| `server.rs` | Rust 单文件版（`rustc -O server.rs -o yuegchat-backend`，零 crate，内存队列 + jsonl 持久化） |
| `test_backend.py` | 12 项自检（HTTP 状态/去重/密文透传/ACK + TCP hello/msg/ping） |

## 启动
```bash
python3 server.py                          # 默认 0.0.0.0:47832 / TCP 47833
python3 server.py --token mytoken --ttl 604800
python3 test_backend.py                    # 自检 12 项

rustc -O server.rs -o yuegchat-backend && ./yuegchat-backend
```

## 协议（与 App 内置 LocalNetworkServer 完全一致）
| 端口 | 接口 | 说明 |
|---|---|---|
| HTTP 47832 | `GET /` | 状态页 |
| | `GET /api/status` `/api/peers` `/api/messages?peer=x` `/api/health` | 状态/设备/消息/健康 |
| | `POST /api/message` | `{"from","name","text"}`，返回 `{"ok":true,...}`（App `sendHttp` 据此判送达） |
| | `POST /api/friend` `/api/ack` | 好友关系 / 投递确认 |
| TCP 47833 | `{"t":"hello","id","name"}` | 注册；上线自动补发离线队列 |
| | `{"t":"msg","to","text","msgId"}` | to 为空=广播；回 `{"t":"ack","msgId"}` |
| | `{"t":"ping"}` | 回 pong；与 App 客户端 20s 心跳对齐 |

## 与 App 对接
1. 「联网服务」页 → 远端投递填后端 IP（如 `192.168.1.10:47832`），App 发消息会 `POST /api/message`；
2. 「联网服务」页 → TCP 客户端连 `192.168.1.10:47833`，即可收到后端的实时转发与离线补发；
3. 局域网 UDP 47831（LanHub 发现/广播）和蓝牙 RFCOMM（BtHub，仅已配对设备）**不经后端**，仍由 App 直连；后端只在 HTTP/TCP 通道做中转，因此同一条消息经多通道到达时由 App 的 `DeliveryTracker`（Rust 去重）只落库一次。

## 安全与边界
- `YGE1:` 信封、`YG2:` 本地认证密文、`SECURE2:`/`SECURE1:` 端到端密文一律**原样转发不解密**，后端只看 `msgId`（从 YGE1 提取，否则内容摘要）与 `to` 字段做去重/路由；日志只记前缀与长度。
- 默认局域网免鉴权；`--token` 启用后 HTTP 需 `X-YuegChat-Token` 头、TCP hello 带 `token` 字段。
- 离线队列 SQLite/jsonl 持久化，TTL 默认 24h 自动清理；不含公网、云账号、推送、支付、实时音视频信令。
- 没有公网穿透或 TLS：如需跨网使用，请自行放在内网/VPN/反向代理之后。
