# Face Unlock Fix / إصلاح فتح القفل بالوجه

Face Unlock fix for the SM-A217F on Pixel Experience 13 (Treble GSI), on its own without the rest of the bundle.  
إصلاح Face Unlock لجهاز SM-A217F على Pixel Experience 13 (Treble GSI)، لوحده من غير باقي الباقة.

## What it does / اللي بيعمله

| Module / الموديول | Function / الوظيفة |
|---|---|
| `faceunlock_fix_a21s` | `/vendor/overlay/FaceConfigA21s.apk` via magic mount / `/vendor/overlay/FaceConfigA21s.apk` عبر magic mount |

> ⚠️ Do not delete `/vendor/overlay/FaceConfigA21s.apk` — it's the Face Unlock fix.  
> ⚠️ متحذفش `/vendor/overlay/FaceConfigA21s.apk` — ده إصلاح Face Unlock.

## Which zip to use / أي زيب أستخدم؟

| Zip / الزيب | Use / الاستخدام |
|---|---|
| `FaceUnlockFix-magisk.zip` | Install from the Magisk app / تركيب من تطبيق Magisk |
| `FaceUnlockFix-recovery.zip` | Install from recovery (TWRP / OrangeFox) / تركيب من الريكفري (TWRP / OrangeFox) |

## Files here / الملفات هنا

- `FaceConfigA21s.apk` — the original overlay file (MD5 `4aa9952af09c0049239c92340f72794c`) / ملف الـoverlay الأصلي
- `reapply_face_fix.ps1` — script to re-install the overlay manually / سكربت إعادة تركيب الـoverlay يدويًا

The full Arabic guide for the core fixes is in [`README-AR.txt`](../../README-AR.txt) at the top of the repo.  
الدليل العربي الكامل للإصلاحات في [`README-AR.txt`](../../README-AR.txt) أعلى الريبو.
