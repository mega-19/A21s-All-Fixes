# إصلاحات SM-A217F — A21s All Fixes

كل المشاريع دي خاصة بـ **Samsung Galaxy A21s (SM-A217F)** على روم **PixelExperience Plus 13 (Treble GSI)**. كل مشروع موجود لوحده في فولدره — خد اللي يناسبك بس من غير أي زيب مجمّع.

| المشروع | الوصف | التحميل |
|---|---|---|
| **تسجيل المكالمات** | حل تسجيل المكالمات الحالي على Google Dialer 247 (pixel247) | [`projects/call-recording-fix/`](projects/call-recording-fix/) |
| **Face Unlock** | إصلاح Face Unlock عبر `FaceConfigA21s.apk` (`sensorId 1008`) | [`projects/face-unlock-fix/`](projects/face-unlock-fix/) |
| **إعدادات Treble** | إعدادات Treble الصحيحة بتاعة A21s (كاميرا/صوت/بلوتوث) | [`projects/treble-settings-fix/`](projects/treble-settings-fix/) |
| **راديو FM** | راديو FM بشريحة S610 عبر HAL الستوك — تطبيق 2.8 + مسار صوت مصحح SIFM4 | [`projects/fm-radio/`](projects/fm-radio/) |
| **Audio Tuner** | موديول روت + تطبيق لضبط منحنى الصوت وسماعات الجهاز وصوت كل تطبيق لوحده | [`projects/audio-tuner/`](projects/audio-tuner/) |
| **Audio Fix** | استعادة ملفات الميكسر الأصلية من الروم الرسمي (إصلاح تعديلات يدوية كسرت الصوت) | [`projects/audio-fix/`](projects/audio-fix/) |
| **WiFi ADB Keeper** | يخلي ADB على الواي-فاي شغال دايمًا من غير كابل USB | [`projects/wifi-adb-keeper/`](projects/wifi-adb-keeper/) |
| **VoLTE (IMS)** | تشغيل VoLTE بستاك Phh IMS — **متوقف مؤقتًا ومتراجع عنه من الجهاز**، السورس والتوثيق للمرجعية | [`projects/a21s-ims-port/`](projects/a21s-ims-port/) |
| **RD9700 Ethernet** | تعريف محوّل إيثرنت USB (CoreChip RD9700) — بناء وتشخيص كامل | [`projects/rd9700-ethernet/`](projects/rd9700-ethernet/) |

> **ملحوظة:** مفيش زيب مجمّع بعد كده. كل مشروع بيتركّب لوحده من Magisk (أو الريكفري إن وجد) — شوف فولدر المشروع نفسه للتثبيت والتحقق.

الدليل العربي الكامل للإصلاحات الأساسية في [`README-AR.txt`](README-AR.txt).

---

## البيانات الأساسية

| العنصر | القيمة |
|---|---|
| الجهاز | Samsung Galaxy A21s — `SM-A217F` / `a21s` / `a21snsxx` |
| المعالج | Exynos 850 (arm64-v8a) |
| الروم | `PixelExperience_Plus_arm64-ab-13.0-20230914-UNOFFICIAL.img` |
| إصدار الروم | PixelExperience Plus / Android 13 / Treble GSI (`TQ3A.230805.001`) |
| Root | Magisk v31.1 (Boot Patch — `/debug_ramdisk/magisk`) |
| Dialer | Google Dialer `247.0.1016877637-pixel` — `versionCode=20245848` |
| Dialer المباتش MD5 | `afda7acfc72a8c6bcfae6470b1a86ffe` |
| service.sh MD5 | `6403dc9f93541545fc0f881feac65bf8` |
| Face overlay MD5 | `4aa9952af09c0049239c92340f72794c` (23754 bytes) |
| Camera HAL MD5 | `14a8490731b4b2c09510d0bfd9feb8af` (الأصلي — ما اتنعدلش) |

### الخصائص بعد التركيب (حسب المشاريع المفعّلة)

```
persist.sys.phh.caf.audio_policy=0
persist.sys.phh.disable_audio_effects=1
persist.bluetooth.a2dp_offload.disabled=true
persist.bluetooth.bluetooth_audio_hal.disabled=false
persist.bluetooth.system_audio_hal.enabled=true
persist.sys.bt.esco_transport_unit_size=16
persist.sys.phh.samsung.camera_ids=false
persist.sys.phh.include_all_cameras=true
com.google.android.dialer|2        # Play auto-update = 2 (متوقف)
STREAM_ALARM: Min: 1 / Max: 7
Face: sensorId 1008 / CustomFaceProvider
```

---

## ⚠️ تحذيرات

- متحذفش `/vendor/overlay/FaceConfigA21s.apk` — ده إصلاح Face Unlock.
- متعملش force-stop أو battery restriction لـ TrebleApp.
- `Alternate audio policy` لازم يفضل OFF (`key_samsung_alternate_audio_policy=false`).
- خصائص الكاميرا الحالية متلمسش (`camera_ids=false`, `include_all_cameras=true`). مفيش أي باتش كاميرا في الريبو ده.
- مشروع الـVoLTE (`a21s-ims-port`) متوقف ومتراجع عنه من الجهاز — الزيب والسورس للمرجعية فقط، متثبّتوش إلا لو عايز تستأنف الشغل.
- لو عملت Format Data، الموديولات تتنصب من زيب كل مشروع في أول إقلاع — بس لازم تفلش Magisk كمان.

---

صُنع باسم **HMK** © 2026.
