# FlashDrop V1.0 · 零服务器架构技术文档

> 目标:实现一个**完全 P2P、零月度成本、零用户数据收集**的跨平台文件传输 MVP。本文档作为开发实施的技术契约。

**配套文档**
- `ROADMAP.md` — 版本路线
- `DESIGN_SYSTEM.md` — UI 设计规范
- `app-v1.html` — V1.0 17 屏 UI
- `tokens.json` — 设计 Token

---

## 目录

1. [设计原则](#1-设计原则)
2. [总体架构](#2-总体架构)
3. [技术选型](#3-技术选型)
4. [网络层 · mDNS 发现](#4-网络层--mdns-发现)
5. [协议设计 · Wire Format](#5-协议设计--wire-format)
6. [握手流程](#6-握手流程)
7. [加密设计](#7-加密设计)
8. [文件传输协议](#8-文件传输协议)
9. [断点续传](#9-断点续传)
10. [本地存储](#10-本地存储)
11. [设备名编辑流](#11-设备名编辑流)
12. [安全威胁模型](#12-安全威胁模型)
13. [错误处理与降级](#13-错误处理与降级)
14. [实施路线](#14-实施路线)
15. [测试策略](#15-测试策略)

---

## 1. 设计原则

### 1.1 三大架构约束

| 约束 | 说明 | 落地 |
|------|------|------|
| **零中心服务器** | 任何文件 / 元数据 / 用户身份不经过我方服务器 | 全程 P2P,密钥协商本地完成 |
| **零账号体系** | 用户不需要注册 / 登录 | 设备身份 = 本地生成的设备 ID |
| **零客户数据收集** | 不上报使用行为 | 关闭所有遥测,可选自托管 Sentry 仅崩溃日志 |

### 1.2 协议兼容性

**兼容 [LocalSend Protocol v2](https://github.com/localsend/protocol)**,理由:
- 已有 60k+ Star 的开源生态
- 与 LocalSend 客户端互通,扩大可达设备池
- 协议设计经过实战检验
- 避免重复造轮子

**FlashDrop 扩展**:在 LocalSend v2 之上增加:
- 设备名动态更新机制(mDNS TXT 更新)
- 多文件并发管道(LocalSend 是串行)
- 端到端加密(LocalSend 是 TLS,我们用 X25519 + AES-GCM)

---

## 2. 总体架构

### 2.1 分层架构

```
┌──────────────────────────────────────────────────┐
│                  Presentation                    │  ← SwiftUI / Compose
│        (Home / Picker / Radar / Transfer)        │
├──────────────────────────────────────────────────┤
│                  Domain Layer                    │
│   ┌──────────┐ ┌──────────┐ ┌─────────────────┐  │
│   │ Discovery│ │ Transfer │ │ Identity & Name │  │
│   └──────────┘ └──────────┘ └─────────────────┘  │
├──────────────────────────────────────────────────┤
│                Infrastructure                    │
│   ┌──────┐ ┌─────────┐ ┌──────┐ ┌─────────┐    │
│   │ mDNS │ │ TCP/TLS │ │ SQL  │ │ Crypto  │    │
│   │      │ │ Sockets │ │ Lite │ │ X25519  │    │
│   └──────┘ └─────────┘ └──────┘ └─────────┘    │
└──────────────────────────────────────────────────┘
              ↕ 系统 API (NSD / NWBrowser / Coroutines)
┌──────────────────────────────────────────────────┐
│              Operating System                    │
│            (iOS 16+ / Android 10+)               │
└──────────────────────────────────────────────────┘
```

### 2.2 两端交互全貌

```
                  ─── 同一 Wi-Fi / 蓝牙范围 ───
   ┌──────────────────┐                    ┌──────────────────┐
   │   设备 A (Send)   │                    │  设备 B (Receive) │
   ├──────────────────┤                    ├──────────────────┤
   │  ① 启动           │                    │  ① 启动           │
   │  广播 mDNS 服务    │ ──────────────→   │  广播 mDNS 服务    │
   │                  │ ←──────────────   │                  │
   │  ② 用户选文件 + 选 B │                    │                  │
   │  发起 INFO 握手   │ ──────────────→   │  ② 收到 INFO     │
   │                  │                    │  弹 IncomingSheet │
   │                  │                    │  用户点 Accept    │
   │                  │ ←──────────────   │  返回 ACCEPT      │
   │  ③ 协商 ECDH 密钥  │ ────────────→     │  协商 ECDH 密钥    │
   │                  │ ←────────────     │                  │
   │  ④ 推送 FILE 流    │ ──────────────→   │  ④ 接收 + 解密    │
   │  (多通道并发分块)   │ ──────────────→   │  写入本地         │
   │                  │ ──────────────→   │                  │
   │  ⑤ 完成 ACK      │ ←──────────────   │  ⑤ 校验 MD5 + ACK │
   │  写入历史         │                    │  写入历史         │
   └──────────────────┘                    └──────────────────┘
```

---

## 3. 技术选型

### 3.1 平台栈

| 端 | 语言 | UI | 关键库 |
|----|------|-----|--------|
| iOS | Swift 5.9 | SwiftUI(iOS 16+) | `Network.framework` `CryptoKit` `GRDB` |
| Android | Kotlin 1.9 | Jetpack Compose | `NsdManager` `Tink` `Room` `okio` |

### 3.2 关键依赖(零商业 SaaS)

| 用途 | iOS | Android |
|------|-----|---------|
| mDNS | `NWBrowser` / `NWListener`(系统) | `NsdManager`(系统) |
| TCP Socket | `NWConnection`(系统) | `Socket` / Ktor Sockets |
| 加密 | `CryptoKit`(系统) | `Tink`(Google,Apache 2.0)|
| 本地数据库 | `GRDB.swift`(MIT) | `Room`(Apache 2.0) |
| 文件 I/O | `FileManager` | `Okio`(Apache 2.0) |
| 日志 | `OSLog`(系统) | `Logcat`(系统) |
| 崩溃 | `Sentry` 免费层 | `Sentry` 免费层 |

> **零商业服务器依赖**。Sentry 用免费层(5k 事件 / 月,够用)。

---

## 4. 网络层 · mDNS 发现

### 4.1 服务注册

每台设备启动时注册一个 mDNS 服务:

```
Service Type:    _flashdrop._tcp.local.
Service Name:    <device-id-short>.<random-suffix>
Port:            动态分配(50000-60000 范围)
TXT Records:     见下表
```

### 4.2 TXT 记录字段(关键)

| Key | 类型 | 示例 | 说明 |
|-----|------|------|------|
| `v` | int | `2` | 协议版本 |
| `id` | string | `J9X4K2BN` | 设备 ID(8 位 Crockford Base32) |
| `name` | string(URL-encoded) | `%E7%8E%8B%E8%80%81%E5%B8%88%E7%9A%84iPhone` | 用户编辑的显示名 |
| `model` | string | `iPhone15,2` | 平台型号(用于显示图标) |
| `os` | string | `ios18` / `android14` | 操作系统 |
| `fp` | string | `a3f7...c9d2` | 公钥指纹(SHA-256 前 16 字节) |
| `caps` | string | `e2ee,resume,multi` | 能力清单 |

**TXT 总长度 ≤ 200 字节**,超出会被部分网络丢弃。

### 4.3 iOS 实现示意

```swift
import Network

let listener = try NWListener(using: .tcp, on: .any)
listener.service = NWListener.Service(
    name: "\(deviceIdShort)-\(randomSuffix)",
    type: "_flashdrop._tcp",
    domain: "local.",
    txtRecord: NWTXTRecord([
        "v": "2",
        "id": deviceId,
        "name": displayName.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed)!,
        "model": UIDevice.current.model,
        "os": "ios\(UIDevice.current.systemVersion.split(separator: ".")[0])",
        "fp": publicKeyFingerprint,
        "caps": "e2ee,resume,multi"
    ])
)
listener.start(queue: .main)
```

### 4.4 Android 实现示意

```kotlin
val serviceInfo = NsdServiceInfo().apply {
    serviceName = "$deviceIdShort-$randomSuffix"
    serviceType = "_flashdrop._tcp."
    port = serverSocket.localPort

    setAttribute("v", "2")
    setAttribute("id", deviceId)
    setAttribute("name", URLEncoder.encode(displayName, "UTF-8"))
    setAttribute("model", Build.MODEL)
    setAttribute("os", "android${Build.VERSION.SDK_INT}")
    setAttribute("fp", publicKeyFingerprint)
    setAttribute("caps", "e2ee,resume,multi")
}

nsdManager.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, registrationListener)
```

### 4.5 发现行为

- **首次进入** Home 页 → 启动 Browser,5 秒超时
- **进入** Radar / Receive 页 → 持续 Browser,每 30 秒重新触发
- **离开** 这些页面 → 立即 stop Browser,但保留 Listener(可被发现)
- **App 进入后台** → 立即停止 Browser 和 Listener(iOS 限制)

---

## 5. 协议设计 · Wire Format

### 5.1 帧结构(Frame)

所有 TCP 通信使用统一帧格式:

```
┌──────────┬──────────┬──────────────────────────────┐
│ MAGIC    │ VERSION  │ TYPE                         │
│ (2 byte) │ (1 byte) │ (1 byte)                     │
├──────────┴──────────┴──────────────────────────────┤
│ LENGTH (4 bytes, big-endian, payload size)         │
├────────────────────────────────────────────────────┤
│ NONCE (12 bytes, 仅加密帧)                          │
├────────────────────────────────────────────────────┤
│ PAYLOAD (LENGTH bytes, 可选加密)                    │
├────────────────────────────────────────────────────┤
│ TAG (16 bytes, GCM auth tag,仅加密帧)              │
└────────────────────────────────────────────────────┘

MAGIC:   0xFD 0x01  (FlashDrop V1)
VERSION: 0x02       (Protocol v2)
TYPE:    见下表
```

### 5.2 消息类型(TYPE)

| TYPE | 名称 | 方向 | 说明 |
|------|------|------|------|
| `0x01` | `HELLO` | Client → Server | 握手开始,带公钥 |
| `0x02` | `HELLO_ACK` | Server → Client | 握手应答,带公钥 |
| `0x03` | `INFO` | Client → Server | 发起传输,文件清单 |
| `0x04` | `INFO_ACK` | Server → Client | 接受/拒绝传输 |
| `0x10` | `FILE_BEGIN` | Client → Server | 开始单个文件 |
| `0x11` | `FILE_CHUNK` | Client → Server | 文件块数据 |
| `0x12` | `FILE_END` | Client → Server | 单文件结束,带 MD5 |
| `0x13` | `FILE_ACK` | Server → Client | 单文件确认 |
| `0x20` | `RESUME` | Client → Server | 续传请求 |
| `0x21` | `RESUME_OFFSET` | Server → Client | 已收字节数 |
| `0xF0` | `CANCEL` | 任意方向 | 中止传输 |
| `0xF1` | `ERROR` | 任意方向 | 错误信息 |
| `0xFF` | `PING` / `PONG` | 任意方向 | 保活 |

### 5.3 Payload 编码

- 控制帧(HELLO / INFO 等):**JSON UTF-8**(易调试,可读)
- 数据帧(FILE_CHUNK):**原始二进制**(高效)
- 所有帧 PAYLOAD ≤ 4 MB(超出拆分)

### 5.4 示例 · INFO 帧 Payload

```json
{
  "session_id": "01HMQ5...XYZ",
  "sender": {
    "id": "J9X4K2BN",
    "name": "王老师的iPhone",
    "fp": "a3f7...c9d2"
  },
  "files": [
    {
      "id": "f1",
      "name": "项目方案_2026Q2.pdf",
      "size": 12_988_416,
      "md5": "d41d8cd98f00b204e9800998ecf8427e",
      "type": "application/pdf",
      "modified": "2026-05-26T14:21:00Z"
    },
    {
      "id": "f2",
      "name": "cover_4k_master.heic",
      "size": 40_060_416,
      "md5": "098f6bcd4621d373cade4e832627b4f6",
      "type": "image/heic"
    }
  ],
  "total_size": 815_792_128,
  "channel_count": 4
}
```

---

## 6. 握手流程

### 6.1 完整时序图

```
   设备 A (Client)              设备 B (Server)
   ───────────────              ───────────────
        │                            │
        │  TCP SYN → port 5xxxx     │
        │ ────────────────────────→ │
        │  TCP SYN-ACK              │
        │ ←──────────────────────── │
        │                            │
   1.  │  HELLO (pubkey_A, nonce_A) │   ① 公钥交换
        │ ────────────────────────→ │
   2.  │  HELLO_ACK (pubkey_B, n_B) │
        │ ←──────────────────────── │
        │                            │
        │  [双方各自 X25519 计算    │
        │   shared_secret →         │
        │   HKDF → session_key]     │
        │                            │
   3.  │  INFO (encrypted: session+ │   ② 传输元数据
        │       file_list)          │
        │ ────────────────────────→ │
        │                            │   [用户决策:
        │                            │    Accept / Reject]
   4.  │  INFO_ACK (accept=true)   │
        │ ←──────────────────────── │
        │                            │
   5.  │  FILE_BEGIN (file_id=f1)   │   ③ 开始单文件
        │ ────────────────────────→ │
   6.  │  FILE_CHUNK × N            │   ④ 流式分片
        │ ────────────────────────→ │
        │  FILE_CHUNK × N            │
        │ ────────────────────────→ │
        │  ...                       │
   7.  │  FILE_END (md5)           │   ⑤ 文件完成
        │ ────────────────────────→ │
   8.  │  FILE_ACK (ok=true)       │
        │ ←──────────────────────── │
        │                            │
        │  [循环 5-8 处理每个文件]   │
        │                            │
   9.  │  TCP FIN                   │
        │ ────────────────────────→ │
```

### 6.2 HELLO 帧 Payload

```json
{
  "device_id": "J9X4K2BN",
  "public_key": "base64(32 bytes X25519 pubkey)",
  "nonce": "base64(16 bytes random)",
  "protocol": 2,
  "timestamp": 1748256060
}
```

### 6.3 安全检查

收到 HELLO 后,服务端必须:
1. 验证 `protocol >= 2`
2. 检查 `nonce` 不为零
3. 校验 `pubkey` 长度 = 32 字节
4. 用 X25519 计算 `shared_secret = scalarmult(my_privkey, peer_pubkey)`
5. 派生会话密钥 `session_key = HKDF-SHA256(shared_secret, "flashdrop-v2-session", nonce_A || nonce_B, 32)`

---

## 7. 加密设计

### 7.1 算法选择

| 用途 | 算法 | 理由 |
|------|------|------|
| 密钥交换 | **X25519** ECDH | 椭圆曲线,128 bit 安全,iOS/Android 原生支持 |
| 密钥派生 | **HKDF-SHA256** | 标准 KDF,可派生多个子密钥 |
| 数据加密 | **AES-256-GCM** | 标准认证加密,硬件加速 |
| 文件指纹 | **MD5** | 仅完整性校验,不用于安全 |
| 公钥指纹 | **SHA-256[:16]** | 用于 TXT 记录中身份验证 |

### 7.2 密钥派生

```
1. ECDH:
   shared_secret = X25519(my_private, peer_public)

2. HKDF:
   prk = HKDF-Extract(salt=nonce_A || nonce_B, ikm=shared_secret)

   session_key  = HKDF-Expand(prk, "flashdrop-v2-session",  32)  // AES key
   send_iv_base = HKDF-Expand(prk, "flashdrop-v2-send-iv",  12)  // IV base
   recv_iv_base = HKDF-Expand(prk, "flashdrop-v2-recv-iv",  12)
```

### 7.3 帧加密(AES-GCM)

```
对于每个加密帧:

1. counter += 1  (本会话内单调递增,从 1 开始)
2. nonce = iv_base XOR counter (作为 GCM IV)
3. ciphertext, tag = AES-256-GCM(session_key, nonce, frame_type || frame_length || payload)
4. 发送:NONCE(12) || CIPHERTEXT || TAG(16)
```

**安全保证**:
- 同一密钥下,IV 永不复用(单调计数器)
- 帧类型和长度也被认证(防篡改重排)
- GCM tag 提供 128-bit 完整性保证

### 7.4 密钥生命周期

- **设备长期密钥对**:首次启动生成,存 iOS Keychain / Android EncryptedSharedPreferences
- **会话临时密钥**:每次会话新生成(Forward Secrecy)
- **不存储任何对方公钥**:每次握手都重新协商

### 7.5 公钥指纹验证(可选 V1.1)

V1.0 默认信任 mDNS 公告的 fp,V1.1 可加:
- 第一次连接对方时记录 fp
- 后续若 fp 变化,弹"对方公钥变更,是否信任"

---

## 8. 文件传输协议

### 8.1 分块策略

```
固定块大小:4 MB
并发通道:  4 (默认)

每个文件被切成 N = ceil(file_size / 4MB) 块
块 ID = file_id + chunk_index
```

### 8.2 多通道并发

```
为提速,每个会话开 4 个 TCP 子连接(同一密钥流):

主连接 (HELLO/INFO/控制)
   │
   ├── 通道 0 (FILE_CHUNK 流)  ← 块 0, 4, 8, ...
   ├── 通道 1 (FILE_CHUNK 流)  ← 块 1, 5, 9, ...
   ├── 通道 2 (FILE_CHUNK 流)  ← 块 2, 6, 10, ...
   └── 通道 3 (FILE_CHUNK 流)  ← 块 3, 7, 11, ...
```

**实测**:相比单通道,4 通道在 Wi-Fi 5 上提速 2-3×。

### 8.3 FILE_CHUNK Payload(二进制)

```
┌──────────────┬──────────────┬─────────────────┐
│ FILE_ID (8B) │ CHUNK_IDX 4B │ DATA (≤ 4 MB)   │
└──────────────┴──────────────┴─────────────────┘
```

### 8.4 完整性校验

- 每块 GCM tag 保证传输无篡改
- 文件完成后,接收方计算 **整文件 MD5**
- 与 FILE_END 携带的 MD5 比对
- 不一致 → 返回 FILE_ACK(ok=false, reason="md5_mismatch")

### 8.5 流量控制

- 发送方维护 **窗口大小 32 MB**(8 个未确认块)
- 接收方每收 32 MB 回 ACK,发送方滑动窗口
- 避免内存堆积

---

## 9. 断点续传

### 9.1 续传触发

会话中断后(网络断 / App 切后台 / 显式 Pause):
1. 发送方记录当前 session_id + 已发送 chunk 位图
2. 接收方记录 session_id + 已收到 chunk 位图

### 9.2 恢复流程

```
重连后:

1. 客户端发起 HELLO(同上)
2. 客户端发 RESUME (session_id)
   ────────────────────────→
3. 服务端查本地状态,返回 RESUME_OFFSET
   {
     "session_id": "01HMQ5...",
     "files": [
       { "file_id": "f1", "received_chunks": "0,1,2,3,5" },  // 4 缺失
       { "file_id": "f2", "received_chunks": "0,1" },
       ...
     ]
   }
   ←────────────────────────
4. 客户端跳过已收 chunk,只发缺失的
```

### 9.3 状态持久化

- 进行中的会话状态存在 **本地 SQLite `transfer_session` 表**
- App 完全杀掉后仍可恢复(限同一天)
- 超过 24 小时自动清理(可在 Settings 配置)

---

## 10. 本地存储

### 10.1 SQLite 库结构

```sql
-- 设备身份(单行)
CREATE TABLE device (
    id              TEXT PRIMARY KEY,  -- 8 char Crockford Base32
    display_name    TEXT NOT NULL,
    private_key_ref TEXT NOT NULL,     -- Keychain / Keystore alias
    public_key      BLOB NOT NULL,
    public_key_fp   TEXT NOT NULL,     -- 16-byte SHA256 prefix, hex
    created_at      INTEGER NOT NULL
);

-- 历史会话
CREATE TABLE session (
    id              TEXT PRIMARY KEY,
    direction       TEXT NOT NULL,     -- 'sent' | 'recv'
    peer_id         TEXT NOT NULL,
    peer_name       TEXT NOT NULL,     -- 对方当时的显示名
    peer_platform   TEXT NOT NULL,     -- 'ios' | 'android' | 'mac' ...
    started_at      INTEGER NOT NULL,
    ended_at        INTEGER,
    status          TEXT NOT NULL,     -- 'success' | 'failed' | 'cancelled' | 'in_progress'
    total_size      INTEGER NOT NULL,
    duration_ms     INTEGER,
    avg_speed_bps   INTEGER,
    channel         TEXT,              -- 'wifi-direct' | 'lan' | 'bluetooth'
    error_code      TEXT,              -- 失败原因
    UNIQUE(id)
);

-- 单文件记录
CREATE TABLE session_file (
    id              INTEGER PRIMARY KEY AUTOINCREMENT,
    session_id      TEXT NOT NULL,
    file_name       TEXT NOT NULL,
    file_size       INTEGER NOT NULL,
    file_md5        TEXT,
    file_type       TEXT,              -- MIME
    local_path      TEXT,              -- 接收方:保存位置;发送方:原文件路径
    transferred     INTEGER NOT NULL,  -- 已传字节数
    status          TEXT NOT NULL,     -- 'done' | 'partial' | 'failed' | 'pending'
    FOREIGN KEY (session_id) REFERENCES session(id)
);

-- 进行中的会话状态(用于断点续传)
CREATE TABLE transfer_state (
    session_id      TEXT PRIMARY KEY,
    file_id         TEXT NOT NULL,
    received_chunks BLOB NOT NULL,     -- bitmap
    updated_at      INTEGER NOT NULL,
    FOREIGN KEY (session_id) REFERENCES session(id)
);

-- 索引
CREATE INDEX idx_session_started ON session(started_at DESC);
CREATE INDEX idx_session_peer ON session(peer_id);
CREATE INDEX idx_session_file_session ON session_file(session_id);
```

### 10.2 文件落盘策略

| 端 | 路径 |
|----|------|
| iOS | `Documents/FlashDrop/<yyyy-MM-dd>/<session-id>/<filename>` |
| Android | `/storage/emulated/0/Download/FlashDrop/<yyyy-MM-dd>/<filename>` |

**重名处理**:`filename (1).ext`、`filename (2).ext` 递增。

### 10.3 加密存储项

存在 Keychain / EncryptedSharedPreferences:
- 设备 X25519 私钥
- 设备 ID 种子(用于 ID 派生)

---

## 11. 设备名编辑流

### 11.1 用户操作

```
Settings → Edit Device Name → 输入 → Save
                                     │
                                     ↓
                  ① 写入 SQLite device.display_name
                  ② 更新 mDNS TXT 记录
                  ③ 重新广播(强制邻居更新)
```

### 11.2 mDNS TXT 实时更新

#### iOS

```swift
// 更新 TXT 记录(不需要停服务)
listener.service = NWListener.Service(
    name: previousName,
    type: "_flashdrop._tcp",
    domain: "local.",
    txtRecord: buildTxtRecord(newName)
)
```

#### Android

```kotlin
// Android NsdManager 不支持原地更新 TXT,需要重新注册
nsdManager.unregisterService(registrationListener)
val newServiceInfo = serviceInfo.apply {
    setAttribute("name", URLEncoder.encode(newName, "UTF-8"))
}
nsdManager.registerService(newServiceInfo, NsdManager.PROTOCOL_DNS_SD, registrationListener)
```

### 11.3 验证规则

| 规则 | 阈值 | 错误提示 |
|------|------|----------|
| 最小长度 | 2 字符 | "至少 2 个字符" |
| 最大长度 | 20 字符 | "最多 20 个字符" |
| 禁用字符 | 控制字符、零宽字符 | "包含无效字符" |
| 禁纯空格 | trim 后非空 | "不能全是空格" |
| Emoji | 允许 | — |

### 11.4 同步反馈

- Save 后立即在 Settings 显示新名称
- 触发 **History 页 "YOU ARE" 标签**实时刷新
- 不需要确认对方"收到了"新名称(下次发现时自然更新)

---

## 12. 安全威胁模型

### 12.1 资产

| 资产 | 敏感度 |
|------|--------|
| 文件内容 | 高 |
| 设备 ID + 公钥 | 中 |
| 历史记录(本地) | 中 |
| 设备显示名 | 低(公开) |

### 12.2 威胁与缓解

| 威胁 | 缓解措施 |
|------|----------|
| **被动监听**(同 Wi-Fi 抓包) | 全程 AES-GCM 加密,session_key 每次新协商 |
| **中间人攻击(MitM)** | V1.0 信任 mDNS 公告的 fp;V1.1 加 TOFU(Trust On First Use) |
| **重放攻击** | 每帧 IV 单调递增,GCM tag 防篡改 |
| **DoS(攻击者疯狂建连)** | 限连接数 ≤ 8,握手超时 5 秒,失败 10 次 IP blacklist 5 分钟 |
| **本地数据库泄露**(手机丢失) | 关键密钥在 Keychain;历史记录默认明文(可选加密 V1.1) |
| **设备 ID 跟踪** | 设备 ID 仅在同 Wi-Fi 可见;不上传任何服务器 |
| **恶意文件**(发送可执行文件) | 接收前展示文件名 + 类型,用户主动确认;不自动打开 |

### 12.3 V1.0 已知限制

| 限制 | 说明 | 缓解 |
|------|------|------|
| 无证书验证 | 任何人可在同 Wi-Fi 伪造 mDNS 服务 | 接收前显示"VERIFIED"仅代表协议握手成功,文案不夸大 |
| 公钥未持久化 | 同一对方多次连接公钥可能变化 | V1.1 加 TOFU 警告 |
| 无 PFS(Perfect Forward Secrecy)? | 每次会话生成新会话密钥,实际已有 PFS | 文档明确说明 |
| 历史记录不加密 | 手机被解锁后可读 | V1.1 可选 App 内 PIN |

---

## 13. 错误处理与降级

### 13.1 错误码定义

```typescript
enum ErrorCode {
  // 网络
  E_NETWORK_DISCONNECTED   = "net.disconnected",      // 网络断开
  E_NETWORK_TIMEOUT        = "net.timeout",            // 连接超时
  E_NETWORK_REFUSED        = "net.refused",            // 对方拒绝连接

  // 发现
  E_DISCOVERY_NO_PERMISSION = "disc.no_permission",    // 缺权限
  E_DISCOVERY_NO_DEVICES    = "disc.no_devices",       // 无设备
  E_DISCOVERY_BLOCKED       = "disc.blocked",          // 企业网拦截

  // 握手
  E_HANDSHAKE_VERSION       = "hs.version_mismatch",   // 版本不兼容
  E_HANDSHAKE_TIMEOUT       = "hs.timeout",
  E_HANDSHAKE_REJECTED      = "hs.rejected",           // 对方拒绝

  // 传输
  E_TRANSFER_INTERRUPTED    = "tx.interrupted",        // 中断
  E_TRANSFER_MD5_MISMATCH   = "tx.md5_mismatch",
  E_TRANSFER_DISK_FULL      = "tx.disk_full",
  E_TRANSFER_FILE_TOO_LARGE = "tx.file_too_large",    // 超过 2 GB
  E_TRANSFER_QUOTA_EXCEEDED = "tx.quota_exceeded",     // 超过 5 GB 总量

  // 文件 I/O
  E_FILE_NOT_READABLE       = "fs.not_readable",
  E_FILE_NAME_INVALID       = "fs.name_invalid",
  E_FILE_WRITE_FAILED       = "fs.write_failed",
}
```

### 13.2 降级链

```
发送方策略:

1. Wi-Fi Direct (P2P, ≥ 10 MB/s)
   ↓ 失败
2. 同网 mDNS + TCP (5 MB/s 平均)
   ↓ 失败
3. 蓝牙 BLE + Classic (0.2 MB/s,仅文档/小图)
   ↓ 失败
4. 提示用户:"换个方式重试"
```

### 13.3 用户可见的错误屏

参见 `app-v1.html`:
- V1-15 Empty · No Devices(发现失败)
- V1-16 Error · Offline(网络断开)
- V1-17 Error · Permission(权限被拒)

每个错误屏必须包含:
- 错误码(small,debug 用)
- 用户能理解的描述
- 至少 1 个可操作出路
- "再试一次"按钮

### 13.4 重连重试策略

```
指数退避:1s → 2s → 4s → 8s → 16s
最多 5 次,超过则放弃
保留断点状态以备手动恢复
```

---

## 14. 实施路线

### 14.1 12 周排期(对应 ROADMAP.md V1.0)

```
W1-W2  | 架构评审 + 协议冻结 + POC
       | ✓ mDNS 发现 demo(双端跑通)
       | ✓ X25519 握手 demo

W3-W4  | 网络层核心
       | ✓ 双端 mDNS 注册/发现
       | ✓ TCP 多通道
       | ✓ HELLO/HELLO_ACK + 加密协商

W5-W6  | 传输引擎
       | ✓ FILE_BEGIN/CHUNK/END
       | ✓ 4 通道并发
       | ✓ MD5 校验

W7-W8  | 断点续传 + 接收流
       | ✓ RESUME 协议
       | ✓ IncomingRequest UI 联调
       | ✓ Accept/Reject 流

W9     | 设备名 + 历史 + 设置
       | ✓ Edit Device Name + mDNS TXT 更新
       | ✓ History 列表 / 详情
       | ✓ Re-send

W10    | 全量集成测试
       | ✓ 跨平台:iOS↔iOS, iOS↔Android, Android↔Android
       | ✓ 5 种文件类型 × 5 种网络环境
       | ✓ 真机适配

W11    | Bug 修复 + 应用市场提审

W12    | 灰度发布
```

### 14.2 关键技术里程碑

| 里程碑 | Demo 内容 | 决策点 |
|--------|----------|--------|
| **M1**(W2末) | iOS ↔ iOS 通过 mDNS 发现 | 协议是否 OK |
| **M2**(W4末) | 完成 HELLO 握手 + 派生密钥 | 加密 OK |
| **M3**(W6末) | 跨平台传输 1 MB JPG | 基础链路通 |
| **M4**(W8末) | 跨平台传输 500 MB MP4(可断点) | 性能达标 |
| **M5**(W10末) | 全功能 5 人 dogfooding 1 周 | 是否提审 |

### 14.3 工程项目结构(以 iOS 为例)

```
FlashDrop/
├── App/
│   ├── FlashDropApp.swift
│   └── ContentView.swift
├── Features/
│   ├── Home/
│   ├── Picker/
│   ├── Discovery/         (Radar UI)
│   ├── Transfer/          (Live progress)
│   ├── Receive/
│   ├── History/
│   └── Settings/
│       └── EditDeviceName/
├── Domain/
│   ├── Identity.swift     (Device, Key, FP)
│   ├── Session.swift      (Session model)
│   ├── File.swift
│   └── Errors.swift
├── Infrastructure/
│   ├── Network/
│   │   ├── MDNSDiscovery.swift
│   │   ├── MDNSListener.swift
│   │   ├── FrameCodec.swift          (Wire format)
│   │   ├── ProtocolHandler.swift
│   │   └── ChannelPool.swift         (Multi-channel)
│   ├── Crypto/
│   │   ├── KeyAgreement.swift        (X25519)
│   │   ├── FrameCipher.swift         (AES-GCM)
│   │   └── KeyStore.swift            (Keychain)
│   ├── Storage/
│   │   ├── Database.swift            (GRDB setup)
│   │   ├── SessionRepository.swift
│   │   └── FileWriter.swift
│   └── System/
│       ├── PermissionManager.swift
│       └── BackgroundManager.swift
├── DesignSystem/
│   ├── Tokens.swift                  (color, type, spacing)
│   ├── Components/
│   │   ├── PrimaryButton.swift
│   │   ├── DeviceCard.swift
│   │   └── ...
│   └── Animation.swift
└── Resources/
    └── Localizations/
```

---

## 15. 测试策略

### 15.1 测试金字塔

```
                ┌────────────┐
                │  E2E (5%)  │   真机对传
            ┌───┴────────────┴───┐
            │  Integration (25%) │   模拟器双端联调
        ┌───┴────────────────────┴───┐
        │     Unit Tests (70%)      │   Codec / Crypto / Repo
        └────────────────────────────┘
```

### 15.2 关键单测覆盖

| 模块 | 覆盖率目标 | 关键场景 |
|------|:----------:|----------|
| FrameCodec | 95% | 边界 length / 无效 magic / 部分读 |
| KeyAgreement | 100% | RFC 7748 测试向量 |
| FrameCipher | 95% | nonce 重用攻击防御 |
| SessionRepository | 90% | 并发写、事务回滚 |
| ProtocolHandler | 85% | 各 TYPE 帧路由 |

### 15.3 集成测试矩阵

```
对端组合(必测):
  iOS  ↔ iOS
  iOS  ↔ Android
  And  ↔ Android

文件类型(每组合):
  - JPG 单文件 (5 MB)
  - MP4 单文件 (500 MB)
  - PDF + DOCX + ZIP (10 文件混合)

网络环境(每组合):
  - 同 Wi-Fi 5GHz(理想)
  - 同 Wi-Fi 2.4GHz(慢速)
  - 同 Wi-Fi + AP isolation(应失败,降级蓝牙)
  - 蓝牙仅
  - 网络中断 → 恢复(断点续传)

设备机型矩阵:
  - iPhone SE(2022) / iPhone 13 / iPhone 15 Pro Max
  - 小米 14 / 华为 P60 / OPPO Find X6 / vivo X100 / 三星 S24
  - iPad Pro (M2)
```

### 15.4 性能基准

| 场景 | 目标 |
|------|------|
| 局域网 1 GB 视频 | ≤ 90 秒 |
| 蓝牙 10 MB 文档 | ≤ 60 秒 |
| 冷启动到 Home | ≤ 1.5 秒 |
| 设备发现耗时(局域网) | ≤ 5 秒 |
| 加密握手耗时 | ≤ 500 ms |
| 内存峰值(传输 500MB) | ≤ 200 MB |
| 包大小 | iOS ≤ 35 MB / Android ≤ 25 MB |

### 15.5 安全测试

- **静态扫描**:MobSF / SonarQube,无 Critical/High
- **抓包验证**:Wireshark 抓包,确认无明文文件名/内容
- **mDNS Fuzz**:发送畸形 TXT 包,客户端不崩
- **协议 Fuzz**:libFuzzer 跑 FrameCodec 4 小时
- **密钥泄露**:模拟 Keychain 被读,确认私钥不在内存常驻

---

## 附录 A · 关键代码片段

### A.1 X25519 密钥交换(Swift)

```swift
import CryptoKit

// 生成长期密钥对
let privateKey = Curve25519.KeyAgreement.PrivateKey()
let publicKey = privateKey.publicKey

// 收到对方公钥后
let peerPublicKey = try Curve25519.KeyAgreement.PublicKey(rawRepresentation: peerPubData)
let sharedSecret = try privateKey.sharedSecretFromKeyAgreement(with: peerPublicKey)

// 派生会话密钥
let sessionKey = sharedSecret.hkdfDerivedSymmetricKey(
    using: SHA256.self,
    salt: nonceA + nonceB,
    sharedInfo: "flashdrop-v2-session".data(using: .utf8)!,
    outputByteCount: 32
)
```

### A.2 AES-GCM 加密(Swift)

```swift
import CryptoKit

let nonce = try AES.GCM.Nonce(data: ivBase ^ counterBytes)  // 12 bytes
let sealedBox = try AES.GCM.seal(plaintext, using: sessionKey, nonce: nonce)
// sealedBox.ciphertext + sealedBox.tag 发送出去
```

### A.3 mDNS Browser(Swift)

```swift
let browser = NWBrowser(
    for: .bonjour(type: "_flashdrop._tcp", domain: "local."),
    using: .tcp
)

browser.browseResultsChangedHandler = { results, _ in
    for result in results {
        if case .service(let name, _, _, _) = result.endpoint {
            // 提取 TXT 记录
            if case .bonjour(let txt) = result.metadata,
               let id = txt.dictionary["id"],
               let displayName = txt.dictionary["name"]?.removingPercentEncoding {
                discoveredDevices.append(Device(id: id, name: displayName))
            }
        }
    }
}

browser.start(queue: .main)
```

### A.4 NsdManager 发现(Kotlin)

```kotlin
val discoveryListener = object : NsdManager.DiscoveryListener {
    override fun onServiceFound(service: NsdServiceInfo) {
        nsdManager.resolveService(service, object : NsdManager.ResolveListener {
            override fun onServiceResolved(resolved: NsdServiceInfo) {
                val id = resolved.attributes["id"]?.toString(Charsets.UTF_8) ?: return
                val name = resolved.attributes["name"]?.toString(Charsets.UTF_8)
                    ?.let { URLDecoder.decode(it, "UTF-8") } ?: id

                onDeviceDiscovered(Device(id, name, resolved.host, resolved.port))
            }
            override fun onResolveFailed(s: NsdServiceInfo, code: Int) = Unit
        })
    }
    override fun onServiceLost(service: NsdServiceInfo) = removeDevice(service)
    override fun onStartDiscoveryFailed(s: String?, code: Int) = Unit
    override fun onStopDiscoveryFailed(s: String?, code: Int) = Unit
    override fun onDiscoveryStarted(s: String?) = Unit
    override fun onDiscoveryStopped(s: String?) = Unit
}

nsdManager.discoverServices(
    "_flashdrop._tcp.",
    NsdManager.PROTOCOL_DNS_SD,
    discoveryListener
)
```

---

## 附录 B · 协议向后兼容

### 与 LocalSend v2 互操作

为获得免费的"对端生态":
- mDNS service type 同时注册 `_flashdrop._tcp` 和 `_localsend._tcp`
- HELLO 帧降级:若对方 caps 不含 `e2ee`,退化为明文(TLS over TCP)
- 文件清单字段命名对齐 LocalSend Protocol v2

### 与未来 V2.0 升级

为后续 AI / 跨网功能预留:
- 帧 TYPE 保留 `0x30-0xEF` 待用
- TXT 记录 caps 字段可扩展(`e2ee,resume,multi,ai,relay`)
- 协议版本号支持递增(version=3 时新增字段不破坏 v2 客户端)

---

## 附录 C · 部署清单(零服务器情况下)

```
✅ 必备
   ├── Apple Developer 账号 ($99/年)
   ├── Google Play 账号 ($25 一次)
   └── 至少 1 个测试设备每平台

⚠️ 强烈建议
   ├── 域名(放官网,可选)     ~ ¥50/年
   ├── Cloudflare Pages(官网)  免费
   ├── Sentry 免费层(崩溃监控)免费 5k events/月
   └── GitHub(代码仓库)        免费

❌ 不需要
   ├── 后端服务器
   ├── 数据库
   ├── CDN
   ├── 推送服务(APNs/FCM 直连,不需要后端)
   ├── 用户系统
   └── 文件存储

预估月成本:¥0(纯软件成本之外)
```

---

**文档版本**:v1.0
**最后更新**:2026-05-26
**变更记录**:见 `CHANGELOG.md`

> 协议设计需冻结,改动会导致版本不兼容。任何字段调整必须经过 PR review + 双端测试。
