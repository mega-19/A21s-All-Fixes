# A21s All Fixes

All projects here target the **Samsung Galaxy A21s (SM-A217F)** on **PixelExperience Plus 13 (Treble GSI)**. Each project lives in its own folder — take only what you need, no combined bundle.

كل المشاريع دي خاصة بـ **Samsung Galaxy A21s (SM-A217F)** على روم **PixelExperience Plus 13 (Treble GSI)**. كل مشروع موجود لوحده في فولدره — خد اللي يناسبك بس من غير أي زيب مجمّع.

## Projects / المشاريع

| Project / المشروع | Description / الوصف | Download / التحميل |
|---|---|---|
| **Call Recording / تسجيل المكالمات** | Current call-recording fix on Google Dialer 247 (pixel247) / حل تسجيل المكالمات الحالي على Google Dialer 247 (pixel247) | [`projects/call-recording-fix/`](projects/call-recording-fix/) |
| **Face Unlock / فتح الوجه** | Face Unlock fix via `FaceConfigA21s.apk` (`sensorId 1008`) / إصلاح Face Unlock عبر `FaceConfigA21s.apk` (`sensorId 1008`) | [`projects/face-unlock-fix/`](projects/face-unlock-fix/) |
| **Treble Settings / إعدادات Treble** | Correct Treble settings for the A21s (camera/audio/bluetooth) / إعدادات Treble الصحيحة بتاعة A21s (كاميرا/صوت/بلوتوث) | [`projects/treble-settings-fix/`](projects/treble-settings-fix/) |
| **FM Radio / راديو FM** | FM radio via the S610 tuner through the stock HAL (app 2.8, fixed `SIFM4/NSRC4/SPDY` audio route) / راديو FM بشريحة S610 عبر HAL الستوك (تطبيق 2.8 + مسار صوت مصحح SIFM4) | [`projects/fm-radio/`](projects/fm-radio/) |
| **Audio Fix / إصلاح الصوت** | Restores the stock mixer files from the official ROM (undoes manual edits that broke audio) / استعادة ملفات الميكسر الأصلية من الروم الرسمي (إصلاح تعديلات يدوية كسرت الصوت) | [`projects/audio-fix/`](projects/audio-fix/) |
| **WiFi ADB Keeper / الحفاظ على ADB الواي-فاي** | Keeps ADB over Wi-Fi alive without a USB cable (survives USB/OTG flips and reboots) / يخلي ADB على الواي-فاي شغال دايمًا من غير كابل USB (بيتحمل فصل الـUSB/OTG والريبووت) | [`projects/wifi-adb-keeper/`](projects/wifi-adb-keeper/) |
| **VoLTE (IMS) / تشغيل المكالمات الصوتية** | VoLTE via the Phh IMS stack — **paused and rolled back from the device**, source/docs kept for reference / تشغيل VoLTE بستاك Phh IMS — **متوقف مؤقتًا ومتراجع عنه من الجهاز**، السورس والتوثيق للمرجعية | [`projects/a21s-ims-port/`](projects/a21s-ims-port/) |
| **RD9700 Ethernet / إيثرنت USB** | USB 2.0 Ethernet dongle driver (CoreChip RD9700) — full build + diagnosis / تعريف محوّل إيثرنت USB (CoreChip RD9700) — بناء وتشخيص كامل | [`projects/rd9700-ethernet/`](projects/rd9700-ethernet/) |
| **48MP Camera / كاميرا 48 ميجا** | Genuine 8000×6000 capture on the stock HAL (cameraserver + HAL binary patches, bundled Camera48 app; works in OpenCamera too) — **experimental** / تصوير فعلي 8000×6000 على الـHAL الأصلي (باتشات cameraserver وHAL + تطبيق Camera48 مدمج؛ شغال في OpenCamera كمان) — **تجريبي** | [`projects/48mp-camera/`](projects/48mp-camera/) |
| **Quick Glance Off / إيقاف النظرة السريعة** | Disables At a Glance (`smartspace=0`), hides the launcher date header, and frees the top row for shortcuts (patched NexusLauncher overlay) / إيقاف النظرة السريعة + إخفاء تاريخ اللانشر وتحرير الصف العلوي للشورت كت (أوفرلاي لانشر معدل) | [`projects/quick-glance-remover/`](projects/quick-glance-remover/) |

> **Note / ملحوظة:** There is no combined bundle anymore. Install each project on its own from Magisk (or recovery where provided) — see that project's folder for install and verification steps.  
> مفيش زيب مجمّع بعد كده. كل مشروع بيتركّب لوحده من Magisk (أو الريكفري إن وجد) — شوف فولدر المشروع نفسه للتثبيت والتحقق.

The full Arabic guide for the core fixes is in [`README-AR.txt`](README-AR.txt).  
الدليل العربي الكامل للإصلاحات الأساسية في [`README-AR.txt`](README-AR.txt).

---

## Baseline / البيانات الأساسية

| Item / العنصر | Value / القيمة |
|---|---|
| Device / الجهاز | Samsung Galaxy A21s — `SM-A217F` / `a21s` / `a21snsxx` |
| SoC / المعالج | Exynos 850 (arm64-v8a) |
| ROM / الروم | `PixelExperience_Plus_arm64-ab-13.0-20230914-UNOFFICIAL.img` |
| ROM version / إصدار الروم | PixelExperience Plus / Android 13 / Treble GSI (`TQ3A.230805.001`) |
| Root / الروت | Magisk v31.1 (Boot Patch — `/debug_ramdisk/magisk`) |
| Dialer / تطبيق الاتصال | Google Dialer `247.0.1016877637-pixel` — `versionCode=20245848` |
| Patched dialer MD5 / MD5 الديالر المعدّل | `afda7acfc72a8c6bcfae6470b1a86ffe` |
| service.sh MD5 | `6403dc9f93541545fc0f881feac65bf8` |
| Face overlay MD5 | `4aa9952af09c0049239c92340f72794c` (23754 bytes) |
| Camera HAL MD5 | `14a8490731b4b2c09510d0bfd9feb8af` (stock; the experimental `48mp-camera` patch10 overlays a patched copy, MD5 `9e344c1ac49540246bc74c3571a0a96f`) / الستوك؛ باتش `48mp-camera` التجريبي بيضيف نسخة معدّلة كـoverlay |

### Props after install (depending on enabled projects) / الخصائص بعد التركيب (حسب المشاريع المفعّلة)

```
persist.sys.phh.caf.audio_policy=0
persist.sys.phh.disable_audio_effects=1
persist.bluetooth.a2dp_offload.disabled=true
persist.bluetooth.bluetooth_audio_hal.disabled=false
persist.bluetooth.system_audio_hal.enabled=true
persist.sys.bt.esco_transport_unit_size=16
persist.sys.phh.samsung.camera_ids=false
persist.sys.phh.include_all_cameras=true
com.google.android.dialer|2        # Play auto-update = 2 (disabled / متوقف)
STREAM_ALARM: Min: 1 / Max: 7
Face: sensorId 1008 / CustomFaceProvider
```

---

## ⚠️ Warnings / تحذيرات

- Do not delete `/vendor/overlay/FaceConfigA21s.apk` — it's the Face Unlock fix.  
  متحذفش `/vendor/overlay/FaceConfigA21s.apk` — ده إصلاح Face Unlock.
- Do not force-stop or battery-restrict TrebleApp.  
  متعملش force-stop أو battery restriction لـ TrebleApp.
- `Alternate audio policy` must stay OFF (`key_samsung_alternate_audio_policy=false`).  
  `Alternate audio policy` لازم يفضل OFF.
- The current camera properties (`camera_ids=false`, `include_all_cameras=true`) are part of the baseline — don't change them. The only camera patch in this repo is the **experimental** `48mp-camera` project (opt-in, binary patches to cameraserver/HAL libraries; read its README warnings before flashing).  
  خصائص الكاميرا الحالية جزء من الأساس — متغيرهاش. باتش الكاميرا الوحيد في الريبو هو مشروع `48mp-camera` **التجريبي** (اختياري، باتشات ثنائية لمكتبات cameraserver والـHAL؛ اقرأ تحذيراته قبل التثبيت).
- The VoLTE project (`a21s-ims-port`) is **paused and rolled back** — its zip/source are for reference only; don't flash it unless you want to resume that work.  
  مشروع الـVoLTE (`a21s-ims-port`) **متوقف ومتراجع عنه** — الزيب والسورس للمرجعية فقط، متثبّتوش إلا لو عايز تستأنف الشغل.
- The Quick Glance project (`quick-glance-remover`) overlays a **re-signed** NexusLauncher APK (signed with a local key, not Google's) — it boots and works on this ROM, but signature-level permissions are a risk to watch; removing the module + reboot restores the stock signed launcher.  
  مشروع النظرة السريعة (`quick-glance-remover`) بيتركّب كأوفرلاي لانشر Nexus **معاد توقيعه** (بمفتاح محلي مش مفتاح جوجل) — شغال على الروم دي، بس أذونات الـsignature-level خطر لازم متابعته؛ إزالة الموديول + ريبووت بترجّع اللانشر الأصلي الموقّع.
- After a Format Data, modules install from each project's zip on first boot — but Magisk must still be flashed too.  
  لو عملت Format Data، الموديولات تتنصب من زيب كل مشروع في أول إقلاع — بس لازم تفلش Magisk كمان.

---

Made by **HMK** © 2026.  
صُنع باسم **HMK** © 2026.
