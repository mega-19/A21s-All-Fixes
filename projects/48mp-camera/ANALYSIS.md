# 48MP on PE13 GSI — evidence / أدلة

Device: SM-A217F (Exynos 850), PixelExperience 13 GSI, stock vendor partition.
الجهاز: SM-A217F (Exynos 850)، PixelExperience 13 GSI، بارتيشن vendor الأصلي.

## What the HAL advertises (dumpsys media.camera)

- 5 logical cameras. Maximum advertised still-output sizes per logical camera:
  - main class: **4128x3096** (format 33), other formats max out at 2400x1080
  - **4000x3000**, **3264x2448** (ultrawide class), **3408x2556**
- No 8000x6000 (48MP) stream configuration anywhere in the dump.
- `android.info.supportedHardwareLevel = LIMITED` on all cameras.
- No RAW_SENSOR / MANUAL_SENSOR capabilities.
- A standard Camera2 app can therefore only pick up to ~12.8MP on the main camera — a "48MP" toggle in any third-party app is clamped by the framework to the advertised sizes.

## HAL binaries on the device (vendor, stock Samsung)

- Provider: `vendor.samsung.hardware.camera.provider@4.0-service_64` (+ `...provider@4.0-impl.so`)
- HAL shim: `/vendor/lib64/hw/camera.exynos850.so` (51 KB)
- Main HAL: `/vendor/lib64/libexynoscamera3.so` (2.8 MB)
  - Contains `ExynosCameraSensorGM2*` (ISOCELL GM2, the 48MP main sensor), `ExynosCameraSensorIMX258/316/355/516*` (other A21s sensors), and a long list of Samsung capture plugins (DualCam bokeh, remosaic, local tone mapping, beauty, face preprocessing...).
  - Strings search: no textual "8000"/"6000"/"48MP" markers (sizes are stored as binary integers in sensor tables, so this is inconclusive by itself).
  - Samsung-app gating exists in the HAL: symbols `setSamsungCamera`, `m_checkSamsungCamera`, `getSamsungCamera`, `samsung.android.jpeg`. Log string `[remosaic] previewHighResolutionSizeLut is NULL` shows a remosaic/high-resolution pipeline exists in the HAL.
  - Implication: the HAL *may* expose a full-resolution mode only when it detects the stock Samsung Camera app, i.e. the 48MP mode might be gated outside the standard Camera2 characteristics. This is the main thing to test.

## Open questions (next experiments)

1. Does `libexynoscamera3.so` from the Android 12 stock firmware (inside `super.img` -> `vendor`) differ from the copy on the device? (Hash + binary size tables: search for uint32 pairs 8000/6000 near each other, calibrated against the known 4128/3096 pair.)
2. How does stock `SamsungCamera` (from stock `super.img` -> `product`) request 48MP? Stream sizes, vendor tags (e.g. `com.samsung...` private tags), or a private HAL extension?
3. Can a minimal Camera2 harness create a session with an 8000x6000 JPEG stream once the prerequisites from (2) are applied? If the HAL still rejects it, the mode is hard-gated and a GSI-side unlock is not realistic without replacing/patching the closed HAL.

## Stock firmware used

`D:\programs\2_SOFTWARE\SM-A21s\Roms\stok roms\android 12\SC\magisk_patched-31100_4RYBY.tar` (3.75 GB; members: `super.img.lz4`, `boot.img`, `recovery.img.lz4`, ...). Extraction happens on `G:\a217f-48mp-work\stock\` only.

## Update: the 48MP mode exists in the HAL — under a vendor tag

Extracted `super.img` (lz4 -> sparse -> LP partitions) on `G:` and compared with the device:

- Stock `vendor` HAL libraries are **byte-identical** to the device's: `libexynoscamera3.so` MD5 `14a8490731b4b2c09510d0bfd9feb8af`, `camera.exynos850.so` MD5 `f9cd9689945129da1ed93526bc122e78`. So everything found in the pulled binaries *is* the stock Android 12 HAL.
- Stock `/system/cameradata/camera-feature.xml` declares:
  - `BACK_CAMERA_RESOLUTION_4BY3_LARGE = 8000x6000`
  - `BACK_CAMERA_RESOLUTION_SUPER_RESOLUTION = 8000x6000`
  - `SUPPORT_SUPER_RESOLUTION = true`, `SUPPORT_SUPER_LARGE_RESOLUTION_LOW_PERFORMANCE = true`, `REMOSAIC_CAPTURE_LOW_PERFORMANCE = true`
- `dumpsys media.camera` (device) shows the vendor characteristic **`samsung.android.scaler.availablePictureStreamConfigurations`** (tag `0x80040005`) for the back main camera containing both `[33 8000 6000 0]` and `[32 8000 6000 0]`. So the HAL *does* advertise 48MP — just under a Samsung vendor tag, not under the standard `android.scaler.availableStreamConfigurations` (which tops out at 4000x3000, hence why normal apps never offer it).
- In `libexynoscamera3.so`, uint32 sensor-mode tables contain adjacent `8000/6000` pairs right next to the known `4128/3096` pairs (e.g. file offset `0x71260`) — the GM2 full-resolution sensor mode is compiled into the HAL.
- Stock `SamsungCamera.apk` (43 MB, from `system/priv-app/SamsungCamera/`) references `RESOLUTION_8000X6000`, `BACK_CAMERA_RESOLUTION_SUPER_RESOLUTION`, `CAMERA_ID_BACK_SUPER_RESOLUTION`, remosaic capture modes (`CONTROL_DS_MODE_*_REMOSAIC`, "single remosaic shot, so set dsHint..."), and getters such as `getSamsungScalerAvailableJpegPictureSizes()` backed by vendor tags `samsung.android.scaler.available*StreamConfigurations` (27 scaler-section tags are registered by the provider on the device).

## Remaining experiment (harness ready)

`experiments/camtest48/` is a minimal Camera2 probe app: it opens the back-main camera, creates a session with a dummy preview surface + an **8000x6000 JPEG** `ImageReader`, captures one frame, and logs/saves the result (`test48.jpg`). Built APK: `G:\a217f-48mp-work\camtest_build\out\CamTest48.apk`.

Outcome matrix:
- If the session configures and a real 8000x6000 JPEG comes out → the unlock is just "ask for the vendor-advertised size"; next step is a proper camera-app module exposing a 48MP mode.
- If `onConfigureFailed` → AOSP cameraserver validates against the standard stream map only; next steps to try: (a) legacy `android.hardware.Camera` parameters (`picture-size=8000x6000`, the path Samsung's m_checkSamsungCamera gating suggests), (b) replicating Samsung's dsHint/session-key vendor request params, (c) package-name gating of the HAL.

Device was unreachable over USB/WiFi-ADB at the time of writing, so this last run is pending a reconnect.

## Experiment 1 result (plain Camera2, no vendor keys): HAL clamps to 1920x1080

Ran `CamTest48` on the device (back main camera id 0 = GM2):

- Session with preview 1280x720 + JPEG 8000x6000 **configured successfully**, capture completed, JPEG saved — but the file is **1920x1080** (350 KB, near-black because the phone was face-down on the desk).
- HAL log (`ExynosCamera*`) explains why:
  - `m_setStreamInfo ... format(0x21) w(1920),h(1080)` — the HAL substituted the requested size at stream setup.
  - `checkPictureSize: new Picture Size (1920x1080) ... curHWMaxPictureSize(4000x3000)`
  - `m_adjustPictureSize: tetraSensorType(2), isSupportRemosaicCapture(0), getRemosaicOperMode(0)`
  - `m_checkRemosaicCapture: Not supported Remosaic Capture`
- So on the GSI, AOSP cameraserver lets the unadvertised size through, but the Samsung HAL's legacy-parameter picture-size logic clamps it unless remosaic capture is enabled. The 48MP path in the HAL is the **remosaic pipeline** (`libremosaic_wrapper.so`, `ExynosCameraFrameReprocessingFactoryRemosaic`, `PIPE_REMOSAIC_REPROCESSING`), fed by a full-res GM2 sensor mode (8000x6000 pairs present in the sensor tables).

## Next experiments (identified, not yet run)

1. Set the vendor request key **`samsung.android.control.dynamicShotExtraInfo`** (found in stock SamsungCamera dex, container class `DynamicShotExtraInfo`; log line: *"takePicture - single remosaic shot, so set dsHint(0x%x) dsExtraInfo(0x%x)"*) on the capture/session request and retry 8000x6000. Need the exact dsHint/dsExtraInfo bit values for single remosaic shot — extract by disassembling the takePicture path in `classes2.dex` (dexdump).
2. Legacy Camera API route: `android.hardware.Camera` parameters checked by `m_checkSamsungCamera(CameraParameters)` in the HAL (string `samsungcamera` exists in the HAL binary) — try `setPictureSize(8000,6000)` + the samsungcamera parameter and observe.
3. If a vendor key works from a plain app: build the real deliverable — a small camera app (or Magisk module + app) offering a "48MP" mode that sets the key + requests 8000x6000 (remosaic pipeline in HAL produces the final JPEG), then verify output dimensions/content with the lens covered vs uncovered.

## Experiments 2-5 results (ran on device)

### Exp 2 — vendor keys on capture request only (hint=8, extra=0, deviceInfo=0, capturePhysicalId=0)
Builder accepted all keys (`SAMSUNG_ANDROID_CONTROL_DYNAMIC_SHOT_HINT(8)` seen in HAL converter log), but output still **1920x1080**, `m_RemosaicOperMode(0)`, `isSupportRemosaicCapture(0)`. Picture size is decided in `configureStreams` before capture-request translation.

### Exp 3 — keys also as session parameters
Same result: **1920x1080**. Timeline in HAL log: `m_setStreamInfo` (already 1920) -> `checkPictureSize` -> only then session-parameter translation. So session params arrive too late in Samsung's configure flow on this AOSP cameraserver.

### Exp 4 — repeating preview with hint, then reconfigure + capture with HAL-reported deviceInfo
HAL preview results *do* carry `dynamicShotDeviceInfo` (and condition), but the reported deviceInfo is **0** in normal preview. Feeding it back changed nothing: still **1920x1080**, `m_RemosaicOperMode(0)` (second configureStream was also de-duplicated by cameraserver). The oper-mode gate is not the deviceInfo feedback value.

### Exp 5a — legacy Camera API
`android.hardware.Camera` supported sizes top out at 4000x3000 (no 8000x6000). `setPictureSize(8000,6000)` is rejected by AOSP's Camera2-Parameters emulation layer: *"Requested picture size 8000 x 6000 is not supported"* — never reaches the HAL. The `samsungcamera` legacy parameter the HAL checks (`m_checkSamsungCamera(CameraParameters)`) is synthesized by Samsung's framework module, which PE/AOSP does not have.

### Exp 5b — install stock SamsungCamera.apk on the GSI
Rejected at install: `INSTALL_FAILED_MISSING_SHARED_LIBRARY — requires unavailable shared library semextendedformat`. Manifest also requires `secimaging`. Both jars (+ permission XMLs, camera-processor SDK libs, `/system/cameradata/camera-feature.xml`) exist in the stock firmware's `/system/framework` and `/system/etc/permissions`, but they sit on top of Samsung's framework/services extensions.

## Conclusion so far / الخلاصة الحالية

- The HAL **can** do 48MP (sensor mode + remosaic pipeline + vendor-advertised 8000x6000 streams), and AOSP cameraserver will happily pass an 8000x6000 stream config to it.
- The gate is the HAL's legacy-parameter picture-size logic: without the Samsung-framework-synthesized state (`samsungcamera` flag / remosaic oper mode), it clamps any >4000x3000 request to 1920x1080. No public Camera2 combination tried (standard, vendor keys on request, vendor keys as session params, preview-feedback deviceInfo) flips that gate from a plain app.
- Remaining routes, both needing explicit approval because they touch protected areas:
  1. **Framework transplant module**: overlay `semextendedformat.jar` + `secimaging.jar` + permission XMLs + `camera-feature.xml` (and whatever else the app demands next) via Magisk, then run the *stock* SamsungCamera app itself — deep framework tampering, unknown cascade depth.
  2. **HAL binary patch**: patch `libexynoscamera3.so` (e.g. force the remosaic picture-size path in `checkPictureSize`/`m_adjustPictureSize` when size=8000x6000) and overlay it via a Magisk module. Touches the original camera HAL; reversible by removing the module, but must be developed carefully on a copy, never in-place on the device.

## HAL patch v1 (tried, caused kernel panic, rolled back)

Reverse-engineered (dynsym + objdump, aarch64):

- `ExynosCameraParameters::getRemosaicOperMode()` @`0x1b89dc` = `ldr w0,[x0,#292]` (field `m_RemosaicOperMode`).
- `checkRemosaicOperMode(int,int)` @`0x1b80e8`: if `tetraSensorType==2` (GM2), scan a sensor remosaic-mode table (entry stride 20, requires `entry.type==1` and exact w/h match) -> `m_RemosaicOperMode=3`. Otherwise, only the SamsungCamera+config-mode path can set mode 1.
- `checkPictureSize(w,h,...)` @`0x1b7b90` calls `checkRemosaicOperMode(w,h)` first, then `m_adjustPictureSize(...)`, which picks `getSize(type3)` (remosaic/HW size) only when `getSamsungCamera()` is true, config mode 6 is clear, modeValue(19) is in mask `0x80000027`, and (operMode!=0 or tetra==1); otherwise `getSize(type17)`.
- All three `checkPictureSize` call sites are inside `ExynosCamera::configureStreams`, using stack locals that were already converted to 1920x1080 by the earlier stream-enumeration path (`m_setStreamInfo`/`m_enumStreamInfo` log the internal stream as 1920x1080 before `checkPictureSize` runs).

Patch v1 (Magisk overlay module, patched copy only):

1. `getSamsungCamera()` @`0x233f4c`: `ldrb w0,[x0,#1065]; ret` -> `mov w0,#1; ret` (force Samsung flag everywhere).
2. `checkRemosaicOperMode` @`0x1b8114`: first instruction after the `tetra==2` check -> `b 0x1b81d0` (force operMode=3 store).

Result: device booted fine with the patched library, but **opening the camera panicked the kernel** (`hung_task_panic`/watchdog, ISP thread `is_gw3` stuck in `wait_for_completion`, pstore `dmesg-ramoops-0`). Forcing the flags globally put the ISP/sensor into an inconsistent remosaic configuration (stream format/size conversion upstream still produced a non-remosaic stream).

Action taken: module marked for removal and device rebooted. Verified afterwards: `/vendor/lib64/libexynoscamera3.so` MD5 back to stock `14a8490731b4b2c09510d0bfd9feb8af`, module gone, Aperture camera opens normally. **The device is back to its original, stable state; the patched library must not be reinstalled as-is.**

Next iteration (if pursued) must be narrower: patch only the specific conversion point in `m_enumStreamInfo`/`m_setStreamInfo` where an 8000x6000 JPEG stream is downgraded, gated on the requested size being exactly 8000x6000, so the sensor mode, stream format and remosaic pipeline stay consistent — and test with the provider watched via logcat/pstore with an immediate rollback path. This is materially riskier than the app-level experiments and should be a deliberate, separate decision.

## Patch iterations 2 and 3 (also rolled back)

Key additional RE findings:

- `m_getPictureSizeList` @`0x23760c` selects the supported-picture-size table from the GM2 sensor static info based on `getSamsungCamera()`, config mode17/27, config value 45, and finally `getRemosaicCaptureMode()` (bool field at `this+289`; getter @`0x1ba6c0` = `ldrb w0,[x0,#289]`, setter @`0x1bee1c`). With remosaicCaptureMode true it uses the remosaic tables (`sensor+2624`/`2656`-range, counts at `+0xa28`/`+0xa30`).
- `m_checkRemosaicCapture` @`0x1f9174`: entry shortcut when `getRemosaicCaptureMode()` is already true -> result 1 (remosaic processing, frame type 18/19). Otherwise requires `isSupportRemosaicCapture()`, tetra==2 and operMode!=0, or the Samsung+mode29+RAW-stream path, or MF-remosaic support. Only two call sites set the mode: here and `m_captureStreamThreadFunc`.
- The 8000->1920 downgrade happens before `checkPictureSize` (its log already shows the converted 1920x1080 as the "new" size), inside the stream-enumeration/conversion path (`m_enumStreamInfo` -> `createStream` -> internal stream sizing from the parameters picture-size state). No size comparisons exist in `m_enumStreamInfo`; the internal stream size comes from the parameters state selected by the lists above.

Patch 2 (`getSamsungCamera()=1` only, MD5 `09003cf3...`): normal Aperture preview/capture unaffected, device stable — but the harness still produced **1920x1080**. The Samsung lists alone do not include/allow the 8000 JPEG stream in this configuration.

Patch 3 (patch 2 + `getRemosaicCaptureMode()=1` always, MD5 `3f769104...`): normal Aperture preview still fine, but the harness capture now goes down the remosaic path (`isRemosaicCapture(1)`, `PIPE_REMOSAIC_REPROCESSING`, `m_selectBayer reprocessingBayerMode(1)`) and then fails: `Failed to get remosaic frame` (assert), provider restarts. The remosaic reprocessing pipeline expects a full-resolution Bayer frame from the sensor, but the configured stream/sensor mode is still the downgraded one — forcing the capture-mode flag without fixing the upstream stream/sensor configuration is inconsistent.

Both patches were removed again (module delete flag + reboot). Verified after rollback: stock MD5 `14a8490731b4b2c09510d0bfd9feb8af` restored, no 48mp modules present, Aperture opens and previews normally, provider PID stable.

## Honest status / الحالة بصراحة

- App-level routes: all blocked by the Samsung-framework gate (documented above).
- HAL flag-forcing patches: patch 1 -> kernel panic (hung ISP); patch 3 -> remosaic frame failure + provider restart. The flags are not the root cause; the root cause is the upstream stream/sensor conversion in `m_enumStreamInfo`, which still needs precise RE before any further patch attempt. Each additional HAL experiment risks another ISP hang/panic cycle on the user's daily device.
- Remaining theoretical routes: (a) pinpoint and patch the exact conversion in `m_enumStreamInfo`/`ExynosCameraStream` sizing, gated on exactly 8000x6000 requested, with sensor mode + stream format kept consistent; (b) transplant the Samsung framework jars (`semextendedformat`, `secimaging`, permission XMLs, `cameradata`) and run stock SamsungCamera; (c) stop here with this documented analysis. Routes (a) and (b) both need a fresh, explicit go-ahead given the panic already observed.

## Discriminator experiment: who substitutes the size? (framework, not HAL)

New evidence gathered with the harness on the stock HAL:

- HAL `configureStreams` entry logs already show the second stream as **1920x1080** (`list_index 1 ... size 1920x1080`, `m_setStreamInfo ... w(1920),h(1080)`), and `ExynosCameraStream::getSize()` reads width/height straight from the `camera3_stream` struct it was handed. No code in `m_enumStreamInfo`/`m_setStreamInfo` stores to the stream's width/height fields.
- Requesting the same 8000x6000 size as **RAW_SENSOR (format 32)** instead of JPEG makes session configuration fail immediately (`onConfigureFailed`) with **no HAL configure logs at all** — i.e. the request is rejected/substituted in the framework/cameraserver layer before the HAL ever sees it. JPEG gets silently substituted to a supported size (1920x1080); RAW gets rejected.
- Conclusion: on this GSI, the AOSP cameraserver builds its supported-stream map from the *standard* `android.scaler.availableStreamConfigurations` (max 4000x3000) and does not merge Samsung's vendor `samsung.android.scaler.availablePictureStreamConfigurations` (which contains `[33 8000 6000]` and `[32 8000 6000]`). Samsung's stock cameraserver/framework does merge those vendor configs — that's the missing piece, and it's in `libcameraservice.so` territory (`android::camera3::StreamConfiguration::getStreamConfigurations`, `SessionConfigurationUtils::convertToHALStreamCombination`), not in the HAL.

Revised route ranking:

1. **Patch `libcameraservice.so`** (pulled from device, 2.8 MB, symbols present) so the stream-configuration map also accepts the vendor 8000x6000 JPEG config (or force-passes that one size), combined with the already-proven-safe HAL patch 2 (`getSamsungCamera()=1`) and possibly patch 3's remosaic-mode getter. Userspace-only risk (cameraserver crash loop at worst, recoverable by removing the module; no ISP hang expected from the cameraserver side). This is the most direct route now.
2. Framework-jar transplant for stock SamsungCamera — still deep, and its own session creation would hit the same AOSP cameraserver substitution unless Samsung's jars also replace the validation logic.
3. Stop here with the full analysis documented.

## Patch 4/5: cameraserver gate found — 48MP WORKING

Discriminator experiments localized the size substitution to the framework/cameraserver layer (HAL logs already showed 1920x1080 at `configureStreams` entry; a RAW_SENSOR 8000x6000 request was rejected before any HAL log appeared, while JPEG was silently substituted). No HAL code stores into the stream width/height fields.

In `libcameraservice.so` (pulled from the device), `SessionConfigurationUtils::roundBufferDimensionNearest` @`0x25ef68` is the substitution point: it looks up the requested (format,w,h) in the standard stream-configuration map; on a miss it falls back to the closest supported size with **width ≤ 0x780 (1920)** (euclid distance), unless caller flag arg8 is true (then, for formats `0x21`/`0x23`, it keeps the requested size and logs a warning). Its only caller is the surface-creation path in `SessionConfigurationUtils` (call site `0x25fba8`, gated by `isPublicFormat`), which is how our 8000x6000 request became 1920x1080 before the HAL ever saw it.

- **Patch 4** (cameraserver NOP at `0x25f17c` — `tbz w25,#0` for formats 0x21/0x23 -> `nop`, i.e. always keep requested size; plus HAL patch 3 = Samsung flag + forced `getRemosaicCaptureMode()=1`): **48MP capture worked** (8000x6000, 25.5 MB), but normal Aperture captures also entered the remosaic section (`skip FD in Remosaic capture section` per frame) and no normal photo file was produced — the forced remosaic-capture-mode getter is too global. Rolled back.
- **Patch 5 (final, installed)** (same cameraserver NOP + HAL **Samsung flag only**): 48MP capture works through the natural HAL checks (`checkRemosaicOperMode` table match -> operMode 3; `isSupportRemosaicCapture` passes with Samsung flag + default config mode6/modeValue19), normal Aperture 12MP capture works, app 12MP mode works, no reboots. Verified repeatedly on the same boot.

Final installed combination (module `a21s_48mp_patch5`, zip MD5 `e28558e7611b159c419f34869a8a461a`):

| File | Patch | Stock MD5 -> patched MD5 |
|---|---|---|
| `/system/lib64/libcameraservice.so` | @`0x25f17c`: `tbz w25,#0,...` (`0x36000179`) -> `nop` (`0xd503201f`) | `28949268...` -> `289f36ba...` |
| `/vendor/lib64/libexynoscamera3.so` | @`0x233f4c` `getSamsungCamera()`: `ldrb w0,[x0,#1065]` -> `mov w0,#1` | `14a84907...` -> `09003cf3...` |

Plus the `Camera48` app (`apps/Camera48.apk`, MD5 `36a9bc6a07ed65c6850d23c3e4405d69`) requesting the 8000x6000 JPEG stream with session+capture vendor keys (`dynamicShotHint=8`, `dynamicShotExtraInfo=0`, `dynamicShotDeviceInfo=0`, `capturePhysicalId=0`). Verified outputs: 48MP JPEG 8000x6000 (~24-26 MB) in `DCIM/Camera48/`, 12MP JPEG 4000x3000 in the same folder and via Aperture. Sample photo kept as `sample-48mp.jpg`.

## Generalization to the whole system (tested)

Patch5 itself is system-wide: it patches `libcameraservice.so` (all camera clients) and the HAL config flag (all camera opens), not any app.

Discriminator run: the `CamTest48` harness with **all Samsung vendor keys disabled** (`--ei nokeys 1`, plain Camera2 8000x6000 JPEG request, stock otherwise) still produced a genuine **8000x6000** JPEG (9.6 MB, EXIF make `samsung` model `SM-A217F`) under patch5. So any app that *requests* 8000x6000 gets real full-resolution output today; the Samsung keys only select the remosaic reprocessing path (25 MB output with keys vs 9.6 MB direct ISP output without).

What is *not* generalized yet: other camera apps (Aperture, GCam builds, OpenCamera) build their resolution menus from the **standard** `android.scaler.availableStreamConfigurations`, which still tops out at 4000x3000 — the 8000x6000 entries exist only under the vendor tag `samsung.android.scaler.availablePictureStreamConfigurations`. Those apps therefore never offer/request 48MP. Exposing it there needs one more patch layer: make the HAL metadata conversion also merge the vendor 8000x6000 configs into the standard stream-configuration map (or add the entries there) in `libexynoscamera3.so`. With patch5 underneath, that should be sufficient for any Camera2 app to offer and use 48MP without Samsung keys (at direct-ISP quality, like the nokeys test).

## Patch 6-9: standard-list generalization (done, verified)

- Patch 6 (NOP the max-size filters in loop 6 of `m_createScalerAvailableStreamConfigurationsOutput`): no effect — the 8000 entry is not in that loop's table.
- Patch 6a (redirect loop 6 to the vendor builder's T3 table): 8000 appeared in the standard list, but the list lost the original smaller JPEG sizes and gained other sensors' sizes (ultrawide/macro entries in the main camera's list). Rolled back.
- Patch 7 (force the function's tail entry, format changed 32->33): the tail size fields for GM2 are 4000x3000 (max picture size), so it only added a duplicate 4000x3000. The alternate field pair contains -1.
- **Patch 9 (final, installed)** = patch5 (cameraserver NOP + `getSamsungCamera()=1`) + tail entry forced with constant pointers to the sensor mode table pair at file offset `0x71260` (8000, 6000): in `m_createScalerAvailableStreamConfigurationsOutput`, at `0x1791a0` NOP the `tbz` bit4 gate, at `0x1791a8` change the format global offset `0x678`(32) -> `0x670`(33), and at `0x1791c0..0x1791d0` replace the two `csel` size-field selections with `adrp/add` pointing x1/x20 at the (8000,6000) constants (x0 restored to the vector before the width add). Result: standard `availableStreamConfigurations` gains exactly one entry `[33 8000 6000]` per camera (also front/ultrawide — cosmetic, documented), all existing entries preserved. HAL patched MD5 `6105ee65...`, module zip MD5 `a1f057e9...`.

Verified on device with patch9:

- `dumpsys media.camera`: standard list for camera 0 ends with `[33 8000 6000 OUTPUT]`, 48 entries total.

## Patch 10 (final): gate the advertised entry to the GM2 main camera

Patch 9's tail entry was unconditional, so front/ultrawide lists also advertised 8000x6000 (selecting it there fails at capture — the user confirmed this on the front camera). Patch 10 keeps patch 9 and adds a gate at the tail-entry site in `m_createScalerAvailableStreamConfigurationsOutput`: at `0x1791a0` the forced-entry block now starts with `ldr w8,[x11,#2588]` (`tetraSensorType` of the sensor info in x11) / `cmp w8,#2` / `b.ne skip`, i.e. the 8000x6000 entry is only appended for tetra sensors (GM2 main). The format-pointer setup was moved into the freed slots (`adrp/add x1` at `0x1791ac/0x1791b0`, `mov x0,x19` at `0x1791b4`, dead `ldrb` replaced by `mov x20,x11` at `0x1791bc`), verified by disassembly.

Verified on device with patch10 (module `a21s_48mp_patch10`, zip MD5 `144a8dea8e4d6edd4ddbb2f8440e9fdc`, HAL MD5 `9e344c1a...`):

- `dumpsys media.camera`: camera 0 standard list has `[33 8000 6000]` (48 entries); the other four camera blocks have no 8000 entry.
- Camera48 (bundled priv-app, with reopen-on-error recovery): 48MP capture OK (8000x6000, ~29 MB), preview stable after capture.
- Aperture: back preview/capture OK, front camera flip + preview OK. No reboots across the whole patch10 session.
- **Stock OpenCamera (unmodified, already installed on the phone)** lists `8000 x 6000 (4:3, 48MP)` at the top of its resolution picker and captures genuine 8000x6000 JPEGs (5.9 MB at quality 90) into `DCIM/OpenCamera/` — no Samsung keys involved (direct-ISP path, like the nokeys harness test).
- Camera48 app (now bundled in the module as priv-app, with a reopen-on-error recovery fix for the HAL dropping the device a few seconds after a remosaic capture): 48MP capture OK (8000x6000, ~25-32 MB with remosaic pipeline), 12MP mode OK.
- Aperture: preview and normal 4000x2250 capture OK; no reboots across all tests (same boot).


