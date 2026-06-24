# FlashDrop V1.0 (Android + Web) · 开发方案

> 跳过 iOS,先打通 **Android 原生 App ↔ 浏览器**两端的零服务器文件传输。8 周交付可上线版本。

**配套文档**
- `ARCHITECTURE_V1.md` — 整体协议与零服务器架构
- `ROADMAP.md` — 版本路线
- `DESIGN_SYSTEM.md` / `tokens.json` — UI 规范
- `app-v1.html` — V1.0 UI 画廊

---

## 目录

1. [为什么先做 Android + Web](#1-为什么先做-android--web)
2. [总体架构](#2-总体架构)
3. [关键技术决策](#3-关键技术决策)
4. [Android 端方案](#4-android-端方案)
5. [Web 端方案](#5-web-端方案)
6. [信令与传输协议](#6-信令与传输协议)
7. [核心数据流时序](#7-核心数据流时序)
8. [项目结构](#8-项目结构)
9. [开发排期 · 8 周](#9-开发排期--8-周)
10. [团队配置](#10-团队配置)
11. [测试方案](#11-测试方案)
12. [风险与降级](#12-风险与降级)
13. [部署与发布](#13-部署与发布)
14. [附录 · 关键代码](#14-附录--关键代码)

---

## 1. 为什么先做 Android + Web

### 1.1 决策依据

| 维度 | Android + Web | iOS 先做 |
|------|:-------------:|:--------:|
| 启动成本 | 低($25 Google Play + 0 Web) | 高($99 Apple Developer + 等审 7-14 天) |
| 用户覆盖 | **Android 7 亿 + 任意浏览器 = 几乎全民** | iOS 仅 1 亿(国内) |
| API 限制 | Android NSD / Socket / Background 自由 | iOS Local Network 弹窗 + 后台限制 |
| 调试效率 | Chrome DevTools + adb 直连 | 必须真机 + Xcode |
| 网页病毒性 | 链接一发就能用,零安装 | 必须装 App |
| 跨平台传输 | Android ↔ 任意 PC/Mac/Linux 浏览器 | iOS ↔ iOS(局限大) |
| MVP 速度 | **6-8 周** | 10-12 周 |

### 1.2 战略价值

- **Web 端 = 零安装的接收方**:对方不需要装 App,扫码点链接即用
- **Web 端 = 跨平台无差别**:macOS / Windows / Linux 任何带浏览器的设备都能用
- **Android 端 = 主要发送方**:有完整文件系统访问 + 后台能力
- **市场卡位**:抢在"AirDrop 不跨 Android"的痛点上立住,iOS 用户用 Web 收件,反向输入 iOS 市场

### 1.3 V1 必做 / 不做

| 必做 ✅ | 不做 ❌(留 V1.1+) |
|---------|--------------------|
| Android ↔ Android(局域网原生) | iOS 端 |
| Android → Web 浏览器 | 跨网传输(只支持同 Wi-Fi) |
| Web 浏览器 → Android | NAT 穿透 / TURN |
| 编辑设备名 | 推送通知 |
| 发送/接收历史 | 端到端加密(V1 用 WebRTC 自带的 DTLS) |
| 多文件并发 + 进度 | 工具箱 / 压缩 |
| 断点续传 | Web 端历史持久化(跨刷新)|

---

## 2. 总体架构

### 2.1 角色定位

```
                ┌─────────────────────────────────────┐
                │    Wi-Fi LAN (192.168.x.x)          │
                │                                     │
   ┌────────────┴────────────┐         ┌──────────────┴───────┐
   │                         │         │                      │
   │  ANDROID DEVICE         │         │  PEER (Android / PC) │
   │  ─────────────────       │         │  ───────────────     │
   │                         │         │                      │
   │  ┌───────────────────┐  │         │  ┌────────────────┐  │
   │  │  Native App       │  │         │  │  浏览器 / App   │  │
   │  │  (Kotlin+Compose) │  │         │  │                │  │
   │  └────────┬──────────┘  │         │  └────────┬───────┘  │
   │           │             │         │           │          │
   │  ┌────────┴──────────┐  │         │           │          │
   │  │  Embedded HTTP    │  │ ←─URL──→│           │          │
   │  │  Server (Ktor)    │  │         │           │          │
   │  │  ─────────────    │  │         │           │          │
   │  │  / : Web bundle    │  │         │           │          │
   │  │  /ws: WebRTC sig  │  │  ←WS──→│           │          │
   │  └───────────────────┘  │         │           │          │
   │  ┌───────────────────┐  │         │  ┌────────┴───────┐  │
   │  │  WebRTC Peer      │  │ ←─DTLS─→│  WebRTC Peer   │  │
   │  │  (libwebrtc)      │  │ over UDP│  │  (浏览器原生) │  │
   │  │  DataChannel      │  │         │  │  DataChannel  │  │
   │  └───────────────────┘  │         │  └────────────────┘  │
   │  ┌───────────────────┐  │         │                      │
   │  │  mDNS Discovery   │  │         │  (浏览器没有 mDNS)   │
   │  │  (Android only)   │  │         │   ↑ 需手动连接       │
   │  └───────────────────┘  │         │                      │
   │  ┌───────────────────┐  │         │                      │
   │  │  SQLite + Files   │  │         │                      │
   │  └───────────────────┘  │         │                      │
   └─────────────────────────┘         └──────────────────────┘
```

### 2.2 三种连接模式

| 模式 | 发起方 | 接收方 | 通道 |
|------|--------|--------|------|
| **A · A2A** | Android | Android | mDNS 发现 + WebRTC LAN |
| **A · A2W** | Android | Web 浏览器 | 二维码 URL + WebRTC |
| **A · W2A** | Web 浏览器 | Android | 二维码 URL + WebRTC |

> **不支持 W2W**(浏览器到浏览器),因为浏览器无法做 HTTP 服务器。V2.0 可考虑加云信令服务。

### 2.3 自托管 Web 端的精髓

**Android App 内置 Web 客户端的 HTML+JS 资源包**(打包在 `assets/web/`)。

启动 App 时,Ktor 嵌入式服务器自动:
1. 监听 LAN IP 上的 8080 端口
2. 服务 `/` 返回 Web 客户端 HTML
3. 服务 `/ws` 提供 WebRTC 信令

**优势**:
- 无需任何外部服务器
- 内网快速加载(< 100ms)
- App 升级即更新 Web 端
- 离线可用

---

## 3. 关键技术决策

### 3.1 技术栈

| 端 | 语言 | 框架 | 关键库 |
|----|------|------|--------|
| **Android** | Kotlin 1.9 | Jetpack Compose | `Ktor Server`, `Room`, `Tink`, `webrtc-android` |
| **Web** | TypeScript 5 | 原生 Web Components(或 Lit) | `simple-peer` 或 原生 RTCPeerConnection,`tweetnacl-js` |

### 3.2 关键决策

| 决策点 | 选择 | 备选 | 理由 |
|--------|------|------|------|
| Web 框架 | **Vanilla TS + Web Components** | React / Vue | 包体小(< 30 KB),无依赖,部署灵活 |
| WebRTC 库(Android) | **Google webrtc-android(预编译)** | libdatachannel | 维护好,体积约 5 MB |
| WebRTC 库(Web) | **原生浏览器 API** | simple-peer 封装 | 现代浏览器全支持,无需依赖 |
| 信令通道 | **WebSocket(同一 Ktor 服务器)** | 二维码携带 SDP | WS 体验更好,QR 仅作为入口 |
| 加密 | **WebRTC 自带 DTLS-SRTP** | 应用层 AES-GCM | DTLS 已强制,无需重复;V2 可加 |
| 文件分片 | **应用层 16 KB/块** | 让 WebRTC 自处理 | DataChannel 单帧上限 ≤ 256KB,16KB 兼容性好 |
| 历史持久化 | **Android: Room / Web: 不持久** | Web 用 IndexedDB | V1 Web 不存历史,纯瞬时 |

### 3.3 不用什么(明确否定)

| 不用 | 原因 |
|------|------|
| Firebase / Supabase | 违反零服务器原则 |
| STUN / TURN 服务器 | 同 LAN 不需要,V1 不做跨网 |
| Socket.IO | WebSocket 已足够,无需额外抽象 |
| Flutter | Native + Web 单独实现更可控 |
| React Native | 增加包体且 WebRTC 集成复杂 |
| 自建签名服务器 | 完全本地 |

---

## 4. Android 端方案

### 4.1 模块划分

```
flashdrop-android/
├── app/                          应用层
│   └── ui/                       Compose UI
├── domain/                       业务逻辑
│   ├── identity/                 设备 ID / 名称
│   ├── transfer/                 传输状态机
│   ├── discovery/                设备发现
│   └── history/                  历史记录
├── data/                         数据层
│   ├── database/                 Room
│   ├── repository/               仓储
│   └── preferences/              DataStore
├── infrastructure/               基础设施
│   ├── network/
│   │   ├── HttpServer.kt         Ktor 嵌入式服务器
│   │   ├── MdnsBroadcaster.kt    mDNS 注册
│   │   ├── MdnsDiscovery.kt      mDNS 发现
│   │   ├── SignalingChannel.kt   WebSocket 信令
│   │   └── WebRtcSession.kt      WebRTC 会话管理
│   ├── crypto/
│   │   └── DeviceKeyStore.kt     EncryptedSharedPreferences
│   └── storage/
│       └── FileWriter.kt
├── designsystem/                 设计系统
│   ├── tokens/                   color/spacing/type
│   ├── components/               Button/Card/etc
│   └── theme/                    Compose Theme
└── assets/
    └── web/                      Web 客户端打包资源
        ├── index.html
        ├── app.js
        ├── style.css
        └── manifest.json
```

### 4.2 关键组件

#### 4.2.1 嵌入式 HTTP / WebSocket 服务器

使用 **Ktor Server**(`embeddedServer`),启动 App 时:

```kotlin
// HttpServer.kt 简化示例
class HttpServer(private val context: Context) {
    private var server: NettyApplicationEngine? = null

    fun start(): Int {
        val port = findFreePort(8080..8090)
        server = embeddedServer(Netty, port = port, host = "0.0.0.0") {
            install(WebSockets)
            install(CallLogging)

            routing {
                // 静态资源:Web 客户端
                static("/") {
                    resources("web")
                    defaultResource("web/index.html")
                }

                // WebSocket 信令
                webSocket("/ws") {
                    SignalingChannel.handleConnection(this)
                }

                // 健康检查 + 设备信息
                get("/api/device") {
                    call.respond(DeviceInfo.current)
                }
            }
        }.start(wait = false)
        return port
    }
}
```

**端口策略**:
- 默认 8080,占用则 8081...8090 递增
- 启动后通过 `WifiManager` 获取 LAN IP
- 拼装 URL: `http://192.168.1.100:8080`

#### 4.2.2 mDNS 服务注册(用于 Android ↔ Android)

```kotlin
class MdnsBroadcaster(
    private val nsdManager: NsdManager,
    private val port: Int,
    private val deviceId: String,
    private val displayName: String
) {
    fun start() {
        val serviceInfo = NsdServiceInfo().apply {
            serviceName = "fd-${deviceId.take(8)}"
            serviceType = "_flashdrop._tcp."
            this.port = port
            setAttribute("v", "1")
            setAttribute("id", deviceId)
            setAttribute("name", URLEncoder.encode(displayName, "UTF-8"))
            setAttribute("model", Build.MODEL)
            setAttribute("os", "android${Build.VERSION.SDK_INT}")
            setAttribute("caps", "webrtc,resume,multi")
        }

        nsdManager.registerService(
            serviceInfo,
            NsdManager.PROTOCOL_DNS_SD,
            registrationListener
        )
    }

    fun updateName(newName: String) {
        // NsdManager 不支持原地更新,需重新注册
        stop()
        displayName = newName
        start()
    }
}
```

#### 4.2.3 WebRTC 会话管理

```kotlin
class WebRtcSession(private val sessionId: String) {
    private val peerConnectionFactory: PeerConnectionFactory by lazy {
        PeerConnectionFactory.builder()
            .setOptions(PeerConnectionFactory.Options())
            .createPeerConnectionFactory()
    }

    private var peerConnection: PeerConnection? = null
    private var dataChannel: DataChannel? = null

    fun createOffer(callback: (SessionDescription) -> Unit) {
        // 配置 ICE servers — LAN 内不需要,留空数组
        val rtcConfig = PeerConnection.RTCConfiguration(emptyList())
        peerConnection = peerConnectionFactory.createPeerConnection(rtcConfig, observer)

        val dcInit = DataChannel.Init().apply {
            ordered = true
            maxRetransmits = -1  // 可靠传输
        }
        dataChannel = peerConnection?.createDataChannel("flashdrop", dcInit)
        dataChannel?.registerObserver(dataChannelObserver)

        peerConnection?.createOffer(object : SdpObserver {
            override fun onCreateSuccess(sdp: SessionDescription) {
                peerConnection?.setLocalDescription(this, sdp)
                callback(sdp)
            }
            override fun onSetSuccess() {}
            override fun onCreateFailure(s: String?) {}
            override fun onSetFailure(s: String?) {}
        }, MediaConstraints())
    }

    fun receiveAnswer(answer: SessionDescription) {
        peerConnection?.setRemoteDescription(emptySdpObserver, answer)
    }

    fun sendFile(file: File, onProgress: (Float) -> Unit) {
        // 分块发送,见 § 6
    }
}
```

#### 4.2.4 设备发现 Repository

```kotlin
class DiscoveryRepository(
    private val mdnsDiscovery: MdnsDiscovery
) {
    val devices: StateFlow<List<Device>> = mdnsDiscovery.discoveredDevices

    fun startDiscovery() = mdnsDiscovery.start()
    fun stopDiscovery() = mdnsDiscovery.stop()
}
```

### 4.3 Compose UI 实现要点

按 `app-v1.html` 17 屏 1:1 实现,关键映射:

| 设计屏 | Compose 文件 |
|--------|--------------|
| V1-01 Splash | `splash/SplashScreen.kt` |
| V1-02 Onboarding | `onboarding/OnboardingScreen.kt` |
| V1-03 Permissions | `permissions/PermissionScreen.kt` |
| V1-04 Home | `home/HomeScreen.kt` |
| V1-05 Picker | `picker/PickerScreen.kt` |
| V1-06 Radar | `discovery/RadarScreen.kt` |
| V1-07 Transfer | `transfer/TransferScreen.kt` |
| V1-08 Done | `transfer/DoneScreen.kt` |
| V1-09 Receive Standby | `receive/StandbyScreen.kt` |
| V1-10 Incoming Request | `receive/IncomingRequestSheet.kt` |
| V1-11 History | `history/HistoryScreen.kt` |
| V1-12 History Detail | `history/HistoryDetailScreen.kt` |
| V1-13 Settings | `settings/SettingsScreen.kt` |
| V1-14 Edit Device Name | `settings/EditDeviceNameScreen.kt` |
| V1-15~17 States | `state/StateScreens.kt` |

### 4.4 关键设计实现要点

#### 编辑设备名 → mDNS TXT 实时更新

```kotlin
// EditDeviceNameViewModel.kt
fun save(newName: String) = viewModelScope.launch {
    if (newName.length !in 2..20) {
        _error.value = "Name must be 2-20 characters"
        return@launch
    }
    deviceRepository.updateName(newName)
    mdnsBroadcaster.updateName(newName)  // 触发重新注册
    _saved.value = true
}
```

#### Radar 实时刷新

```kotlin
@Composable
fun RadarScreen(viewModel: RadarViewModel = hiltViewModel()) {
    val devices by viewModel.devices.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.startDiscovery()
    }
    DisposableEffect(Unit) {
        onDispose { viewModel.stopDiscovery() }
    }

    // ... 绘制雷达 + 设备 Pin
}
```

### 4.5 权限清单

```xml
<!-- AndroidManifest.xml -->
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESS_WIFI_STATE" />
<uses-permission android:name="android.permission.CHANGE_WIFI_MULTICAST_STATE" />
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />

<!-- Android 12+ 蓝牙 -->
<uses-permission android:name="android.permission.BLUETOOTH_SCAN" />
<uses-permission android:name="android.permission.BLUETOOTH_CONNECT" />
<uses-permission android:name="android.permission.BLUETOOTH_ADVERTISE" />

<!-- 文件访问(Scoped Storage) -->
<uses-permission android:name="android.permission.READ_MEDIA_IMAGES"
                 android:minSdkVersion="33" />
<uses-permission android:name="android.permission.READ_MEDIA_VIDEO"
                 android:minSdkVersion="33" />
<uses-permission android:name="android.permission.READ_MEDIA_AUDIO"
                 android:minSdkVersion="33" />
<uses-permission android:name="android.permission.READ_EXTERNAL_STORAGE"
                 android:maxSdkVersion="32" />

<!-- 相机(扫码用,V1.1 加 QR 时启用) -->
<uses-permission android:name="android.permission.CAMERA" />
```

---

## 5. Web 端方案

### 5.1 文件结构

```
web/
├── index.html                       入口
├── app.js                           主程序(~25 KB)
├── style.css                        样式(~15 KB,来自 design system)
├── modules/
│   ├── webrtc.js                    WebRTC 抽象
│   ├── signaling.js                 WebSocket 客户端
│   ├── transfer.js                  传输逻辑
│   ├── ui.js                        UI 渲染
│   └── crypto.js                    加密(预留 V1.1)
├── assets/
│   ├── logo.svg
│   └── fonts/                       子集化字体
└── manifest.json                    PWA 配置
```

**总包体目标**:< 80 KB(gzipped)

### 5.2 关键模块

#### 5.2.1 WebRTC 抽象

```typescript
// modules/webrtc.ts
export class FlashDropPeer {
  private pc: RTCPeerConnection;
  private dataChannel: RTCDataChannel | null = null;
  private isInitiator: boolean;

  constructor(isInitiator: boolean = false) {
    this.isInitiator = isInitiator;
    // LAN 模式:不需要 ICE servers
    this.pc = new RTCPeerConnection({ iceServers: [] });

    if (isInitiator) {
      this.dataChannel = this.pc.createDataChannel('flashdrop', {
        ordered: true,
        // maxRetransmits: null = 可靠传输
      });
      this.setupDataChannel(this.dataChannel);
    } else {
      this.pc.ondatachannel = (event) => {
        this.dataChannel = event.channel;
        this.setupDataChannel(this.dataChannel);
      };
    }
  }

  async createOffer(): Promise<RTCSessionDescriptionInit> {
    const offer = await this.pc.createOffer();
    await this.pc.setLocalDescription(offer);
    // 等待 ICE 候选完成
    await this.waitForIceComplete();
    return this.pc.localDescription!;
  }

  async acceptOffer(offer: RTCSessionDescriptionInit): Promise<RTCSessionDescriptionInit> {
    await this.pc.setRemoteDescription(offer);
    const answer = await this.pc.createAnswer();
    await this.pc.setLocalDescription(answer);
    await this.waitForIceComplete();
    return this.pc.localDescription!;
  }

  async acceptAnswer(answer: RTCSessionDescriptionInit): Promise<void> {
    await this.pc.setRemoteDescription(answer);
  }

  send(data: ArrayBuffer | string): void {
    this.dataChannel?.send(data as any);
  }

  onMessage(handler: (data: ArrayBuffer | string) => void): void {
    if (this.dataChannel) {
      this.dataChannel.onmessage = (event) => handler(event.data);
    }
  }

  private waitForIceComplete(): Promise<void> {
    return new Promise(resolve => {
      if (this.pc.iceGatheringState === 'complete') {
        resolve();
        return;
      }
      const handler = () => {
        if (this.pc.iceGatheringState === 'complete') {
          this.pc.removeEventListener('icegatheringstatechange', handler);
          resolve();
        }
      };
      this.pc.addEventListener('icegatheringstatechange', handler);
    });
  }

  private setupDataChannel(dc: RTCDataChannel): void {
    dc.binaryType = 'arraybuffer';
    dc.bufferedAmountLowThreshold = 64 * 1024;
  }
}
```

#### 5.2.2 信令客户端

```typescript
// modules/signaling.ts
export class SignalingClient {
  private ws: WebSocket;
  private handlers = new Map<string, (msg: any) => void>();

  constructor(wsUrl: string) {
    this.ws = new WebSocket(wsUrl);
    this.ws.onmessage = (event) => {
      const msg = JSON.parse(event.data);
      this.handlers.get(msg.type)?.(msg);
    };
  }

  on(type: string, handler: (msg: any) => void): void {
    this.handlers.set(type, handler);
  }

  send(type: string, payload: any): void {
    this.ws.send(JSON.stringify({ type, ...payload }));
  }

  async waitOpen(): Promise<void> {
    if (this.ws.readyState === WebSocket.OPEN) return;
    return new Promise(resolve => {
      this.ws.onopen = () => resolve();
    });
  }
}
```

#### 5.2.3 文件传输

```typescript
// modules/transfer.ts
const CHUNK_SIZE = 16 * 1024;  // 16 KB

export async function sendFile(
  peer: FlashDropPeer,
  file: File,
  onProgress: (sent: number, total: number) => void
): Promise<void> {
  // 发送元数据
  peer.send(JSON.stringify({
    type: 'file-begin',
    name: file.name,
    size: file.size,
    mime: file.type,
  }));

  // 分块发送
  let offset = 0;
  while (offset < file.size) {
    const chunk = await file.slice(offset, offset + CHUNK_SIZE).arrayBuffer();
    peer.send(chunk);
    offset += chunk.byteLength;
    onProgress(offset, file.size);

    // 流控:bufferedAmount > 1MB 时等待
    while (peer.bufferedAmount > 1024 * 1024) {
      await new Promise(r => setTimeout(r, 10));
    }
  }

  peer.send(JSON.stringify({ type: 'file-end' }));
}

export class FileReceiver {
  private currentFile: { meta: any; chunks: ArrayBuffer[] } | null = null;
  private files: File[] = [];

  onMessage(data: ArrayBuffer | string): void {
    if (typeof data === 'string') {
      const msg = JSON.parse(data);
      if (msg.type === 'file-begin') {
        this.currentFile = { meta: msg, chunks: [] };
      } else if (msg.type === 'file-end') {
        if (this.currentFile) {
          const blob = new Blob(this.currentFile.chunks, {
            type: this.currentFile.meta.mime || 'application/octet-stream'
          });
          this.triggerDownload(blob, this.currentFile.meta.name);
          this.currentFile = null;
        }
      }
    } else {
      // Binary chunk
      this.currentFile?.chunks.push(data);
    }
  }

  private triggerDownload(blob: Blob, filename: string): void {
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    a.click();
    setTimeout(() => URL.revokeObjectURL(url), 100);
  }
}
```

### 5.3 Web UI 简化版

只实现 4 屏(对应 Android 端的核心流):

1. **Connect**:输入连接码 / 等待自动配对
2. **Send**:拖拽文件区 + 发送按钮
3. **Receive**:正在等待 / 接收进度
4. **Done**:完成提示 + 自动下载

```html
<!-- index.html 骨架 -->
<!DOCTYPE html>
<html>
<head>
  <meta charset="utf-8">
  <meta name="viewport" content="width=device-width, initial-scale=1">
  <title>FlashDrop · Web</title>
  <link rel="stylesheet" href="style.css">
  <link rel="manifest" href="manifest.json">
</head>
<body class="theme-dark">

  <header class="top-bar">
    <div class="logo">FlashDrop</div>
    <div class="conn-status" id="connStatus">●  Connecting...</div>
  </header>

  <main class="stage">
    <!-- Connect view -->
    <section id="connectView" class="view active">
      <div class="connect-card">
        <div class="device-icon"></div>
        <h2>Connecting to <em id="peerName">Android</em></h2>
        <p class="hint">Make sure both devices are on the same Wi-Fi.</p>
      </div>
    </section>

    <!-- Send view -->
    <section id="sendView" class="view">
      <div class="drop-zone" id="dropZone">
        <div class="dz-icon">↑</div>
        <h3>Drop files <em>here</em></h3>
        <p>or click to choose</p>
        <input type="file" id="fileInput" multiple hidden>
      </div>
      <div class="file-queue" id="fileQueue"></div>
      <button id="sendBtn" class="primary" disabled>Send →</button>
    </section>

    <!-- Receive / Transfer view -->
    <section id="transferView" class="view">
      <div class="tx-summary">
        <div class="tx-pct" id="txPct">0%</div>
        <div class="tx-rate" id="txRate">↑ — MB/s</div>
      </div>
      <ul class="tx-files" id="txFiles"></ul>
    </section>

    <!-- Done view -->
    <section id="doneView" class="view">
      <div class="done-circle">✓</div>
      <h2>Delivered.</h2>
      <p class="done-stats" id="doneStats"></p>
      <button class="primary" onclick="reset()">Send more</button>
    </section>
  </main>

  <script type="module" src="app.js"></script>
</body>
</html>
```

### 5.4 复用设计系统

Web 端 `style.css` 直接复用 `tokens.json` 派生:

```css
:root {
  --bg: #0A0B11;
  --surface: #11131C;
  --ink: #F2F4FA;
  --ink-mute: #9098AE;
  --brand: #4F7CFF;
  --signal: #00F5A0;

  --display: 'Instrument Serif', serif;
  --sans: -apple-system, BlinkMacSystemFont, 'Inter', sans-serif;
  --mono: ui-monospace, monospace;
}
/* ... 其余 token 直接抄 tokens.json */
```

**注意**:Web 端可以不引入 Google Fonts(节省请求),改用系统字体降级到 `serif` / `sans-serif`。

---

## 6. 信令与传输协议

### 6.1 整体流程

```
[Web 浏览器]                    [Android App]
     │                                │
     │  ① 扫码获得 URL              │
     │  http://192.168.1.100:8080  │
     │                                │
     │  ② GET /                     │
     │  ──────────────────────────→  │
     │                                │  返回 web bundle
     │  ←──────────────────────────  │
     │                                │
     │  ③ WebSocket /ws connect     │
     │  ──────────────────────────→  │
     │                                │
     │  ④ JSON: {type:"hello", id, name} │
     │  ──────────────────────────→  │
     │                                │
     │                                │  确认连接 → UI 弹通知
     │  ⑤ User clicks "Send Files" │
     │                                │
     │  ⑥ peer.createOffer()        │
     │  ──────────────────────────→  │
     │      {type:"offer", sdp}    │
     │                                │
     │                                │  peer.acceptOffer(sdp)
     │                                │  → answer
     │  ←──────────────────────────  │
     │      {type:"answer", sdp}    │
     │                                │
     │  ⑦ ICE candidates (双向)     │
     │  ←─────────────────────────→  │
     │                                │
     │  ⑧ DataChannel OPEN ✓        │
     │                                │
     │  ⑨ File transfer over WebRTC│
     │  ──────────────────────────→  │
     │      ──── binary chunks ───   │
     │                                │
     │  ⑩ Both close after done    │
```

### 6.2 信令消息(WebSocket)

WebSocket 端点:`ws://<android-ip>:<port>/ws`

| 消息类型 | 方向 | Payload |
|----------|------|---------|
| `hello` | 双向 | `{deviceId, name, role, version}` |
| `offer` | Initiator → | `{sdp}` |
| `answer` | Responder → | `{sdp}` |
| `ice-candidate` | 双向 | `{candidate, sdpMid, sdpMLineIndex}` |
| `transfer-request` | Sender → | `{files: [{name, size, mime}], totalSize}` |
| `transfer-accept` | Receiver → | `{accept: true/false}` |
| `bye` | 双向 | `{reason}` |

### 6.3 DataChannel 消息(WebRTC)

数据通道上的消息混合了 **JSON 控制帧** 和 **二进制数据帧**:

```
┌─ JSON 控制帧 ─────────────────────────────┐
│  {type:"file-begin", name:"a.pdf",       │
│   size:12345, mime:"application/pdf",    │
│   md5:"d41d8cd9..."}                     │
└──────────────────────────────────────────┘

┌─ 二进制数据帧(原始 ArrayBuffer)─────────┐
│  [16 KB chunk] [16 KB chunk] ...          │
└──────────────────────────────────────────┘

┌─ JSON 控制帧 ─────────────────────────────┐
│  {type:"file-end", file_id:"a.pdf"}      │
└──────────────────────────────────────────┘
```

接收方按"控制帧 → 收 N 块二进制 → 控制帧"的模式 reassemble。

### 6.4 流量控制

WebRTC DataChannel 有 `bufferedAmount` 属性:
- 发送时检查 `if (bufferedAmount > 16 MB) await wait`
- 监听 `bufferedamountlow` 事件继续

防止内存堆积导致 Web 端崩溃。

### 6.5 加密说明(V1.0)

V1.0 **直接使用 WebRTC 内置的 DTLS-SRTP**:
- DataChannel 强制加密(浏览器规范)
- 密钥交换由 DTLS 处理
- 应用层无需额外加密

**V1.1 增强**(可选):
- 应用层再加一层 X25519 + AES-GCM(防止 ICE 中间人)
- 或加 TOFU 公钥指纹验证

### 6.6 协议兼容 LocalSend

Android 端可以同时:
- 注册 `_flashdrop._tcp` 给 V1 用户
- 注册 `_localsend._tcp` 给 LocalSend 用户(走原始 HTTP 协议,不是 WebRTC)

这样 LocalSend 用户能给我们发文件,扩大生态。

---

## 7. 核心数据流时序

### 7.1 场景 A:Android → Web 浏览器发文件

```
Android                                Web (浏览器)
─────                                  ───────────

① 用户打开 App,启动 Ktor 服务
   (HTTP server @ 192.168.1.100:8080)

② 用户点 "Send Files"
   选择文件 (5 张图)

③ 显示 QR 码:
   Content: "http://192.168.1.100:8080/?session=abc123"

                                       ① 用户拿手机扫 QR
                                          → 浏览器打开 URL

                                       ② Web 加载 / 路径
                                          下载 index.html + app.js (~80KB)
                                          ←─────────────────────

                                       ③ JS 连接 ws://...:8080/ws
                                          ←─────────────────────

                                       ④ 发 hello 帧
                                          ─────────────────────→
                                          {id:"web-tmp-xx",
                                           name:"Chrome on MacBook"}

⑤ Android 收到 hello
   UI 显示"小李的 MacBook"已连接

⑥ Android 主动 createOffer
   通过 WS 发给 Web

   ─────────────────────→
   {type:"offer", sdp:"..."}

                                       ⑦ Web 收到 offer
                                          peer.acceptOffer → answer

                                       ⑧ Web 回 answer
                                          ←─────────────────────
                                          {type:"answer", sdp:"..."}

⑨ Android 收到 answer
   ICE candidate 交换 (自动)

                                       ⑩ Web 收到 ICE
                                          DataChannel OPEN ✓

⑪ Android 发 transfer-request (via WS)
   ─────────────────────→
   {files: [{name:"a.jpg", size:5MB}, ...]}

                                       ⑫ Web 显示 IncomingRequest UI
                                          用户点 Accept

                                       ⑬ Web 回 transfer-accept
                                          ─────────────────────→
                                          {accept: true}

⑭ Android 开始通过 DataChannel
   发送文件 (二进制流)
   ═════════════════════→ (走 WebRTC,不走 WS)

                                       ⑮ Web 实时收 chunks
                                          UI 显示进度
                                          每文件完成后 trigger download

⑯ 所有完成
   Android UI 显示 Done
                                       ⑰ Web 显示 Done
                                          5 files saved

⑱ 双方写入 History (Android)
   或临时显示 (Web,V1 不持久化)
```

### 7.2 场景 B:Web 浏览器 → Android 发文件

```
Web (浏览器)                          Android
───────────                          ─────

① 用户扫 QR 或输入 IP
   浏览器打开 http://192.168.1.100:8080

② Web 连接 WS,发 hello
   ─────────────────────→

                                       ③ Android 显示"网页已连接"
                                          UI 提示"可接收/可发送"

④ 用户拖文件到 Web 拖拽区
   Web JS 启动 createOffer
   ─────────────────────→
   {type:"offer", sdp}

                                       ⑤ Android 接收 offer
                                          acceptOffer → answer
   ←─────────────────────
   {type:"answer", sdp}

⑥ ICE / DataChannel OPEN

⑦ Web 发 transfer-request
   ─────────────────────→
   {files: [...]}

                                       ⑧ Android 弹 IncomingRequest sheet
                                          用户 Accept
   ←─────────────────────
   {accept: true}

⑨ Web 通过 DataChannel 发文件
   ═════════════════════→

                                       ⑩ Android 实时写入文件系统
                                          /Download/FlashDrop/yyyy-MM-dd/

⑪ 完成,UI 切到 Done             ⑫ 同步,UI 切到 Done
                                       写入 History
```

### 7.3 场景 C:Android ↔ Android

走纯 mDNS + WebRTC,不需要二维码。

```
Android A                              Android B
─────────                              ─────────

① 都启动 App
② 都注册 mDNS service _flashdrop._tcp

   ←──── 自动互见 ────→

③ A 点 "Send Files"
④ A 选文件 + 选择 B
⑤ A 通过 B 的 LAN IP + Ktor 端点
   连接 WS
   ─────────────────────→

                                       ⑥ B 收到 WS 连接
                                          交换 offer/answer

⑦ DataChannel 建立 → 发送
   ═════════════════════→

(其余与场景 A 后半部分相同)
```

---

## 8. 项目结构

### 8.1 仓库布局(Monorepo 推荐)

```
flashdrop/
├── android/                          Android Native App
│   ├── app/
│   ├── domain/
│   ├── data/
│   ├── infrastructure/
│   ├── designsystem/
│   └── build.gradle.kts
│
├── web/                              Web Client
│   ├── src/
│   │   ├── index.html
│   │   ├── app.ts
│   │   ├── modules/
│   │   └── style.css
│   ├── vite.config.ts
│   ├── tsconfig.json
│   └── package.json
│
├── shared/                           共享资源
│   ├── tokens.json                   设计 Token
│   ├── proto/                        消息类型定义(TypeScript / Kotlin)
│   └── README.md
│
├── docs/                             文档
│   ├── ARCHITECTURE_V1.md
│   ├── DESIGN_SYSTEM.md
│   ├── ROADMAP.md
│   └── DEV_PLAN_ANDROID_WEB.md
│
├── tools/
│   ├── build-web-to-android.sh       Web 打包并复制到 Android assets/
│   └── generate-types.sh             从 tokens.json 生成 .kt + .ts
│
├── .github/
│   └── workflows/
│       ├── android-ci.yml
│       └── web-ci.yml
│
└── README.md
```

### 8.2 Web → Android 打包流程

```bash
# tools/build-web-to-android.sh
cd web
pnpm install
pnpm build              # 输出到 web/dist/
# 复制到 Android assets
rm -rf ../android/app/src/main/assets/web
mkdir -p ../android/app/src/main/assets/web
cp -r dist/* ../android/app/src/main/assets/web/
echo "✓ Web bundle copied to Android assets"
```

Android 端 Gradle 任务自动触发:

```kotlin
// android/app/build.gradle.kts
android {
    sourceSets["main"].assets.srcDirs("src/main/assets")
}

tasks.register("buildWeb") {
    doFirst {
        exec {
            workingDir = file("../../tools")
            commandLine("bash", "build-web-to-android.sh")
        }
    }
}

tasks.named("preBuild") {
    dependsOn("buildWeb")
}
```

---

## 9. 开发排期 · 8 周

### 9.1 总览

```
W1  ─── 架构 POC          mDNS + Ktor + WebRTC 三件套各自跑通
W2  ─── 信令层             WebSocket 信令 + WebRTC offer/answer 互通
W3  ─── 传输引擎           DataChannel 文件分块发送 + 进度
W4  ─── Android UI 主流程  Home / Picker / Radar / Transfer / Done
W5  ─── Android UI 辅流程  Receive / History / Settings / EditName
W6  ─── Web UI 完整化      Connect / Send / Receive / Done 4 屏 + 复用 design system
W7  ─── 集成测试           Android↔Android / Android↔Web / Web↔Android 三组合
W8  ─── Bug 修复 + 提审     Google Play 审核 + Web 上线 Cloudflare Pages
```

### 9.2 周度详细

#### Week 1 · 架构 POC

| 任务 | 负责 | 产出 |
|------|------|------|
| 项目初始化(Android Studio + Vite) | iOS/Android Lead | Hello World 双端 |
| Ktor embedded server demo | Android | App 启动 → 浏览器能访问 |
| mDNS NSD 双端注册/发现 demo | Android | 两台手机互见 |
| WebRTC DataChannel demo(Web→Web) | Web | Chrome 自连通 |
| 设计系统 Token 同步脚本 | 设计 | tokens.json → 两端可消费 |

**M1 验收**:三件技术独立都能跑(不需要串起来)。

#### Week 2 · 信令层

| 任务 | 产出 |
|------|------|
| Android 端 WebSocket 信令服务实现 | `/ws` 能接受连接 + 路由消息 |
| Web 端 SignalingClient 模块 | TypeScript class |
| Android 端 WebRTC offer/answer 处理 | 能与 Web 端互换 SDP |
| Web 端 ICE 候选发送 | trickle ICE 工作 |
| 联调:Android→Web DataChannel OPEN | console.log("Connected!") |

**M2 验收**:Android 与 Chrome 能通过 WebRTC 互发简单文本。

#### Week 3 · 传输引擎

| 任务 | 产出 |
|------|------|
| 文件分块发送(16KB)+ JSON 控制帧 | 单文件传输 OK |
| 多文件队列 | 串行发 N 个文件 |
| 进度计算 + 速率统计 | UI 显示百分比 / MB/s |
| 流控(bufferedAmount) | 大文件传不爆 |
| 接收方文件重组 + 触发下载 | Web 端能下载收到的文件 |
| Android 接收落盘 | 文件出现在 Download/FlashDrop |

**M3 验收**:500 MB 视频在 Wi-Fi 5G 下传输 ≤ 60 秒。

#### Week 4 · Android UI 主流程

| 任务 | 产出 |
|------|------|
| Compose Theme 与 Token 体系建立 | `FlashDropTheme` |
| 复用组件 (Button / Card / DeviceCard) | Components 库 |
| V1-01 Splash | 启动动画 + auto navigate |
| V1-04 Home | 主流程入口 |
| V1-05 Picker | 多选 + 选择数显示 |
| V1-06 Radar | 雷达动画 + Device Pin |
| V1-07 Transfer | 实时进度 |
| V1-08 Done | 完成状态 |

**M4 验收**:Android 端能从 Home 一路点到 Done。

#### Week 5 · Android UI 辅流程

| 任务 | 产出 |
|------|------|
| V1-09 Receive Standby + PIN | 等待接收屏 |
| V1-10 Incoming Request Sheet | Bottom Sheet 动画 |
| V1-11 History | Tab + List + 分组 |
| V1-12 History Detail | 详情 + Re-send |
| V1-13 Settings | 精简 3 项 |
| V1-14 Edit Device Name | mDNS TXT 实时更新 |
| V1-02 Onboarding(合并版) | 单屏引导 |
| V1-03 Permissions | 权限申请 |
| V1-15~17 错误态 | 3 屏空/错态 |

**M5 验收**:Android 端 17 屏全做完。

#### Week 6 · Web UI 完整化

| 任务 | 产出 |
|------|------|
| Web Layout + Design Token CSS | 主题切换 OK |
| Connect 屏(WS 连接中 / 已连接) | 状态动画 |
| Send 屏(拖拽区 + 文件队列) | 多文件支持 |
| Transfer 屏(进度) | 实时刷新 |
| Done 屏 | 自动 download + 操作引导 |
| 移动端响应式适配 | iPhone Safari 兼容 |
| PWA manifest + Service Worker | 可"添加到桌面" |

**M6 验收**:Web 端 4 屏完整,移动端 + 桌面端均跑通。

#### Week 7 · 集成测试

| 任务 | 产出 |
|------|------|
| 矩阵测试:A↔A / A↔W / W↔A | 3 组合都通过 |
| 真机适配:5 款 Android 主流机型 | 兼容性报告 |
| 浏览器适配:Chrome / Safari / Firefox | 兼容性报告 |
| 文件类型测试:JPG/MP4/PDF/DOCX | 全过 |
| 网络场景:Wi-Fi 5G / 2.4G / 蓝牙降级 | 性能基线 |
| 断点续传 | 中断恢复 OK |
| 内存泄漏 | LeakCanary 通过 |

#### Week 8 · 修复 + 提审

| 任务 | 产出 |
|------|------|
| P0/P1 Bug 修复 | 关键 Bug 0 |
| Google Play 准备(图标 / 截图 / 描述) | 提审材料 |
| Web 部署 Cloudflare Pages | 公开访问 OK |
| 隐私政策 + 用户协议 | 法务过审 |
| 提交 Google Play 审核 | 等审核 1-3 天 |
| 发布博客 + Twitter / Product Hunt 预热 | 上线日 launch |

---

## 10. 团队配置

| 角色 | 人数 | 主要职责 |
|------|------|----------|
| **Tech Lead / 架构** | 1 | 协议设计 / 关键决策 / Code review |
| **Android 开发** | 1 | Compose UI + 业务逻辑 + Ktor 集成 |
| **Web 开发** | 1 | Web 客户端 + 信令 + WebRTC 调试 |
| **设计师** | 0.5(兼) | 仅 Android 适配,UI 已设计完 |
| **QA** | 0.5(兼) | 真机测试 + 浏览器兼容性 |
| **PM** | 1 | 排期 / 跨端协调 / 上线 |

**总计**:5 人 × 8 周 ≈ 40 人周

---

## 11. 测试方案

### 11.1 测试金字塔

```
                ┌──────────────┐
                │  E2E (10%)   │  Playwright + Android UI Test
            ┌───┴──────────────┴───┐
            │  Integration (30%)   │  Android+Web 联调脚本
        ┌───┴──────────────────────┴───┐
        │     Unit Tests (60%)        │  JUnit / Vitest
        └──────────────────────────────┘
```

### 11.2 单元测试

**Android(JUnit + MockK)**
- `TransferEngine` chunk 切分 / 重组
- `MdnsBroadcaster` TXT encoding
- `SignalingHandler` 消息路由
- `Repository` 数据库 CRUD

**Web(Vitest)**
- `signaling.ts` 消息派发
- `transfer.ts` 文件 chunk 切分
- `ui.ts` 状态切换

### 11.3 集成测试

| 场景 | 工具 | 频率 |
|------|------|------|
| Android↔Web 启动到传输完成 | Detox / Espresso + Playwright | 每次 PR |
| WebSocket 信令完整流 | Postman / Playwright | 每次 PR |
| WebRTC offer/answer 协商 | 自动脚本 | 每次 PR |
| 跨浏览器兼容(Chrome/Safari/Firefox) | Playwright | 每周 |
| 跨 Android 版本(10/11/12/13/14) | Firebase Test Lab | 每周 |

### 11.4 性能基准

| 场景 | 目标 |
|------|------|
| 局域网 500 MB MP4 传输 | ≤ 60 秒 |
| 100 张图(总 200 MB)批量传输 | ≤ 40 秒 |
| Web 客户端首屏加载 | ≤ 1.5 秒(LAN) |
| Android 冷启动到 Home | ≤ 1.2 秒 |
| 设备发现耗时 | ≤ 5 秒 |
| Web bundle 大小(gzipped) | ≤ 80 KB |
| Android APK 大小 | ≤ 25 MB |

### 11.5 浏览器兼容矩阵

| 浏览器 | 最低版本 | 关键依赖 |
|--------|----------|----------|
| Chrome | 90+ | WebRTC + DataChannel |
| Safari | 15+ | WebRTC + DataChannel |
| Firefox | 88+ | WebRTC + DataChannel |
| Edge | 90+ | 同 Chrome |
| 微信内置 X5 | ❌ 不支持 | WebRTC 阉割,提示用户用系统浏览器 |

---

## 12. 风险与降级

### 12.1 主要风险

| 风险 | 概率 | 影响 | 缓解 |
|------|:----:|:----:|------|
| 微信 X5 内核不支持 WebRTC | 高 | 中 | 检测后提示"用系统浏览器打开" |
| Android 后台限制 mDNS | 中 | 高 | 文档明确"前台传输",不宣传后台 |
| 企业 Wi-Fi 客户端隔离 | 中 | 中 | 错误屏给"切换到蓝牙" |
| iOS Safari 兼容性 | 中 | 中 | W7 重点测试,有问题降级提示 |
| Android 厂商 NSD 实现差异 | 中 | 高 | 多机型实测,有问题用 jmDNS 库兜底 |
| WebRTC DataChannel 大文件内存 | 低 | 高 | 流控 + 接收方分块写盘 |
| Google Play 审核被拒 | 低 | 中 | 预留 1 周 buffer |
| 用户对"零服务器"信任 | 中 | 中 | 文档透明 + 开源代码(可选) |

### 12.2 降级链

```
用户场景:Web 浏览器无法连接 Android

1. 检查同 Wi-Fi → 若不在,提示切换
   ↓
2. 检查 IP 是否可达(ping)
   ↓
3. 检查 Android 端口是否开放(80 / 8080)
   ↓
4. 切换到 Bluetooth 传输(只支持 Android↔Android)
   ↓
5. 提示用户"切换到二维码模式"(SDP-in-QR,V1.1)
```

### 12.3 Plan B

如果 8 周做不完:

**砍范围(优先级从低到高)**:
1. 砍 V1-14 Edit Device Name(改用默认设备名)
2. 砍 History 详情页(只保留列表)
3. 砍 Web 端 Send(只支持 Web 接收,Android 发)
4. 砍 Android↔Android(只支持 Android↔Web)

最低可上线版本 = **Android 发 → Web 收**(单向),也是有价值的 MVP。

---

## 13. 部署与发布

### 13.1 Android 端

| 阶段 | 渠道 | 说明 |
|------|------|------|
| 内测 | Firebase App Distribution | 团队 + 100 种子用户 |
| 公测 | Google Play 公开测试通道 | 1k 用户 |
| 正式 | Google Play 全量 | 全球 |
| 国内 | 华为 / 小米 / OPPO / vivo 应用商店 | 各自适配(权限说明等) |

### 13.2 Web 端

**部署**:Cloudflare Pages(免费,全球 CDN)
- 域名:`flashdrop.app`(或类似)
- HTTPS:自动配置(让浏览器允许使用 WebRTC)
- CI/CD:GitHub Actions → 自动部署
- 成本:**¥0/月**

> 注意:**仅当 Android 直接服务 Web 时** Web 端不需要 HTTPS(同源策略)。但如果用户从 `flashdrop.app` 加载 Web 客户端,然后连接到 Android 的 `http://` 接口,就会**触发 mixed content 阻断**。
>
> **解决方案**(V1.0):全部走 Android 自托管(`http://<android-ip>/`),不引入外部域名加载 Web。

### 13.3 发布节奏

```
D-14 : 内测开始(Firebase)
D-7  : 公测开始(Google Play 测试通道)
D-3  : 公开 Web 端(Cloudflare Pages)
D-Day: Google Play 全量
D+3  : Product Hunt 发布
D+7  : V2EX / 即刻 / Hacker News 推广
D+14 : 媒体 PR + 博客
```

---

## 14. 附录 · 关键代码

### 14.1 Ktor + WebSocket 信令(Android)

```kotlin
// HttpServer.kt
fun startServer(context: Context, port: Int): NettyApplicationEngine {
    return embeddedServer(Netty, port = port, host = "0.0.0.0") {
        install(WebSockets) {
            pingPeriod = Duration.ofSeconds(15)
            timeout = Duration.ofSeconds(30)
        }
        install(CORS) {
            anyHost()
            allowMethod(HttpMethod.Get)
            allowMethod(HttpMethod.Post)
        }

        routing {
            // 静态 Web 客户端
            static("/") {
                resources("web")
                defaultResource("web/index.html")
            }

            // 设备信息查询
            get("/api/device") {
                call.respond(mapOf(
                    "id" to DeviceIdentity.id,
                    "name" to DeviceIdentity.displayName,
                    "model" to Build.MODEL,
                    "os" to "android${Build.VERSION.SDK_INT}"
                ))
            }

            // WebSocket 信令
            webSocket("/ws") {
                val session = SignalingSession(this)
                SignalingManager.register(session)
                try {
                    for (frame in incoming) {
                        if (frame is Frame.Text) {
                            val message = Json.decodeFromString<SignalingMessage>(frame.readText())
                            SignalingManager.handle(session, message)
                        }
                    }
                } finally {
                    SignalingManager.unregister(session)
                }
            }
        }
    }.start(wait = false)
}
```

### 14.2 WebRTC Android 端 Offer(Kotlin)

```kotlin
class WebRtcManager(private val context: Context) {
    private val factory: PeerConnectionFactory by lazy {
        PeerConnectionFactory.initialize(
            PeerConnectionFactory.InitializationOptions.builder(context)
                .createInitializationOptions()
        )
        PeerConnectionFactory.builder().createPeerConnectionFactory()
    }

    private var pc: PeerConnection? = null
    private var dataChannel: DataChannel? = null

    fun createOffer(onSdp: (String) -> Unit) {
        val config = PeerConnection.RTCConfiguration(emptyList())  // LAN: 无 ICE servers

        pc = factory.createPeerConnection(config, object : PeerConnection.Observer {
            override fun onIceCandidate(c: IceCandidate) {
                // 通过信令通道发给对端
                SignalingChannel.send(IceCandidateMessage(c.sdpMid, c.sdpMLineIndex, c.sdp))
            }
            override fun onIceConnectionChange(s: PeerConnection.IceConnectionState) {}
            override fun onConnectionChange(s: PeerConnection.PeerConnectionState) {}
            override fun onSignalingChange(s: PeerConnection.SignalingState) {}
            override fun onIceGatheringChange(s: PeerConnection.IceGatheringState) {}
            override fun onIceConnectionReceivingChange(b: Boolean) {}
            override fun onAddStream(s: MediaStream) {}
            override fun onRemoveStream(s: MediaStream) {}
            override fun onDataChannel(dc: DataChannel) {
                dataChannel = dc
                attachDataChannelObserver(dc)
            }
            override fun onRenegotiationNeeded() {}
            override fun onAddTrack(r: RtpReceiver, ms: Array<MediaStream>) {}
            override fun onIceCandidatesRemoved(c: Array<IceCandidate>) {}
        })

        // 创建 DataChannel(Initiator)
        val init = DataChannel.Init().apply {
            ordered = true
            maxRetransmits = -1
        }
        dataChannel = pc?.createDataChannel("flashdrop", init)
        attachDataChannelObserver(dataChannel!!)

        // 创建 Offer
        val constraints = MediaConstraints()
        pc?.createOffer(object : SdpObserver {
            override fun onCreateSuccess(sdp: SessionDescription) {
                pc?.setLocalDescription(emptyObserver, sdp)
                onSdp(sdp.description)
            }
            override fun onSetSuccess() {}
            override fun onCreateFailure(s: String?) {}
            override fun onSetFailure(s: String?) {}
        }, constraints)
    }

    fun sendFile(file: File, onProgress: (Long, Long) -> Unit) {
        val total = file.length()
        var sent = 0L

        // 元数据
        val meta = Json.encodeToString(mapOf(
            "type" to "file-begin",
            "name" to file.name,
            "size" to total,
            "mime" to (URLConnection.guessContentTypeFromName(file.name) ?: "application/octet-stream")
        ))
        dataChannel?.send(DataChannel.Buffer(ByteBuffer.wrap(meta.toByteArray()), false))

        // 分块
        FileInputStream(file).use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n == -1) break

                // 流控:bufferedAmount > 16MB 时等待
                while ((dataChannel?.bufferedAmount() ?: 0) > 16 * 1024 * 1024) {
                    Thread.sleep(10)
                }

                val byteBuffer = ByteBuffer.wrap(buf, 0, n)
                dataChannel?.send(DataChannel.Buffer(byteBuffer, true))  // binary=true
                sent += n
                onProgress(sent, total)
            }
        }

        // 结束帧
        val end = Json.encodeToString(mapOf("type" to "file-end"))
        dataChannel?.send(DataChannel.Buffer(ByteBuffer.wrap(end.toByteArray()), false))
    }
}
```

### 14.3 Web 端 WebRTC 完整片段(TypeScript)

```typescript
// app.ts
import { FlashDropPeer } from './modules/webrtc';
import { SignalingClient } from './modules/signaling';
import { sendFile, FileReceiver } from './modules/transfer';

async function main() {
  const wsUrl = `ws://${location.host}/ws`;
  const signaling = new SignalingClient(wsUrl);
  await signaling.waitOpen();

  // 发送 hello
  signaling.send('hello', {
    deviceId: localStorage.getItem('deviceId') || generateId(),
    name: navigator.userAgent.includes('Mac') ? 'MacBook Browser' : 'Browser',
    role: 'web',
    version: 1
  });

  const peer = new FlashDropPeer(false);  // 不是 initiator,等对方 offer
  const receiver = new FileReceiver();

  signaling.on('offer', async (msg) => {
    const answer = await peer.acceptOffer({ type: 'offer', sdp: msg.sdp });
    signaling.send('answer', { sdp: answer.sdp });
  });

  signaling.on('ice-candidate', (msg) => {
    peer.addIceCandidate(msg);
  });

  peer.onMessage((data) => {
    receiver.onMessage(data);
  });

  // UI 事件
  document.getElementById('sendBtn')?.addEventListener('click', async () => {
    const files = (document.getElementById('fileInput') as HTMLInputElement).files;
    if (!files) return;

    // 发起 transfer request
    signaling.send('transfer-request', {
      files: Array.from(files).map(f => ({
        name: f.name, size: f.size, mime: f.type
      }))
    });

    // 等待 Android 端 accept,然后通过 DataChannel 发文件
    signaling.on('transfer-accept', async (msg) => {
      if (msg.accept) {
        for (const file of Array.from(files)) {
          await sendFile(peer, file, (sent, total) => {
            updateProgress(sent / total);
          });
        }
      }
    });
  });
}

main();
```

### 14.4 mDNS 注册更新(Android)

```kotlin
class MdnsBroadcaster(
    private val nsdManager: NsdManager,
    private val port: Int
) {
    private var currentName: String = "Android Phone"
    private var registrationListener: NsdManager.RegistrationListener? = null

    fun start(name: String, deviceId: String) {
        currentName = name
        val serviceInfo = NsdServiceInfo().apply {
            serviceName = "fd-${deviceId.take(8)}"
            serviceType = "_flashdrop._tcp."
            this.port = this@MdnsBroadcaster.port
            setAttribute("v", "1")
            setAttribute("id", deviceId)
            setAttribute("name", URLEncoder.encode(name, "UTF-8"))
            setAttribute("model", Build.MODEL)
            setAttribute("os", "android${Build.VERSION.SDK_INT}")
            setAttribute("caps", "webrtc,resume")
        }

        registrationListener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(s: NsdServiceInfo) {
                Log.i("MDNS", "Registered: ${s.serviceName}")
            }
            override fun onServiceUnregistered(s: NsdServiceInfo) {}
            override fun onRegistrationFailed(s: NsdServiceInfo, code: Int) {
                Log.e("MDNS", "Failed: $code")
            }
            override fun onUnregistrationFailed(s: NsdServiceInfo, code: Int) {}
        }

        nsdManager.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, registrationListener)
    }

    fun updateName(newName: String, deviceId: String) {
        // NSD 不支持原地更新,unregister + register
        registrationListener?.let { nsdManager.unregisterService(it) }
        // 短暂延迟避免冲突
        Handler(Looper.getMainLooper()).postDelayed({
            start(newName, deviceId)
        }, 500)
    }
}
```

---

## 附录 B · 上线检查清单

```
✅ Android 端
   ├── APK 签名(release keystore)
   ├── ProGuard / R8 优化
   ├── 启用 minify
   ├── 隐私政策内嵌
   ├── 4 大应用市场版本适配
   ├── 测试覆盖 5 款主流机型
   └── 包大小 < 25 MB

✅ Web 端
   ├── 部署到 Cloudflare Pages
   ├── 自定义域名 + HTTPS
   ├── Bundle gzip < 80 KB
   ├── PWA manifest 完整
   ├── 4 大浏览器测试通过
   └── 移动端响应式 OK

✅ 文档
   ├── 用户指南(中文 + 英文)
   ├── 隐私政策(律师 review)
   ├── 用户协议
   └── 开源许可证(如果开源)

✅ 监控
   ├── Sentry 接入(Android)
   ├── Web 端 console.error 上报
   └── 关键指标埋点(本地,不上传)
```

---

**文档版本**:v1.0
**最后更新**:2026-05-26
**预计上线**:2026-07-21(8 周后)

> 任何排期调整必须由 Tech Lead + PM 共同确认。Web 端 ≤ 80KB Bundle 是硬性指标。
