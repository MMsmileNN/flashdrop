# Android Discovery And File Send Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 将 Android 发送流程从 mock UI 升级为真实文件选择、局域网/蓝牙设备发现、按连接类型发起连接，并在 App 打开时广播自身可被发现。

**Architecture:** 文件选择使用 Android 系统文档选择器与 `ContentResolver` 元数据解析，避免直接申请全盘文件权限。设备发现拆成 `LanDiscoveryService`、`BluetoothDiscoveryService`、`NearbyDeviceRepository` 三层，UI 只消费统一的 `NearbyDevice` 数据。连接分流由 Radar 层根据设备 `connectionType` 调用不同入口，V1.1 先完成 LAN/QR 可传输，蓝牙完成发现与连接请求占位。

**Tech Stack:** Kotlin、Jetpack Compose、Activity Result API、ContentResolver/OpenableColumns、NsdManager、BluetoothAdapter、Android runtime permissions、现有 WebSocket 文件传输兜底。

---

### Task 1: 真实文件选择

**Files:**
- Create: `android/app/src/main/java/com/column/flashdrop/data/file/SelectedFile.kt`
- Create: `android/app/src/main/java/com/column/flashdrop/data/file/SelectedFileRepository.kt`
- Modify: `android/app/src/main/java/com/column/flashdrop/feature/send/picker/PickerViewModel.kt`
- Modify: `android/app/src/main/java/com/column/flashdrop/feature/send/picker/PickerScreen.kt`
- Modify: `android/app/src/main/java/com/column/flashdrop/ui/navigation/FlashDropNavGraph.kt`

- [ ] **Step 1:** 新增 `SelectedFile`，包含 `uri/name/sizeBytes/mimeType/category`。
- [ ] **Step 2:** 新增 `SelectedFileRepository.resolve(context, uris)`，用 `OpenableColumns` 读取名称和大小。
- [ ] **Step 3:** `PickerScreen` 使用 `rememberLauncherForActivityResult(OpenMultipleDocuments)` 打开系统文件选择器。
- [ ] **Step 4:** 替换 mock 图片网格为真实文件列表，按分类过滤。
- [ ] **Step 5:** 点击发送时仅在已选文件非空时进入雷达。
- [ ] **Step 6:** 运行 `:app:compileDebugKotlin`。

### Task 2: 统一附近设备模型

**Files:**
- Modify: `android/app/src/main/java/com/column/flashdrop/data/model/Device.kt`
- Create: `android/app/src/main/java/com/column/flashdrop/data/repository/NearbyDeviceRepository.kt`
- Modify: `android/app/src/main/java/com/column/flashdrop/feature/send/radar/RadarViewModel.kt`
- Modify: `android/app/src/main/java/com/column/flashdrop/feature/send/radar/RadarScreen.kt`

- [ ] **Step 1:** 扩展 `Device` 字段，增加 `host/port/wsUrl/signalLabel/capabilities/lastSeenMillis`。
- [ ] **Step 2:** 新增仓储合并 LAN、蓝牙、mock fallback 三类来源。
- [ ] **Step 3:** 雷达 UI 根据 `ConnectionType` 显示不同颜色和标签。
- [ ] **Step 4:** 点击任意在线设备触发 `onDeviceSelected(device)`。
- [ ] **Step 5:** 运行 `:app:compileDebugKotlin`。

### Task 3: 局域网发现与广播

**Files:**
- Create: `android/app/src/main/java/com/column/flashdrop/data/discovery/LanDiscoveryService.kt`
- Modify: `android/app/src/main/java/com/column/flashdrop/FlashDropApp.kt`
- Modify: `android/app/src/main/AndroidManifest.xml`

- [ ] **Step 1:** 用 `NsdManager.registerService` 注册 `_flashdrop._tcp.`。
- [ ] **Step 2:** 用 `NsdManager.discoverServices` 和 `resolveService` 发现局域网设备。
- [ ] **Step 3:** 将 host/port/name 映射为 `Device(connectionType = WIFI_DIRECT)`。
- [ ] **Step 4:** App 启动时启动广播，雷达页启动发现。
- [ ] **Step 5:** 运行 `:app:compileDebugKotlin`。

### Task 4: 蓝牙发现展示

**Files:**
- Create: `android/app/src/main/java/com/column/flashdrop/data/discovery/BluetoothDiscoveryService.kt`
- Modify: `android/app/src/main/AndroidManifest.xml`
- Modify: `android/app/src/main/java/com/column/flashdrop/feature/send/radar/RadarScreen.kt`

- [ ] **Step 1:** 检查蓝牙适配器和运行时权限。
- [ ] **Step 2:** 使用已配对设备和 Classic discovery 作为 V1.1 来源。
- [ ] **Step 3:** 映射为 `Device(connectionType = BLUETOOTH)`。
- [ ] **Step 4:** 雷达 UI 蓝牙设备使用独立样式。
- [ ] **Step 5:** 运行 `:app:compileDebugKotlin`。

### Task 5: 连接分流

**Files:**
- Modify: `android/app/src/main/java/com/column/flashdrop/ui/navigation/Screen.kt`
- Modify: `android/app/src/main/java/com/column/flashdrop/ui/navigation/FlashDropNavGraph.kt`
- Modify: `android/app/src/main/java/com/column/flashdrop/feature/send/radar/RadarScreen.kt`

- [ ] **Step 1:** LAN/Web 设备走 `Screen.transferRoute(wsUrl, peerName)`。
- [ ] **Step 2:** Bluetooth 设备进入连接请求占位页或提示当前 V1.1 仅支持发现。
- [ ] **Step 3:** QR 保留现有扫码入口。
- [ ] **Step 4:** 运行 Android 编译与 Web 构建。
