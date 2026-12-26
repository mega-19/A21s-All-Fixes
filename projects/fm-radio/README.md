# A21s FM Radio (S610) / راديو FM

Built-in FM radio on the Samsung Galaxy A21s (SM-A217F) running Pixel Experience 13 (GSI) — no Samsung framework port: the tuner is driven via V4L2 (`/dev/radio0`, RichWave S610), and the demodulated audio is captured from the stock audio HAL (`AudioRecord` source 1998) and played back by the app.  
تشغيل راديو FM الداخلي في Samsung Galaxy A21s (SM-A217F) على Pixel Experience 13 (GSI) من غير أي بورت لفريمورك سامسونج: الـtuner بيُقاد من V4L2 (`/dev/radio0`، شريحة RichWave S610)، والصوت المُفكَّك بيتسجّل من هال الصوت الأصلي (`AudioRecord` source 1998) وبيتشغّل من التطبيق.

## Screenshots / لقطات الشاشة

| Main screen / الشاشة الرئيسية | Settings / الإعدادات |
|---|---|
| ![FM main screen](images/fm-main.png) | ![FM settings](images/fm-settings.png) |
| Main screen in English (LTR) / الشاشة الرئيسية بالإنجليزية | Settings in day mode / الإعدادات بالوضع النهاري |
| ![FM main screen in English](images/fm-main-en.png) | ![FM settings in day mode](images/fm-settings-day.png) |

## Download & install / التحميل والتركيب

- `A21s-FM-Radio-v1.5.zip` — Magisk module (current build: app 2.8, fixed `SIFM4/NSRC4/SPDY` capture route, full EN/AR UI with RTL/LTR mirroring, working day/night themes and recordings list in Settings) / موديول Magisk (النسخة الحالية: تطبيق 2.8 + إصلاح مسار الالتقاط SIFM4 + واجهة EN/AR كاملة مع انعكاس الاتجاه وثيمات نهاري/ليلي شغالة وقائمة تسجيلات شغالة في الإعدادات)
- MD5: `d54e6ecf691a5fe678d11090dd1a0fe1`
- **Install / التركيب**: flash the zip from Magisk → Modules → Install from storage, then reboot. Open **A21s FM Radio** and grant root once.  
  ثبّت الزيب من Magisk ← Modules ← Install from storage، ثم أعد التشغيل. افتح تطبيق **A21s FM Radio** وامنحه صلاحية root مرة واحدة.
- Antenna = the wired headset cable (3.5mm) — reception is very weak without it.  
  الأنتينا = سلك السماعة السلكية (3.5mm) — من غير سماعة سلكية الاستقبال ضعيف جدًا.

## Features / المميزات

- **Raw audio**: no filtering/EQ/noise reduction; optional automatic gain (digital gain only, 0–15).  
  **صوت خام**: مفيش فلترة/EQ/تقليل تشويش — مع تكبير تلقائي اختياري (gain رقمي فقط، 0–15).
- **DAC Gain slider** (0–234, default 130 = stock value).  
  **سلايدر DAC Gain** ‏(0–234، الافتراضي 130 = قيم الستوك).
- Favorites ★, Favorites/Stations tabs, full auto scan, manual frequency entry.  
  مفضلة ★، تبويبات المفضلة/المحطات، بحث تلقائي كامل، إدخال تردد يدوي.
- **Radio recording** to WAV files in `Music/FM Radio/` with a recordings list and save-location choice.  
  **تسجيل الراديو** لملفات WAV في `Music/FM Radio/` مع ليست تسجيلات واختيار مكان الحفظ.
- Settings page (gear icon, top bar): audio & gain, recordings, language (auto/العربية/English), theme (auto/day/night), sleep timer (off → 120 min).  
  صفحة إعدادات (أيقونة الترس فوق): الصوت والتكبير، التسجيلات، اللغة (تلقائي/العربية/English)، المظهر (تلقائي/نهاري/ليلي)، ومؤقت النوم (مقفول → 120 دقيقة).
- Play/stop from the top power icon; background notification with a close action (dismissed automatically on stop).  
  التشغيل/الإيقاف من زر الطاقة العلوي؛ إشعار بالخلفية مع زر إغلاق (بيتقفل تلقائيًا عند الإيقاف).
- Full release notes: `RELEASE-v1.5.md`.  
  ملف الإصدار الكامل: `RELEASE-v1.5.md`.

## Notes / ملاحظات

- Default output on launch: wired headset (toggle manually to the loudspeaker via the top speaker icon).  
  الافتراضي عند فتح التطبيق: سماعة الأذن السلكية (بدّل يدويًا للخارجية من أيقونة السماعة فوق).
- RDS data (station name PS/RT) depends on the driver parser; on the current kernel most blocks are uncorrectable so the name often doesn't show (just `RDS`) — manual naming from the stations list is the practical workaround.  
  بيانات RDS (اسم المحطة PS/RT) بتعتمد على parser الدرايفر؛ على الكيرنل الحالي البلوكات أغلبها غير قابلة للتصحيح فالاسم مش بيظهر دايمًا (بيظهر `RDS` بس) — التسمية اليدوية من قائمة المحطات بديل عملي.
- Scan uses RMS audio energy (hardware seek is unreliable on this kernel) and takes ~3–4 minutes for a full 0.1 MHz sweep.  
  البحث بيستخدم طاقة صوت الـRMS (seek الهاردوير غير موثوق على الكيرنل ده) وبياخد ~3–4 دقايق للمسح الكامل بخطوة 0.1 MHz.
- The module never modifies the vendor partition; everything is runtime and removable by deleting the module.  
  الموديول لا يعدّل قسم vendor نهائيًا؛ كل شيء runtime وقابل للإزالة بحذف الموديول.

Full project source (app code, daemon, and scripts) is under `source/` in this folder.  
مصدر المشروع الكامل (كود التطبيق والـdaemon والسكربتات) في مجلد `source/` هنا.
