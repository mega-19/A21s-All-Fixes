# A21s VoLTE Project / مشروع VoLTE — نسخة كاملة (D:)

**EN summary:** VoLTE bring-up on the SM-A217F (PixelExperience Plus 13 GSI) by porting Samsung's IMS stack — the stock `com.sec.imsservice` relies on the native `imsd` daemon (PF_KEY/IPsec via `/dev/socket/imsd`), which doesn't start cleanly on a GSI. The work pivoted to the Phh IMS stack (`amikhasenko/ims` port) with extensive on-device fixes (codec negotiation to G.711 PCMA, audio routing, bearer loss analysis). **Status: PAUSED and fully rolled back from the device at the user's request** — this folder is the complete reference (zip + sources + analysis). The Arabic body below is the full project record.

**ملخص عربي:** تشغيل VoLTE على SM-A217F (PixelExperience Plus 13 GSI) ببورت طبقة IMS من سامسونج، والشغل اتحوّل لاحقًا لستاك Phh IMS مع إصلاحات كتير على الجهاز (تفاوض G.711، توجيه صوت، تحليل فقد حزم الـbearer). **الحالة: متوقف مؤقتًا ومتراجع عنه من الجهاز** — الفولدر ده المرجع الكامل (زيب + سورس + تحليل).

نسخة منظمة ومستقلة من مشروع تشغيل **VoLTE على Samsung Galaxy A21s (SM-A217F)**
اللي شغّال بـ **PixelExperience Plus 13 GSI**، عن طريق بورت طبقة IMS من ستوك OneUI 12.

- تاريخ النسخة: 2026-12-12
- مصدر النسخة: `D:\a21s_port` (نسخة كاملة بالملفات الوسيطة)
- الجهاز المرجعي: `RF8N70SJYQM` — SM-A217F / Exynos 850 / شاشة 720x1600
- الروم: PE Plus 13 GSI — `TQ3A.230805.001` / `treble_arm64_bvN-user` / SDK 33 / release-keys
- روت: Magisk **31.1 (31100)**

---

## 1) فكرة الحل (Architecture)

المشكلة الأساسية: الستاك الأصلي لسامسونج `com.sec.imsservice` (من OneUI 12) بيعتمد على
`imsd` — دايمون native بيتكلم **PF_KEY** مع الكيرنل عشان يبني IPsec SAs، والستاك بيبعتله
أوامره عبر **`/dev/socket/imsd`**.

على الـ GSI، `init` مش بيقرا ملفات `.rc` اللي بيحطها موديول Magisk في `/system/etc/init`
(لأن Magisk بيركّب ملفات الموديول بعد ما init خلص قراءة الـ rc). وكمان تشغيل `imsd`
بـ `ProcessBuilder` بيفشل، لأن الـ fork بيقفل الـ fd الموروث، و`imsd` بيرفض يشتغل
بـ "Bad file descriptor".

الحل ثلاثي الأجزاء:

1. **موديول `a21s_ims_port`** — يشيل `com.sec.imsservice` كـ priv-app، مع:
   - شيم لكلاسات فريمورك سامسونج الناقصة (shadow classes قبل كلاسات التطبيق).
   - إزالة `sharedUserId=android.uid.system` (الروم release-keys) → يشتغل بـ uid عادي `u0a172`.
   - whitelist لصلاحيات priv-app، وتحويل `protectionLevel` من `signatureOrSystem` لـ `normal`.
   - باتشات smali: تخطي TAPI، مزوّد RCS محلي، إرجاع `true` لـ VoPS على LTE/NR،
     وإصلاح `UserHandle.ALL` في `ImsServiceStub`/`ContextExt`.
2. **موديول `a21s_imsd_probe`** — يشغّل `imsd` الأصلي تلقائيًا عند البوت:
   - `ImsdExec2` (Java) يعمل `bind` على `/dev/socket/imsd`، يشيل `FD_CLOEXEC`،
     يحط `ANDROID_SOCKET_imsd=<fd>`، وبعدين `Os.execv()` — نفس أسلوب `init`، فالـ fd بيفضل صالح.
   - `service.sh` بيجهّز بيئة Android الناقصة (`ANDROID_ROOT`, `ANDROID_DATA`, `ANDROID_ART_ROOT`,
     `ANDROID_I18N_ROOT`, `ANDROID_TZDATA_ROOT`, `EXTERNAL_STORAGE`, `PATH`) ويشغّل
     `app_process /system/bin ImsdExec2` في loop إعادة تشغيل.
   - `post-fs-data.sh` بيعمل `magiskpolicy --live "permissive priv_app"` + قواعد إضافية
     (لأن `sepolicy.rule` مش بيتطبق على Magisk 31.1).
3. **إعدادات الشبكة** — IMS APN (قابل للرجوع بـ `content insert`)، ورول توجيه دائم
   `pref 15400 uidrange 10172-10172 iif lo lookup main`، وتعبئة `main` بمسارات `/128`
   لعناوين P-CSCF.

### ليه IPsec مهم
الشبكة (فودافون مصر) بترفض AKA من غير `Security-Client` + `Require: sec-agree`
بـ `ealg=aes-cbc`. الستاك بيعيد IPsec وبيبعت أوامر `ipsec add/del` لـ `/dev/socket/imsd`،
و`imsd` بيحوّلها لـ PF_KEY، فتظهر كـ `ip xfrm state` / `ip xfrm policy`.

---

## 2) اللي اشتغل فعليًا (Verified)

| خطوة | الحالة | الدليل |
|---|---|---|
| تشغيل ستاك IMS السامسونجي على GSI | ✅ | uid `u0a172`، `com.sec.imsservice` بيشتغل |
| IMS PDN + P-CSCF | ✅ | عناوين P-CSCF متغيرة على `rmnet` (`fc12/fc16/fc17/fc18:…`) |
| AKA (ISIM auth) | ✅ | `SimManager: getIsimAuthentication ... resultBytes.length: 49` |
| تشغيل `imsd` | ✅ | PID حي، بيبني SAs عبر PF_KEY |
| IPsec SAs | ✅ | 4/12/16 ESP SA في `ip xfrm state`، سياسات على منافذ 50600/6101 و50601/6100 |
| REGISTER | ✅ | `RegiMgr.log`: `onRegistered: RAT = 13, profile=VODAFONE EGYPT VOLTE, service=[mmtel]` |
| ثبات بعد reboot | ✅ | `a21s_imsd_probe` v2 بيشغّل `imsd` لوحده، والـ REGISTER بيرجع تلقائي |
| Auto-recovery | ✅ | بعد فقدان IMS service: `DEREGISTERING ... 200 OK` ثم `onRegistered` تلقائيًا (~24 دقيقة) |

## 3) اللي لسه ناقص (Open)

1. **مكالمة VoLTE صوتية حقيقية** — آخر مكالمات (333 و808) خرجت **GSM/CS** مش IMS
   (`callTechnologies: [GSM ]` من `dumpsys telecom`). محتاج اختبار **مكالمة واردة** على
   خط فودافون (LTE) مع مراقبة `RegiMgr.log` + `dumpsys telecom`.
2. **تكامل AOSP IMS/VoLTE PhoneAccount** — Telecom مش بيعرض IMS PhoneAccount،
   فالاختيار بيروح لـ `com.android.phone/TelephonyConnectionService`. ده سبب سقوط المكالمات
   على CS وعدم ظهور أيقونة VoLTE. (أي تعديل فريمورك/تليفوني عميق محتاج موافقة صريحة.)
3. **`SUBSCRIBE` reg-event بيرجع `708 Timer-F Timeout`** — على مسار SIP مش مغطى
   بسياسات IPsec الأربع. مش بيوقف REGISTER لكنه قائم.
4. **`permissive priv_app`** لسه مطلوب (avc denied على `socket_device:sock_file write`
   بسبب MCS) — حل مؤقت، والمطلوب قاعدة SELinux أدق.
5. **تجميع نهائي**: دمج `imsd` + `ims_port` + إعدادات الشبكة في موديول واحد نظيف
   قابل للإزالة، وتنظيف التعديلات المؤقتة، ثم نشر على GitHub.

تقديرات النجاح: الستاك+PDN+P-CSCF ≈ 99% — AKA 100% — SAs 100% — REGISTER 100% —
autostart 100% — **مكالمة VoLTE صوت ≈ غير مؤكد** (المكالمات بتروح CS).

---

## 4) محتويات المجلد

```
D:\A21s_VoLTE_Project\
├─ README.md                     ← الملف ده
├─ a21s_port\                    ← نسخة كاملة من مشروع العمل (713 MB, 13839 ملف)
│  ├─ module\a21s_ims_port\      ← موديول بورت الستاك (priv-app / shim / dex)
│  ├─ module\imsd_probe\         ← موديول تشغيل imsd
│  ├─ out\a21s_imsd_probe.zip    ← الزيب المبني (MD5 1DB88F9EDBDEE49930AF8FD865CC2CB5)
│  ├─ tools\                     ← patch_smali.py / gen_stubs.py / gen_module.py / … إلخ
│  ├─ build_install.ps1          ← بناء وتثبيت
│  └─ rebuild.ps1                ← -Deploy -Reboot -WaitSec
└─ solution\                     ← "فكرة VoLTE" مجمّعة لوحدها (مصغّرة ومفهومة)
   ├─ a21s_imsd_probe.zip        ← موديول imsd الجاهز
   ├─ launcher\
   │  ├─ ImsdExec2.java          ← المصدر المعلّق بالكامل
   │  └─ imsdexec2.dex           ← الـ dex المبني
   ├─ device\
   │  ├─ imsd                    ← بايناري imsd ستوك OneUI 12
   │  ├─ imsd.rc                 ← مرجع init الأصلي (غير مستخدم)
   │  ├─ service.sh              ← تشغيل imsd + بيئة Android + loop
   │  └─ post-fs-data.sh         ← magiskpolicy --live
   ├─ capture\
   │  └─ imsd_protocol_capture.txt ← صيغة أوامر ipsec add/del الملتقطة فعليًا
   └─ scripts\                   ← نفس أدوات البناء/الباتش
```

---

## 5) إعادة البناء والتثبيت

```powershell
# من داخل النسخة
cd D:\A21s_VoLTE_Project\a21s_port
powershell -ExecutionPolicy Bypass -File .\build_install.ps1
powershell -ExecutionPolicy Bypass -File .\rebuild.ps1 -Deploy -Reboot -WaitSec 90
```

- `A21S_KEEP_IPSEC=1` يمنع باتش تعطيل IPsec (المطلوب حاليًا — IPsec هو المسار الصح).
- بناء زيب الموديول لازم بـ **7-Zip** (مسارات `/` صحيحة):
  ```powershell
  & 'C:\Program Files\7-Zip\7z.exe' a -tzip out\a21s_imsd_probe.zip .\*
  ```
  `Compress-Archive` بيكتب backslashes وبيخرّب تثبيت Magisk.
- التثبيت على الجهاز:
  ```powershell
  C:\platform-tools\adb.exe push out\a21s_imsd_probe.zip /data/local/tmp/
  C:\platform-tools\adb.exe shell su -c "magisk --install-module /data/local/tmp/a21s_imsd_probe.zip"
  C:\platform-tools\adb.exe reboot
  ```

### بناء الـ launcher من المصدر
```powershell
javac -source 11 -target 11 -d cls ImsdExec2.java
jar cf exec2.jar -C cls ImsdExec2.class
java -cp D:\a21s_port\tools\bt\android-14\lib\d8.jar com.android.tools.r8.D8 --min-api 33 --output out exec2.jar
```

---

## 6) فحوصات سريعة على الجهاز

```powershell
$adb='C:\platform-tools\adb.exe'
& $adb shell "su -c 'pidof imsd; ip xfrm state | wc -l; ip xfrm policy | wc -l'"
& $adb shell "su -c 'tail -n 30 /data/vendor/ims/RegiMgr.log'"
& $adb shell "dumpsys telecom | findstr /i callTechnologies connectionService"
& $adb shell "dumpsys telephony.registry | findstr /i Vops"
```

- `RegiMgr.log` → `onRegistered` معناها الستاك مسجّل على الشبكة.
- `dumpsys telecom` → لو `callTechnologies: [GSM ]` يبقى المكالمة CS مش IMS.
- `dumpsys telephony.registry` → `LteVopsSupportInfo: mVopsSupport = 2` معناها الشبكة بتدعم VoLTE.

---

## 7) الرجوع / الإزالة (Rollback)

- إزالة موديول `imsd`: `adb shell su -c "touch /data/adb/modules/a21s_imsd_probe/disable"` ثم reboot،
  أو احذف المجلد `/data/adb/modules/a21s_imsd_probe` بالكامل.
- إزالة موديول البورت: `/data/adb/modules/a21s_ims_port` (بيرجّع الروم لحالته الأصلية في IMS).
- APN/مسارات IPv6/prefs تعديلات قابلة للرجوع ومُسجّلة في `a21s_port`.

---

## 8) قواعد ثابتة للمشروع (Do not break)

- الـ Dialer: Google-signed 247 مع bind-mount للـ patched `afda7acfc72a8c6bcfae6470b1a86ffe` — **متلمسش**.
- إعدادات Treble الحالية: `caf=0`, `eff=1`, `camera_ids=false`, `include_all_cameras=true`,
  Alternate audio policy **OFF** — **متلمسش**.
- `/vendor/overlay/FaceConfigA21s.apk` ممنوع حذفه.
- ممنوع تغيير خصائص الكاميرا أو HAL الأصلي `14a8490731b4b2c09510d0bfd9feb8af` بدون موافقة.
- ممنوع تثبيت تطبيقات كاميرا طرف ثالث أو فريمورك سامسونج/باتشات عميقة بدون موافقة صريحة.
- boot animation: نفس رسومات/لوجو الروم الأصلي متمركز — مرفوض أي تصميم جديد.
- أي تعديل IMS تجريبي لازم يكون قابل للرجوع مع نسخة احتياطية قبل التطبيق.

---

## 9) موديولات الجهاز الحالية

`a21s_bootanim_fix`, `a21s_postboot_fix`, `callrecording_pixel_247`,
`faceunlock_fix_a21s`, `zygisk-assistant`, `zygisk_lsposed`,
`a21s_ims_port`, `a21s_imsd_probe` (v2)

بيانات الاتصال: ICCID فودافون `8920022023399257556`، IMSI `602023399305748`،
IMEI `35236386-706391-0`، فودافون في Slot 0 (`subId=1`) ليتطابق مع بروفايل الستاك.

---

## 10) مصادر مهمة

- مشروع GitHub المنشور: `https://github.com/mega-19/A21s-AllInOne-Fix` (Release v2)
- زيب الإصلاحات الشامل: `A21s-AllInOne-Fix-v2.zip` (MD5 `5B553D1E09AD73AD918B4C5F0BC52D26`)
- موديول البوت أنيميشن: `a21s_bootanim_fix` v1.2 (MD5 `4eb3115df77e1c749f27893b13a39c25`)
- ستوك المصدر: `D:\a21s_stock_extract\ap\system.img` (منه اتاخد `imsd`)


---

## 11) تحديث 2026-12-16: التحول لستاك Phh IMS (الصوت اشتغل)

المسار السابق (جسر AOSP IMS داخل `com.sec.imsservice` يفوّض لستاك سامسونج)
وصل لمرحلة إشارة كاملة: تسجيل فودافون ناجح، مكالمات صادرة بـINVITE حقيقي
وواردة بجرس ورد — لكن **الصوت كان صامتًا تمامًا في الاتجاهين**، لأن محرك
ميديا سامسونج الأصلي (CP Audio Engine) بيتصل بالراوتر عبر سوكت RIL غير
موجود على الـGSI (`Connect_RILD: Connection refused`)، ولا يوجد بديل AP
داخل الستاك.

**الحل المطبق حاليًا (مثبت على الجهاز):** استبدال مزوّد الـIMS بستاك
`phhusson/ims` من فرع `amikhasenko/ims` (SW SIP/RTP كامل في الـuserspace،
مختبَر أصلًا على SM-A217F مع LineageOS):

- سورس العمل: `D:\A21s_VoLTE_Project\phh-ims\` (نسخة amikhasenko + تعديلاتنا)
- التثبيت: `system/priv-app/PhhIms/PhhIms.apk` داخل موديول `a21s_ims_port`
  (بدون `sharedUserId`/`coreApp`، بتوقيع test keystore + أذونات priv-app)
- الـoverride في `service.sh` بقى `me.phh.ims`، وباكج سامسونج
  `com.sec.imsservice` بيتعطّل بـ`pm disable` عند كل إقلاع (قابل للرجوع:
  `pm enable` + إعادة الـoverride لـ`com.sec.imsservice`)
- تعديلاتنا على كود Phh اللازمة لـPE13:
  - `querySupportedImsFeatures` override (قاعدة Android 13 فاضية)
  - إصلاح `initialize`: فحص فوري للحالة الجاهزة + استخدام
    `getSubscriptionIds(slot)` بدل الـstatic غير الموجود في API33
  - ترتيب `bindSocket` قبل `bind` في سوكتات UDP (EPERM على الـGSI)
  - حماية `getAllCellInfo` من الاستثناء + أذونات
    `INTERNET`/`CONNECTIVITY_USE_RESTRICTED_NETWORKS`/`MODIFY_PHONE_STATE`/`ACCESS_FINE_LOCATION`
- الميكسر: `mixer_paths_patched.xml` في جذر الموديول، يُنسخ للـ`/vendor`
  عند الإقلاع عبر remount (overlay/bind-mount من /data بيترفض من الـHAL).
  يشمل باتش `communication-*-mic` -> `route-ap-record` (من amik) +
  إعادة تعريف مسارات `incall_wb-*` بتوجيه AP.
- `sepolicy.rule`: أُضيف `permissive priv_app`.

**حالة الاختبار (2026-12-16):**
- تسجيل فودافون (60202) عبر Phh: REGISTER + AKA (USIM) + IPsec = `200 OK`
  ناجح، وحالة `READY` في الـresolver، و`xfrm=28` SA نشطة.
- **مكالمة واردة ناجحة بصوت فعلي في الاتجاهين** (من خط اتصالات على جهاز
  آخر): جرس + رد + محادثة ~28 ثانية مع تبديل سماعة/سبيكر، ورقم
  المتصل ظاهر، وإنهاء نضيف وحالة تسجيل مستقرة بعدها.
- مكالمة صادرة: الـINVITE يُرفض من الشبكة بـ`403 Forbidden` لغياب رصيد
  على خط فودافون (سلوك شبكة، مش الستاك) — تحتاج إعادة اختبار بعد الشحن.

**تراجع سريع لستاك سامسونج (عند الحاجة):**
`pm enable com.sec.imsservice` + `cmd phone ims set-ims-service -s 0 -f 1 -c com.sec.imsservice`
(الجسر والستاك ما زالا في الموديول كما هما).

---

## 12) تحديث 2026-12-17: إصلاحات الصوت والمراقب الشامل

**إصلاحات مطبقة ومُتحقق منها على الجهاز:**

- **DSCP EF على سوكت الـRTP** (`trafficClass=0xB8`): حزم النازل من الشبكة
  كلها `TC=0xB8/DSCP46`، وبدون التصحيح كان الصاعد بيطلع `DSCP0`. بعد
  الإصلاح الصاعد والوارد بقوا `0xB8` في الاتجاهين.
- **BYE من عندنا بيقفل فعلًا**: كان بيتبعت بـCSeq غلط ومن غير Route،
  والشبكة ردت `481`. الإصلاح: CSeq تسلسلي دقيق (`INVITE+2`) + `Route`
  من الـRecord-Route + قلب From/To للمكالمات الواردة. الشبكة دلوقتي
  بترد `200 OK` والطرف البعيد بيقفل.
- **تحرير وضع الصوت بعد المكالمة** (`releaseAudioMode`): الفرض المتأخر
  لـ`MODE_IN_COMMUNICATION` وقت الرد كان بيخلي `me.phh.ims` مالك الوضع
  بعد القفل، فالـTelecom ما كانش بيرجّع `MODE_NORMAL` وصوت الجهاز كله
  كان بيبقى على السماعة الداخلية. دلوقتي الوضع بيتحرر في كل مسارات
  القفل و`mAudioModeOwner pid=0` بعد المكالمة.
- **تفاوض AMR**: الشبكة بتعرض WB/EVS/NB لكن الـ183 كان بيكتب
  `octet-align=0` hardcoded. تجربة OA (PT97) الشبكة رفضتها فورًا
  (`CANCEL Q.850 cause=127`) فـرجعنا لـBE/PT96. الـfmtp في الـ183
  بقى يتبع الـtrack المختار.

**المراقب الشامل (`MON`)**: ثريد مستقل بيلوج كل ثانية طول المكالمة
لحد ما تخلص: حالة الحوار، عدادات RX/TX والـseq/ts، RMS الميك،
ذروة الـdecoded (من الـwire payload نفسه)، وضع الصوت، وآخر رسائل SIP.
تتبّع أي مكالمة بـ`grep 'MON '`.

**حالة الصاعد (مُثبتة بالمراقب):** الميك بيقرأ صوتك (`peak` لحد 9135)،
الـAMR المفكوك من الحزم المُرسلة بيحمل نفس الصوت (`decodedPeak` لحد
4264)، والحزم بتخرج على السلك بـDSCP=0xB8 بهيدرز AMR-NB سليمة.
ومع كده الطرف الزراريز (CS عبر MGW) ما بيسمعش — ده تسليم شبكة/‏MGW
(IMS→CS interworking)، مش إرسال الجهاز. التحقق النهائي محتاج طرف
IMS أندرويد.

**ملاحظة رنين:** الرنين بيطلع من الداخلية في وضع الإشعار (heads-up)
وبيتحول للخارجية عند فتح واجهة المكالمة — سلوك Telecom/HAL مع
`isRingerAudible: 0`، مش من الـIMS.

**تحديث الخرشة (17 ديسمبر، بالتسجيل):** بعد التحول لـG.711 PCMA
(PT8/A-law بجداول مُتحقق منها رقميًا + jitter buffer واعٍ بالـsequence)،
الصاعد بقى سليم 100% (0 مفقود) والصوت بيوصل للطرف التاني، بس لسه فيه
خرشة من **فقدان حزم النازل على الـbearer** (~45% قبل، ~30% بعد تثبيت
LTE فقط `preferred_network_mode=11`). التثبيت على LTE فقط حسّن الفقدان
بوضوح (572 ← 327 مفقود في تسجيلين مقارَنين) فـاتساب مثبّتًا، لكن
الفقدان المتبقّي على الـGBR bearer محتاج إعادة ضبط QoS/TFT في
الموديوم — مش من كود الـapp.
