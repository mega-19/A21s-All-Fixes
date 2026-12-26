# A21s Audio Tuner / ضبط صوت A21s (Android 13 / Pixel Experience GSI — SM-A217F)

Magisk module + app to tune media volume: loud mid-range curve, per-output gains, and a saved volume level per app.  
موديول Magisk + تطبيق لضبط صوت الميديا: منحنى أعلى في المنتصف، وضبط لكل مخرج صوت، ومستوى محفوظ لكل تطبيق.

## Install / التركيب
1. Flash `a21s_audio_tuner-v1.zip` in Magisk and reboot.  
   ثبّت `a21s_audio_tuner-v1.zip` من Magisk ثم أعد التشغيل.
2. The app **A21s Audio Tuner** installs itself with the module (`/system/priv-app/AudioTuner/AudioTuner.apk`). Needs root (su) on first run.  
   التطبيق **A21s Audio Tuner** بيتثبت لوحده مع الموديول. محتاج روت (su) في أول تشغيل.

MD5 (v1, current): `b97949464f9eca315af7c85bf7f880f4`

## What it controls (verified by on-device mic measurement) / بيتحكم في إيه (مقاس فعليًا بميكروفون الجهاز)
| Slider / الشريط | Real control / التحكم الحقيقي | Stock / الافتراضي | Range / النطاق |
|---|---|---|---|
| منحنى الصوت (Volume curve) | `default_volume_tables.xml` media curve | stock | 0% = stock, >0 = loud curve |
| السماعة الخارجية (Loudspeaker) | ABOX **Speaker Volume** (speaker amp) | 118 | 0..167 (≈ +11.8 dB at 167 vs stock) |
| السماعة الداخلية (Earpiece) | DAC Gain (handset) | 150 | 100..220 |
| السماعة السلكية (Wired headset) | DAC Gain (headset) | 137 | 100..220 |

> DAC Gain does **not** reach the speaker amp (measured), which is why the
> speaker slider drives `Speaker Volume` in `mixer_paths.xml` (`dev-speaker`)
> instead. Persisted in `/data/adb/a21s_audio_tuner.conf`, reapplied at boot
> by the module (`apply.sh` via `service.sh`). Restoring defaults sets
> speaker back to 118.

## Per-app volume / صوت كل تطبيق
- PerApp screen → **إضافة تطبيق** (FAB) → search/list of openable apps → tap to add.  
  شاشة التطبيقات ← **إضافة تطبيق** (الزرار العائم) ← بحث/قائمة التطبيقات القابلة للفتح ← دوس على التطبيق.
- Tap an added app → edit its level (0..25) / balance / bass / treble → حفظ.  
  دوس على أي تطبيق مضاف ← عدّل مستواه (0..25) / التوازن / الباس / التريبل ← حفظ.
- Saved to `/data/adb/perapp.conf` (`pkg=level,balance,bass,treble`); the root daemon `perapp.sh` applies the level whenever that app is foregrounded.  
  بيتحفظ في `/data/adb/perapp.conf`؛ وخدمة الروت `perapp.sh` بتطبّق المستوى أول ما التطبيق ييجي في المقدمة.
- **استعادة الكل للافتراضي** clears all per-app settings.  
  **استعادة الكل للافتراضي** بيمسح كل ضبط التطبيقات.

## Source layout (`source/`) / هيكل السورس
- `gradle-app/` — the app (Gradle, AGP 8.3.2, Material Components 1.12.0 / Material 3, AppCompat). Build: `gradlew --offline --no-daemon assembleRelease` (signed with the shared test keystore, alias `testkey`). Build notes: needs `android.useAndroidX=true`; caches may need version pinning (see `app/build.gradle` resolutionStrategy).  
  التطبيق (Gradle + Material 3). البناء: `gradlew --offline --no-daemon assembleRelease`.
- `module/a21s_audio_tuner/` — Magisk module (module.prop, apply/service/perapp scripts, stock+loud volume tables, the built APK as priv-app).  
  موديول Magisk (سكربتات التطبيق والخدمة، جداول الصوت، والـAPK كـpriv-app).
- `backup/` — loud `default_volume_tables.xml` copy.  
  نسخة من جدول الصوت الأعلى.

## Uninstall / الإزالة
Remove the module in Magisk (its `uninstall.sh` restores the stock curve, speaker-amp gain 118 and DAC gains) or restore defaults from the app.  
احذف الموديول من Magisk (الـ`uninstall.sh` بيرجّع المنحنى الستوك وكسب السماعة 118 وقيم DAC) أو استعد الافتراضي من التطبيق.
