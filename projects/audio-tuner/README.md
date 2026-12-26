# A21s Audio Tuner (Android 13 / Pixel Experience GSI — SM-A217F)

Magisk module + app to tune media volume: loud mid-range curve, per-output
gains, and a saved volume level per app.

## Install
1. Flash `a21s_audio_tuner-v1.zip` in Magisk and reboot.
2. The app **A21s Audio Tuner** installs itself with the module
   (`/system/priv-app/AudioTuner/AudioTuner.apk`). Needs root (su) on first run.

MD5 (v1, current): `b97949464f9eca315af7c85bf7f880f4`

## What it controls (verified by on-device mic measurement)
| Slider | Real control | Stock | Range |
|---|---|---|---|
| منحنى الصوت | `default_volume_tables.xml` media curve | stock | 0% = stock, >0 = loud curve |
| السماعة الخارجية | ABOX **Speaker Volume** (speaker amp) | 118 | 0..167 (≈ +11.8 dB at 167 vs stock) |
| السماعة الداخلية | DAC Gain (handset) | 150 | 100..220 |
| السماعة السلكية | DAC Gain (headset) | 137 | 100..220 |

> DAC Gain does **not** reach the speaker amp (measured), which is why the
> speaker slider drives `Speaker Volume` in `mixer_paths.xml` (`dev-speaker`)
> instead. Persisted in `/data/adb/a21s_audio_tuner.conf`, reapplied at boot
> by the module (`apply.sh` via `service.sh`). Restoring defaults sets
> speaker back to 118.

## Per-app volume (صوت كل تطبيق)
- PerApp screen → **إضافة تطبيق** (FAB) → search/list of openable apps → tap to add.
- Tap an added app → edit its level (0..25) / balance / bass / treble → حفظ.
- Saved to `/data/adb/perapp.conf` (`pkg=level,balance,bass,treble`); the
  root daemon `perapp.sh` applies the level whenever that app is foregrounded.
- **استعادة الكل للافتراضي** clears all per-app settings.

## Source layout (`source/`)
- `gradle-app/` — the app (Gradle, AGP 8.3.2, Material Components 1.12.0 /
  Material 3, AppCompat). Build: `gradlew --offline --no-daemon assembleRelease`
  (signed with the shared test keystore, alias `testkey`).
  Build notes: needs `android.useAndroidX=true`; caches may need version
  pinning (see `app/build.gradle` resolutionStrategy).
- `module/a21s_audio_tuner/` — Magisk module (module.prop, apply/service/
  perapp scripts, stock+loud volume tables, the built APK as priv-app).
- `backup/` — loud `default_volume_tables.xml` copy.

## Uninstall
Remove the module in Magisk (its `uninstall.sh` restores stock curve,
speaker-amp gain 118 and DAC gains) or restore defaults from the app.
