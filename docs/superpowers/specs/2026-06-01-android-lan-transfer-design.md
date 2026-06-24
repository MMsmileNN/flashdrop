# Android 局域网传输设计

## 背景

FlashDrop 当前 Android 工程已有 NSD/mDNS 雷达发现、文件选择、接收文件落盘、WebSocket 客户端等雏形，但发送链路仍以模拟进度为主，接收端缺少应用内本地监听、待处理请求和可续传的真实文件传输协议。

本设计目标是在**不引入中心服务端、不接云中转**的前提下，实现两台 Android 手机在同一局域网内互相发现并传递数据。

## 目标

- 两台 Android 手机在同一 Wi-Fi 下能通过雷达页发现彼此。
- 发送端选择文件后，点击雷达设备发起传输请求。
- 接收端收到请求后先生成一条待处理请求记录，用户点击后可接受或拒绝。
- 接受后开始真实文件传输，接收端保存到 `Downloads/FlashDrop`。
- 大文件按分块传输，连接中断后支持断点续传。
- 支持多文件先打包为 ZIP 后传递。
- 全流程只在局域网内点对点通信，不依赖外部服务。

## 非目标

- 不做云服务器、账号体系、远程中转。
- 不做 WebRTC TURN/STUN。
- 不做端到端加密。
- 不做 LocalSend 协议兼容。
- 不做后台长期保活和系统级前台服务。
- 不做 ZIP 自动解压，接收端默认保存 ZIP 文件。

## 架构

每台 Android App 同时具备两个角色：

- **发现方**：通过 `NsdManager.discoverServices()` 搜索 `_flashdrop._tcp.`。
- **接收方**：在 App 进程内启动本地 `LocalTransferServer`，监听局域网 WebSocket 连接，并通过 NSD 广播端口与能力。

这里的 “server” 仅指手机 App 内部的本地监听器，不是中心服务端。连接只发生在两台局域网设备之间。

```text
发送手机 App
  ├─ RadarScreen 搜索 NSD
  ├─ 连接 ws://接收手机IP:端口/ws
  └─ 分块发送文件

同一局域网

接收手机 App
  ├─ LocalTransferServer 本地监听
  ├─ NSD 广播 _flashdrop._tcp.
  ├─ IncomingRequestStore 记录待处理请求
  └─ FileStorage 写入 Downloads/FlashDrop
```

## NSD 广播

服务类型沿用：

```text
_flashdrop._tcp.
```

TXT 字段：

| 字段 | 示例 | 说明 |
| --- | --- | --- |
| `deviceId` | `ab12cd34` | 本机稳定设备 ID |
| `name` | `Pixel 8` | 显示名 |
| `platform` | `ANDROID` | 平台 |
| `ws` | `ws://0.0.0.0:38127/ws` | 广播模板，发现方解析时替换为真实 host |
| `capabilities` | `lan,websocket,file-transfer,resume,zip` | 能力清单 |

端口由 `LocalTransferServer` 动态分配，启动成功后传给 `LanDiscoveryService.startAdvertising(port)`。

## 传输状态模型

### 请求状态

```kotlin
enum class IncomingRequestStatus {
    PENDING,
    ACCEPTED,
    REJECTED,
    TRANSFERRING,
    PAUSED,
    COMPLETED,
    FAILED,
}
```

### 请求记录

```kotlin
data class IncomingTransferRequest(
    val sessionId: String,
    val peerDeviceId: String,
    val peerName: String,
    val files: List<TransferManifestFile>,
    val totalBytes: Long,
    val packageType: PackageType,
    val status: IncomingRequestStatus,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
)
```

请求记录第一阶段保存在进程内 `StateFlow`，满足前台 MVP。后续可迁移到 Room，让 App 重启后仍能恢复待处理/暂停任务。

## 协议消息

所有控制消息为 JSON 文本，文件内容使用 WebSocket binary frame 或 Base64 兼容消息。MVP 优先使用 binary frame，避免 Base64 放大体积。

### hello

连接建立后双方交换设备信息。

```json
{
  "type": "hello",
  "deviceId": "ab12cd34",
  "name": "Pixel 8",
  "role": "sender"
}
```

### transfer-request

发送端只发送清单，不发送文件内容。接收端收到后创建待处理请求记录。

```json
{
  "type": "transfer-request",
  "sessionId": "tx-1717228800000",
  "peerDeviceId": "ab12cd34",
  "peerName": "Pixel 8",
  "packageType": "raw",
  "files": [
    {
      "fileId": "file-001",
      "name": "demo.mp4",
      "size": 104857600,
      "mime": "video/mp4",
      "checksum": ""
    }
  ]
}
```

`packageType` 可选：

- `raw`：按原文件列表逐个发送。
- `zip`：发送端先生成临时 ZIP，协议清单只包含一个 ZIP 文件。

### transfer-accept

用户在接收页点击接受后发送。

```json
{
  "type": "transfer-accept",
  "sessionId": "tx-1717228800000",
  "accepted": true
}
```

拒绝时：

```json
{
  "type": "transfer-accept",
  "sessionId": "tx-1717228800000",
  "accepted": false,
  "reason": "user-rejected"
}
```

### file-start

发送文件前声明本次从哪个 offset 开始。

```json
{
  "type": "file-start",
  "sessionId": "tx-1717228800000",
  "fileId": "file-001",
  "offset": 0,
  "chunkSize": 262144
}
```

### file-chunk-meta

binary frame 前发送元数据，接收端据此把下一帧写入对应文件偏移。

```json
{
  "type": "file-chunk-meta",
  "sessionId": "tx-1717228800000",
  "fileId": "file-001",
  "offset": 524288,
  "size": 262144
}
```

### file-progress

接收端定期回传已写入 offset，用于 UI 和续传状态同步。

```json
{
  "type": "file-progress",
  "sessionId": "tx-1717228800000",
  "fileId": "file-001",
  "receivedBytes": 786432
}
```

### file-complete

单文件完成。

```json
{
  "type": "file-complete",
  "sessionId": "tx-1717228800000",
  "fileId": "file-001",
  "size": 104857600
}
```

### resume-query

发送端重连后查询续传点。

```json
{
  "type": "resume-query",
  "sessionId": "tx-1717228800000",
  "files": ["file-001"]
}
```

### resume-state

接收端返回每个文件已落盘字节数。

```json
{
  "type": "resume-state",
  "sessionId": "tx-1717228800000",
  "files": [
    {
      "fileId": "file-001",
      "receivedBytes": 52428800
    }
  ]
}
```

## 断点续传

接收端写入策略：

- 文件传输中写入 `Downloads/FlashDrop/.partial/<sessionId>/<fileId>.part`。
- 每次收到 chunk 后按 offset 写入，更新进程内进度。
- 单文件完成后重命名为最终文件名。
- 会话完成后清理 `.partial/<sessionId>`。

续传策略：

- 连接断开时，请求状态改为 `PAUSED`。
- 发送端再次连接同一设备后，携带相同 `sessionId` 发起 `resume-query`。
- 接收端按 `.part` 文件长度返回 `receivedBytes`。
- 发送端从 `receivedBytes` 开始继续发送。

MVP 阶段只保证 App 进程存活期间的续传。若要跨 App 重启续传，需要把请求记录和 partial 文件索引持久化到 Room。

## ZIP 打包传递

发送端新增“压缩后发送”开关：

- 关闭：按原文件列表传输。
- 开启：先在缓存目录生成 `FlashDrop-<timestamp>.zip`，再将 ZIP 作为单文件传输。

实现约束：

- 使用 JDK `ZipOutputStream`，不新增第三方依赖。
- ZIP 生成放在 `Dispatchers.IO`。
- 生成过程展示为 `PREPARING` 阶段。
- 生成失败时不开始网络传输。
- 接收端默认保存 ZIP，不自动解压。

## UI 流程

### 发送端

1. 用户选择文件。
2. 可选择是否“压缩后发送”。
3. 进入雷达页。
4. 选择设备。
5. 建立 WebSocket 连接。
6. 发送 `transfer-request`。
7. 等待对方接受。
8. 对方接受后进入分块传输。
9. 完成后展示结果。

### 接收端

1. App 启动本地监听并广播。
2. 收到 `transfer-request`。
3. 创建待处理请求记录。
4. 接收页展示请求卡片。
5. 用户点击请求后接受或拒绝。
6. 接受后进入接收进度页。
7. 完成后展示保存文件。

## 代码边界

建议新增：

- `data/transfer/LocalTransferServer.kt`
- `data/transfer/TransferProtocol.kt`
- `data/transfer/IncomingRequestStore.kt`
- `data/transfer/ResumableFileWriter.kt`
- `data/transfer/ZipPackageBuilder.kt`
- `data/transfer/LanTransferClient.kt`

建议修改：

- `FlashDropApp.kt`：启动本地传输服务，再启动 NSD 广播。
- `LanDiscoveryService.kt`：广播真实端口和能力，解析 `capabilities`。
- `NearbyDeviceRepository.kt`：不再用 mock fallback 覆盖真实空列表。
- `RadarViewModel.kt` / `RadarScreen.kt`：保持发现流程，补充空态和能力判断。
- `TransferViewModel.kt`：拆分发送/接收状态，替换模拟传输。
- `ReceiveViewModel.kt` / `ReceiveScreen.kt`：展示待处理请求，支持接受/拒绝。
- `PickerScreen.kt` / `PickerViewModel.kt`：增加 ZIP 发送开关。

## 错误处理

- 权限不足：雷达页展示权限错误，不使用 mock 设备伪装成功。
- NSD 发现失败：展示“未发现设备”，允许重新扫描。
- 对方拒绝：发送端展示拒绝原因。
- 网络断开：双方状态进入 `PAUSED`，保留续传入口。
- ZIP 生成失败：发送端停留在发送前，展示错误。
- 磁盘不足：接收端拒绝或中断，发送端展示失败。

## 测试策略

单元测试：

- `TransferProtocol` JSON 解析和序列化。
- `ResumableFileWriter` offset 写入、重命名、续传点读取。
- `ZipPackageBuilder` 生成 ZIP，并验证条目数量和文件名。

集成验证：

- 同一 Wi-Fi 两台 Android 真机互相发现。
- A 发送小文件给 B。
- A 发送多个文件，开启 ZIP，B 收到 ZIP。
- 大文件传输中断后重连后续传。
- B 收到请求但未接受时，A 不发送文件内容。
- B 拒绝请求时，A 进入失败/拒绝状态。

## 实施顺序

1. 定义协议模型和请求状态模型。
2. 实现本地 WebSocket 监听器并接入 NSD 广播。
3. 接收端实现待处理请求记录和接受/拒绝。
4. 发送端实现真实文件读取与分块发送。
5. 接收端实现流式写入和完成重命名。
6. 实现断点续传查询和继续发送。
7. 实现 ZIP 打包开关与临时 ZIP 传输。
8. 清理 mock fallback，补充错误态。
9. 编译与真机验证。
