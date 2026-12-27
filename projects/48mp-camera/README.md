# A21s 48MP Camera Unlock (project) / مشروع فتح تصوير 48 ميجا

Goal: enable genuine 48-megapixel still capture from the main (ISOCELL GM2) sensor on the Samsung Galaxy A21s (SM-A217F, Exynos 850) running PixelExperience 13 GSI, without replacing the ROM with a OneUI build.
الهدف: تشغيل تصوير 48 ميجابيكسل فعلي من الكاميرا الرئيسية (ISOCELL GM2) على Samsung Galaxy A21s (SM-A217F، Exynos 850) شغال PixelExperience 13 GSI، من غير ما نبدّل الروم لنسخة OneUI.

## Screenshots / لقطات الشاشة

| 48MP capture (8000×6000, downsized preview) / لقطة 48MP (معاينة مصغرة) |
|---|
| ![48MP sample](images/sample-48mp-preview.jpg) |

Full-resolution sample on the device: `DCIM/Camera48/` (local copy: `sample-48mp.jpg`, 25 MB, not in git).

## Status: WORKING (verified on device) / الحالة: شغال وتم التحقق على الجهاز

Genuine **8000x6000** JPEGs are captured and saved to `DCIM/Camera48/` (verified: 25.6 MB files, `JPEG 8000x6000`), and normal 12MP capture (Aperture + the app's own 12MP mode) still works. No reboots/panics with the final combination.
تم تصوير وحفظ صور **8000x6000** حقيقية في `DCIM/Camera48/` (تم التحقق: ملفات ~25MB)، والتصوير العادي 12MP شغال طبيعي في Aperture وفي التطبيق نفسه. مفيش أي ريبووت أو panic مع التركيبة النهائية.

### How it works / إزاي بيشتغل

Three layers were blocking 48MP on the GSI; the module patches the first two, the app does the third:
فيه تلات طبقات كانت بتمنع الـ48MP، الموديول بيصلّح أول طبقتين والتطبيق التالتة:

1. **cameraserver** (`libcameraservice.so`): `roundBufferDimensionNearest` silently rounded any unsupported JPEG/YUV size down to the closest supported one (≤1920 wide). Patch: NOP the gate at `0x25f17c` so the requested size passes through to the HAL.
2. **HAL** (`libexynoscamera3.so`): `getSamsungCamera()` forced to 1 (8-byte patch), letting the HAL use its Samsung picture-size/stream paths — plus the standard scaler list now also advertises a `8000x6000` JPEG entry (tail-entry patch in `m_createScalerAvailableStreamConfigurationsOutput`), so **any** Camera2 app (verified with stock OpenCamera, unmodified) lists and captures 48MP. Apps that also set Samsung's dynamic-shot keys (our Camera48 app) additionally get the remosaic pipeline output.
3. **Camera 48MP app** (`apps/Camera48.apk`, bundled in the module as priv-app): requests the 8000x6000 JPEG stream with Samsung's dynamic-shot vendor keys (`dynamicShotHint=8` etc.), exactly like stock SamsungCamera does for a single remosaic shot.

Generalization verified: OpenCamera (unmodified, already on the phone) shows `8000 x 6000 (4:3, 48MP)` in its resolution picker and captures genuine 8000x6000 JPEGs; Aperture normal capture still works. The advertised entry is gated to the tetra (GM2) main camera only (patch10) — front/ultrawide lists no longer show 8000x6000, and front preview/capture work normally.

### Install / التركيب

1. Flash `a21s_48mp_patch10-v1.zip` (MD5 `144a8dea8e4d6edd4ddbb2f8440e9fdc`) in Magisk, reboot. (Upgrading from patch5/patch9: remove the old 48MP module first — different module ids would stack stale overlays.)
2. The **Camera48** app comes bundled in the module (`/system/priv-app/Camera48/`). Open it, grant camera permission, shoot in 48MP mode (toggle at bottom-left switches 12MP/48MP). The standalone `apps/Camera48.apk` (MD5 `3ce376bff3a91f607f907f30a573941a`) is the same app for manual installs.
3. Photos land in `DCIM/Camera48/`. Other camera apps (OpenCamera verified) can also select 8000x6000 now.

### Uninstall / الإزالة

Remove the module in Magisk and reboot — stock `libcameraservice.so` and `libexynoscamera3.so` come back automatically (the real partitions are never touched). The app can be uninstalled normally.

### Warnings / تحذيرات

- This is an experimental binary-patched module. Earlier, broader HAL patches caused a kernel panic (ISP hang) and broke normal capture; those versions were rolled back and are **not** to be used. Only patch5/patch9/patch10 are verified — patch10 is the current one.
- The cameraserver patch passes *any* unsupported JPEG/YUV size through to the HAL instead of rounding it down — apps requesting bogus sizes may now fail session configuration instead of being silently adjusted.
- A sample full-resolution photo from the device is kept as `sample-48mp.jpg` (25 MB).

Findings so far (from the device itself):
النتائج (من الجهاز نفسه):

- The vendor still runs the stock Samsung provider `vendor.samsung.hardware.camera.provider@4.0-service_64`; the HAL library is `libexynoscamera3.so` (+ `camera.exynos850.so` shim).
  الـvendor لسه شغال بروفايدر سامسونج الأصلي؛ ومكتبة الـHAL هي `libexynoscamera3.so`.
- Camera2 characteristics advertise a maximum still size of **4128x3096 (~12.8MP, binned)** for the main camera. There is **no 8000x6000 stream configuration**, hardware level is **LIMITED**, and there are no RAW/manual-sensor capabilities.
  خصائص Camera2 بتعلن أقصى حجم تصوير **4128x3096 (~12.8MP)** للكاميرا الرئيسية، ومفيش أي streamconfig بحجم **8000x6000**، ومستوى الـHAL **LIMITED** من غير RAW/manual.
- The HAL binary contains the GM2 sensor driver (`ExynosCameraSensorGM2*`) and Samsung-camera-specific paths (`m_checkSamsungCamera`, `setSamsungCamera`, `samsung.android.jpeg`), i.e. extra modes may be gated on the stock Samsung Camera app.
  باينري الـHAL فيه درايفر حساس GM2 ومسارات خاصة بتطبيق كاميرا سامسونج، يعني ممكن أوضاع إضافية تكون مقفولة على تطبيق سامسونج بس.

## Plan / الخطة

1. ✅ Extract the stock firmware partitions (`vendor`, `product`, `system`) from `magisk_patched-31100_4RYBY.tar` (Android 12 stock) on `G:` and compare the HAL libraries with the ones on the device (byte-identical).
2. ✅ Decompile/strings-scan the stock `SamsungCamera` app — found the vendor keys (`dynamicShotHint=8` etc.) and the vendor scaler stream configs advertising 8000x6000.
3. ✅ Minimal Camera2 harness experiments localized the blockers layer by layer: cameraserver size rounding -> HAL Samsung/remosaic gates.
4. ✅ Shipped: patch5 Magisk module (cameraserver NOP + HAL Samsung flag) + Camera48 app. Verified end-to-end (see Status above).

Full evidence and open questions: `ANALYSIS.md`.
الأدلة الكاملة والأسئلة المفتوحة: `ANALYSIS.md`.
