# Treble Settings Fix / إصلاح إعدادات Treble

Correct Treble settings for the SM-A217F on Pixel Experience 13 (Treble GSI): audio/bluetooth/camera props, TrebleApp settings, and disabling the Dialer auto-update.  
إعدادات Treble الصحيحة لجهاز SM-A217F على Pixel Experience 13 (Treble GSI): خصائص الصوت/البلوتوث/الكاميرا، إعدادات TrebleApp، وتعطيل تحديث Dialer التلقائي.

## What it does / اللي بيعمله

| Module / الموديول | Function / الوظيفة |
|---|---|
| `a21s_postboot_fix` | Correct Treble settings and audio/bluetooth/camera props, disables the Dialer auto-update on every boot — and retries until the screen is unlocked (FBE) / إعدادات Treble الصحيحة وخصائص الصوت/البلوتوث/الكاميرا وتعطيل auto-update بتاع Dialer في كل إقلاع — وبيعيد المحاولة لحد ما الشاشة تُفتح (FBE) |

Expected props after install / الخصائص المتوقعة بعد التركيب:

```
persist.sys.phh.caf.audio_policy=0
persist.sys.phh.disable_audio_effects=1
persist.sys.phh.samsung.camera_ids=false
persist.sys.phh.include_all_cameras=true
```

> The standalone zip `TrebleSettingsFix-magisk.zip` is the exact same `a21s_postboot_fix` module that shipped in the old combined bundle — install it from the Magisk app if you only need this fix.  
> الزيب المنفصل `TrebleSettingsFix-magisk.zip` هو نفس موديول `a21s_postboot_fix` بالحرف — ثبّته من تطبيق Magisk لو محتاج الإصلاح ده لوحده.

## Files here / الملفات هنا

- `TrebleSettingsFix-magisk.zip` — Magisk module ready to install from the app / موديول Magisk جاهز للتركيب من التطبيق
- `apply_treble_settings_a21s.ps1` — script to apply the settings manually over adb / سكربت تطبيق الإعدادات يدويًا عبر adb
- `treble_prefs_a21s.xml` — ready-made TrebleApp settings file / ملف إعدادات TrebleApp الجاهز

> ⚠️ Do not force-stop or battery-restrict TrebleApp, and keep `Alternate audio policy` OFF.  
> ⚠️ متعملش force-stop أو battery restriction لـ TrebleApp، و`Alternate audio policy` لازم يفضل OFF.

The full Arabic guide for the core fixes is in [`README-AR.txt`](../../README-AR.txt) at the top of the repo.  
الدليل العربي الكامل للإصلاحات في [`README-AR.txt`](../../README-AR.txt) أعلى الريبو.
