# Android LAN Transfer Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build Android-to-Android same-LAN discovery, request approval, resumable chunked transfer, and optional ZIP package transfer without any central server.

**Architecture:** Each Android app runs an in-process local WebSocket listener and advertises it through NSD. The sender connects directly to the receiver over LAN, sends a request manifest, waits for user acceptance, then streams file chunks with resume offsets. ZIP mode packages selected files into one temporary ZIP before transfer.

**Tech Stack:** Kotlin, Android NSD, Java `ServerSocket`, WebSocket RFC 6455 framing, Jetpack Compose, Coroutines, `ZipOutputStream`.

---

## File Structure

- Create `android/app/src/main/java/com/column/flashdrop/data/transfer/TransferProtocol.kt`: protocol models and JSON serialization.
- Create `android/app/src/main/java/com/column/flashdrop/data/transfer/IncomingRequestStore.kt`: in-memory request/progress store exposed through `StateFlow`.
- Create `android/app/src/main/java/com/column/flashdrop/data/transfer/ResumableFileWriter.kt`: partial file writing, resume offset lookup, final rename.
- Create `android/app/src/main/java/com/column/flashdrop/data/transfer/ZipPackageBuilder.kt`: temporary ZIP generation from selected files.
- Create `android/app/src/main/java/com/column/flashdrop/data/transfer/LocalTransferServer.kt`: local WebSocket listener and incoming transfer handler.
- Create `android/app/src/main/java/com/column/flashdrop/data/transfer/LanTransferClient.kt`: sender-side WebSocket client and file chunk streaming.
- Modify `android/app/src/main/java/com/column/flashdrop/FlashDropApp.kt`: start local listener before NSD advertising.
- Modify `android/app/src/main/java/com/column/flashdrop/data/discovery/LanDiscoveryService.kt`: advertise dynamic port and capabilities.
- Modify `android/app/src/main/java/com/column/flashdrop/data/repository/NearbyDeviceRepository.kt`: remove mock fallback for real radar.
- Modify `android/app/src/main/java/com/column/flashdrop/feature/send/picker/PickerViewModel.kt`: store ZIP preference.
- Modify `android/app/src/main/java/com/column/flashdrop/feature/send/picker/PickerScreen.kt`: expose ZIP toggle.
- Modify `android/app/src/main/java/com/column/flashdrop/feature/send/transfer/TransferViewModel.kt`: support sender transfer flow.
- Modify `android/app/src/main/java/com/column/flashdrop/feature/send/transfer/TransferScreen.kt`: show sending/waiting/preparing states.
- Modify `android/app/src/main/java/com/column/flashdrop/feature/receive/ReceiveViewModel.kt`: bind incoming request store and accept/reject.
- Modify `android/app/src/main/java/com/column/flashdrop/feature/receive/ReceiveScreen.kt`: list pending requests and progress.

## Task 1: Protocol And Stores

**Files:**
- Create: `android/app/src/main/java/com/column/flashdrop/data/transfer/TransferProtocol.kt`
- Create: `android/app/src/main/java/com/column/flashdrop/data/transfer/IncomingRequestStore.kt`
- Create: `android/app/src/main/java/com/column/flashdrop/data/transfer/ResumableFileWriter.kt`

- [ ] **Step 1: Define protocol model behavior before production use**

Expected behavior:
- `transfer-request` JSON round-trips with `sessionId`, `packageType`, and files.
- request store can add pending request, accept, reject, update progress.
- file writer reports existing partial file length as resume offset.

- [ ] **Step 2: Implement minimal protocol/store/writer code**

Use `org.json.JSONObject`, `MutableStateFlow`, and Java file APIs.

- [ ] **Step 3: Compile**

Run: `./gradlew --offline :app:compileDebugKotlin`
Expected: Kotlin compilation succeeds.

## Task 2: Local LAN Listener

**Files:**
- Create: `android/app/src/main/java/com/column/flashdrop/data/transfer/LocalTransferServer.kt`
- Modify: `android/app/src/main/java/com/column/flashdrop/FlashDropApp.kt`
- Modify: `android/app/src/main/java/com/column/flashdrop/data/discovery/LanDiscoveryService.kt`

- [ ] **Step 1: Implement local WebSocket listener**

Use `ServerSocket(0)` for a dynamic port. Perform HTTP upgrade for `/ws`, parse text and binary frames, and route protocol messages to `IncomingRequestStore`.

- [ ] **Step 2: Start listener from app startup**

Start listener in `FlashDropApp.onCreate()`, then advertise the chosen port through NSD.

- [ ] **Step 3: Compile**

Run: `./gradlew --offline :app:compileDebugKotlin`
Expected: Kotlin compilation succeeds.

## Task 3: Sender Client And ZIP Packaging

**Files:**
- Create: `android/app/src/main/java/com/column/flashdrop/data/transfer/LanTransferClient.kt`
- Create: `android/app/src/main/java/com/column/flashdrop/data/transfer/ZipPackageBuilder.kt`
- Modify: `android/app/src/main/java/com/column/flashdrop/feature/send/picker/PickerViewModel.kt`
- Modify: `android/app/src/main/java/com/column/flashdrop/feature/send/picker/PickerScreen.kt`
- Modify: `android/app/src/main/java/com/column/flashdrop/feature/send/transfer/TransferViewModel.kt`

- [ ] **Step 1: Add ZIP preference**

Persist the current picker selection and whether ZIP mode is enabled in `SelectedFileRepository`.

- [ ] **Step 2: Implement ZIP package builder**

Generate `FlashDrop-<timestamp>.zip` in cache for selected files.

- [ ] **Step 3: Implement sender transfer client**

Connect to receiver WebSocket, send request, wait for accept, query resume state, stream chunks.

- [ ] **Step 4: Compile**

Run: `./gradlew --offline :app:compileDebugKotlin`
Expected: Kotlin compilation succeeds.

## Task 4: Receive And Transfer UI

**Files:**
- Modify: `android/app/src/main/java/com/column/flashdrop/feature/receive/ReceiveViewModel.kt`
- Modify: `android/app/src/main/java/com/column/flashdrop/feature/receive/ReceiveScreen.kt`
- Modify: `android/app/src/main/java/com/column/flashdrop/feature/send/transfer/TransferScreen.kt`
- Modify: `android/app/src/main/java/com/column/flashdrop/data/repository/NearbyDeviceRepository.kt`

- [ ] **Step 1: Show incoming requests**

Receive screen lists pending/active requests with accept and reject actions.

- [ ] **Step 2: Show sender states**

Transfer screen shows preparing, waiting for receiver, transferring, paused/error, completed.

- [ ] **Step 3: Remove mock fallback from radar**

Empty radar means no real LAN devices found.

- [ ] **Step 4: Compile**

Run: `./gradlew --offline :app:compileDebugKotlin`
Expected: Kotlin compilation succeeds.

## Task 5: Final Verification

- [ ] **Step 1: Run unit/compile verification**

Run: `./gradlew --offline :app:compileDebugKotlin`
Expected: Kotlin compilation succeeds.

- [ ] **Step 2: Run available unit tests**

Run: `./gradlew --offline :app:testDebugUnitTest`
Expected: Existing tests pass, or report if no runnable tests exist.

- [ ] **Step 3: Manual validation checklist**

Validate on two Android devices:
- Both devices on same Wi-Fi.
- Receiver appears in sender radar.
- Receiver gets pending request before any file bytes are sent.
- Accept starts transfer.
- Reject stops transfer.
- ZIP mode produces one ZIP file.
- Interrupt and reconnect resumes from partial offset.
