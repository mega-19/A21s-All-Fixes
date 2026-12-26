# Call Recording Fix / إصلاح تسجيل المكالمات

Call recording fix for the SM-A217F on Pixel Experience 13 (Treble GSI), on its own without the rest of the bundle.  
إصلاح تسجيل المكالمات لجهاز SM-A217F على Pixel Experience 13 (Treble GSI)، لوحده من غير باقي الباقة.

## What it does / اللي بيعمله

| Module / الموديول | Function / الوظيفة |
|---|---|
| `callrecording_pixel_247` | Google-signed Dialer 247 + bind-mount of the patched APK + muting the call-recording start/stop announcements + phenotype flags / Dialer 247 الموقّع من Google + bind-mount للـ APK المباتش + كتم إعلان بداية/نهاية التسجيل + phenotype flags |

## Which zip to use / أي زيب أستخدم؟

| Zip / الزيب | Use / الاستخدام |
|---|---|
| `CallRecordingFix-pixel247-magisk.zip` | **Current** — install from the Magisk app / **الحالي** — تركيب من تطبيق Magisk |
| `CallRecordingFix-pixel247-recovery.zip` | Install from recovery (TWRP / OrangeFox) / تركيب من الريكفري (TWRP / OrangeFox) |
| `CallRecordingFix-magisk.zip` | Older version / نسخة أقدم |
| `CallRecordingFix-recovery.zip` | Older version (recovery) / نسخة أقدم (ريكفري) |

> **Note / ملحوظة:** The former combined bundle was several modules in one file, so it could only be installed from recovery. The standalone zips here are single modules and install fine from Magisk (and recovery too).  
> الزيب الشامل كان 4 موديولات في ملف واحد فكان بيتركب من الريكفري بس، لكن الزيبات المنفردة هنا موديول واحد فبتتركب من Magisk عادي، ومن الريكفري برضه.

## Manual reapply / إعادة التطبيق يدويًا

`reapply_call_recording_fix_pixel247.ps1` — re-applies the fix (Dialer bind-mount) after a reset/update.  
`reapply_call_recording_fix_pixel247.ps1` — سكربت إعادة تطبيق الإصلاح (bind-mount الـ Dialer) لو حصل reset بعد تحديث.

The full Arabic guide for the core fixes is in [`README-AR.txt`](../../README-AR.txt) at the top of the repo.  
الدليل العربي الكامل للإصلاحات في [`README-AR.txt`](../../README-AR.txt) أعلى الريبو.
