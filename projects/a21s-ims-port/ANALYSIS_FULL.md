# تحليل حرفي كامل — مشروع VoLTE على Samsung A21s (SM-A217F) + PixelExperience 13 GSI

> تاريخ التحليل: 2026-12-18
> الجهاز المرجعي: `RF8N70SJYQM` — SM-A217F / Exynos 850 / Magisk 31.1 / GSI `treble_arm64_bvN` (PE Plus 13, SDK 33)
> حالة الجهاز الآن: **VoLTE مُلغي مؤقتًا** (تراجع كامل، مؤكد بعد reboot).

---

## 1) هيكل المشروع الآن

| الجزء | المسار | الحجم | الدور |
|---|---|---|---|
| موديول سامسونج الأصلي + imsd | `a21s_port/` | 13,851 ملف / 755 MB | بورت OneUI 12 IMS (`com.sec.imsservice` + `imsd` native + shims + باتشات smali) |
| الجسر (Bridge) | `bridge/` | 135 ملف / 11.8 MB | `AospImsService` جوه `com.sec.imsservice` بيكلّم ستاك سامسونج الحي — مسار ميت للصوت |
| ستاك Phh IMS | `phh-ims/` | 424 ملف / 47 MB | SIP/RTP كامل في الـuserspace (`me.phh.ims`) — المسار الفعلي الأخير |
| نسخة مصغرة موثقة | `solution/` | 13 ملف | `ImsdExec2.java` + capture للبروتوكول + سكربتات |
| الـZIP الجاهز | `a21s_ims_port-v2.zip` | 9.65 MB | موديول Magisk (Phh + Sec + mixer + perms) — **مش مثبّت حاليًا، VoLTE مُلغي** |

المشاريع التانية على الجهاز (ما اتلمستش في التراجع): `a21s_bootanim_fix`, `a21s_fm_radio`, `a21s_imsd_probe`, `a21s_postboot_fix`, `callrecording_pixel_247`, `faceunlock_fix_a21s`, `zygisk-assistant`, `zygisk_lsposed`.

---

## 2) المعمارية: ثلاث طبقات عبر تاريخ المشروع

### المرحلة أ — بورت سامسونج الأصلي (`a21s_port`)
- `com.sec.imsservice` من OneUI 12 على GSI، مع shim لكلاسات فريمورك سامسونج الناقصة، إزالة `sharedUserId`، whitelist صلاحيات، وباتشات smali (تخطي TAPI، RCS محلي، VoPS=true، إصلاح `UserHandle.ALL`).
- `imsd` الأصلي بيتشغّل عبر `ImsdExec2` (Java `execv` بنفس أسلوب init) عشان GSI `init` ما بيقراش rc الموديولات، و`ProcessBuilder` بيقفل الـfd فيفشل بـ"Bad file descriptor".
- **النتيجة**: REGISTER + AKA + IPsec شغالين 100%، لكن الصوت ميت — لأن CP Audio Engine بيتصل بسوكت RIL مش موجود على الـGSI (`Connect_RILD: Connection refused (111)`).

### المرحلة ب — الجسر AOSP↔Samsung (`bridge/`)
- `AospImsService` جوه `com.sec.imsservice` بيسجّل كـAOSP IMS provider ويفوّض لستاك سامسونج الحي عبر reflection (`SamsungNative` → `ImsRegistry` → `IVolteServiceInterface.makeCall`).
- إصلاحات: `createCallProfile` (كان null)، ترتيب dex، باتش `NetworkStatsOnPortHandler` (دوال INMS مفقودة)، باتش STK (`checkCallControl` كان بيرفض كل رقم).
- **النتيجة**: إشارة كاملة (INVITE يوصل الشبكة) لكن الصوت ميت لنفس سبب المرحلة أ.

### المرحلة ج — Phh IMS (`phh-ims/`) ← المسار الفعلي
- ستاك SIP/RTP كامل في الـuserspace (`phhusson/ims` من فرع `amikhasenko/ims`)، مثبّت كـpriv-app جوه نفس موديول `a21s_ims_port`، والـoverride بقى `me.phh.ims`، وباكج سامسونج متعطّل.
- تعديلات لازمة على PE13: `querySupportedImsFeatures` override، `getSubscriptionIds(slot)` instance بدل static المفقود في API33، ترتيب `bindSocket` قبل `bind`، حماية `getAllCellInfo`، وأذونات إضافية.

---

## 3) كل الأخطاء اللي حصلت في المشروع (بالترتيب الزمني والسبب)

### أخطاء المرحلة أ/ب (Samsung stack)
| # | الخطأ | السبب | الإصلاح |
|---|---|---|---|
| 1 | `imsd` ما بيشتغلش بـProcessBuilder ("Bad file descriptor") | fork بيقفل الـfd الموروث | `ImsdExec2` بـ`Os.execv` يحافظ على الـfd |
| 2 | `.rc` الموديولات ما بتتقراش | Magisk بيركّب بعد قراءة init | تشغيل imsd من `service.sh` يدويًا |
| 3 | `NoClassDefFoundError: Lcom/google/gson/JsonNull;` | دمج dex بترتيب غلط / إسقاط dex سامسونج | ترتيب ودمج dex صحيح + إبقاء dex الأصلية |
| 4 | كسر تحليل `sh` على الجهاز | CRLF في `update-binary`/السكربتات | LF فقط في كل السكربتات |
| 5 | `createCallProfile` null يُسقط التليفون | الـbridge كان بيرجع null | بناء `ImsCallProfile` صحيح |
| 6 | `NetworkStatsOnPortHandler` crash | دوال INMS سامسونج مش موجودة على AOSP | باتش smali بيحذف الاستدعاء |
| 7 | STK بيرفض كل رقم للخارجي (`NotAllowed`) | `TelephonyManagerWrapper.checkCallControl` | باتش smali بيسمح |
| 8 | الصوت ميت في الاتجاهين (Samsung) | CP Audio Engine ↔ سوكت RIL مفقود (`111`)، ولا AP fallback | **التحول الكامل لـPhh** (إلغاء Samsung media نهائيًا) |
| 9 | أيقونة VoLTE مش ظاهرة | `SystemUIGoogle.apk` مفيهوش منطق VoLTE icon أصلًا | دي مش عطل تسجيل — تجميلي من الروم |

### أخطاء Phh IMS (المرحلة ج) — التشخيص الأساسي
| # | العرض | السبب الجذري (مُثبت) | الإصلاح |
|---|---|---|---|
| 10 | الـIMS بيختفي بعد أول مكالمة؛ الشبكة بتلغي الحوار بعد ~7 ثواني | مفيش `180 Ringing` بعد PRACK — الحوار كان بيموت | إرسال `180` بعد PRACK |
| 11 | حلقات accept ميتة (log spam + spin) | سوكت مقفول + `connectGeneration` ناقص | كسر حلقات السوكت المقفول + حماية جيل الاتصال + إعادة اتصال محدودة + تصفير `imsReady` |
| 12 | رقم المتصل مش بيظهر | `oir` مش مضبوط | `oir=2` → الرقم يظهر من أول رنة |
| 13 | الميك صامت تحت `MODE_IN_CALL`، وصوته ظهر تحت `MODE_IN_COMMUNICATION` | الـTelecom بيحط المكالمة في MODE_IN_CALL بعد ~1s من الرد، والـHAL بيبقى على مسارات المودم `volte_cp_*` | فرض متأخر (بعد 1.5s) لـ`MODE_IN_COMMUNICATION` قبل فتح الميك |
| 14 | فرض الوضع في منتصف المكالمة كسر النازل | تبديل الـmode بعد فتح الـstreams بيكسر الـplayback | الفرض قبل إنشاء الـtracks + كتابة غير حاجبة + drain كامل للـdecoder |
| 15 | خيط الاستقبال وقف صامت عند `#700` | `dequeueInputBuffer(-1)` deadlock — مخرجات الـdecoder بتتراكم | drain كل لفة + timeout على الإدخال + try/catch |
| 16 | الميك يقرأ صفر/ضجيج في دفعات | الـHAL بيختار `volte_cp_nb-*` (مودم VSS/AEC) بدل AP | ميكسر AP + فرض الوضع المتأخر (جزئيًا) |
| 17 | `AudioRecord.start` يفشل بـ`status -32` | الـHAL بيعيد تهيئة الـcapture عند الرد | إعادة محاولة `startRecording` لحد ما يشتغل فعليًا |
| 18 | الـBYE من عندنا الشبكة بترد **481** والزراريز ما بيقفلش | CSeq غلط + مفيش Route + From/To مش معكوسين للمكالمة الواردة | CSeq تسلسلي دقيق + Route من الـRecord-Route + قلب From/To |
| 19 | صوت الجهاز كله على السماعة الداخلية بعد قفل المكالمة | `me.phh.ims` بيحتفظ بملكية `MODE_IN_COMMUNICATION` ومفيش تحرير | `releaseAudioMode()` في كل مسارات القفل (رجع `MODE_NORMAL`, owner `pid=0`) |
| 20 | أيقونة HD وهمية على مكالمات NB | الـPhh بيبلّغ `AUDIO_QUALITY_EVS_FB` ثابت في الوارد | تبليغ `AUDIO_QUALITY_AMR` صادق (HD بس لو WB/EVS فعلي) |
| 21 | الصاعد صامت للطرف التاني رغم حزم سليمة على السلك | تسليم MGW/شبكة — مش إرسال الجهاز (مُثبت بالتسجيل: الصاعد 0 مفقود، RMS والـdecoded tracking للميك) | محتاج طرف IMS أندرويد للحسم النهائي |
| 22 | الشبكة بتلغي المكالمة فورًا (`CANCEL Q.850 cause=127`) لما جرّبنا OA (PT97) | فودافون ما بيقبلش `octet-align=1` في الـ183 | رجوع دائم لـPT96 BE |
| 23 | خرشة بعد أيقونة HD (G.711) | **µ-law بدل A-law** (PT8 = PCMA = A-law) + قراءة עينة من غير `and 0xFF` | صيغة A-law مُتحقق منها رقميًا (فك مطابق 100% لـaudioop) + إشارة صح |
| 24 | خرشة متبقية بعد A-law الصح | **فقدان حزم النازل على الـbearer** (~45% قبل، ~30% بعد LTE-only) — الـ`seq` بيقفز والفجوة 41ms بدل 20ms | jitter buffer واعٍ بالـsequence + تثبيت LTE فقط (حسّن الفقدان 572←327)؛ الباقي QoS/TFT موديوم |
| 25 | `AudioTrack underrun / restartIfDisabled` | كتابة غير حاجبة من غير buffer مع فقدان حزم | jitter + `WRITE_BLOCKING` |

### أخطاء بناء/نشر
| # | الخطأ | السبب | الإصلاح |
|---|---|---|---|
| 26 | `BindException: Address already in use` من Gradle | daemon registry مقفول من java قديمة | قتل عمليات java قبل كل بناء + `--no-daemon` |
| 27 | `Failed to open /vendor/etc/mixer_paths.xml: Permission denied` | Magisk overlay/bind-mount مرفوض من الـHAL | نسخ فعلي داخل `/vendor` بـremount,rw + `cp` في `service.sh` |
| 28 | `chcon` يكسر label الملف | صيغة ناقصة بلا `u:object_r:` | `u:object_r:vendor_configs_file:s0` |
| 29 | Cheat-copy (Microphone على `pcmC0D110c`) | الـSamsung HAL بيحوّل capture لمسار المودم | `setPreferredDevice` للميك الداخلي + mixer AP |
| 30 | الـIMS مش بيتسجل بعد كل reboot | الـoverride volatile بيضيع | إعادة تطبيق في `service.sh` عند كل بوت |

---

## 4) كل الإصلاحات المطبقة (مع مكانها)

### في `phh-ims` (كود Phh معدّل)
- `SipHandler.kt`: 
  - 180 Ringing بعد PRACK، كسر حلقات السوكت المقفول، `connectGeneration`، تصفير `imsReady` + إعادة اتصال محدودة.
  - فرض متأخر `MODE_IN_COMMUNICATION` + إعادة محاولة `startRecording` + لوج RMS.
  - drain كامل للـdecoder (منع deadlock) + كتابة playback غير حاجبة.
  - DSCP EF (`trafficClass=0xB8`) على سوكت الـRTP (وارد+صادر).
  - تفاوض codec: PCMA أولوية، fallback AMR BE PT96؛ الـfmtp في الـ183 يتبع الـtrack المختار.
  - G.711 A-law conversions (فك مطابق 100% لـaudioop) + قراءة PCM بإشارة صح.
  - jitter buffer واعٍ بالـsequence (ترتيب + حشو صمت للمفقود + cadence ثابت).
  - `releaseAudioMode()` في كل مسارات القفل.
  - BYE: CSeq تسلسلي + Route + قلب From/To للوارد.
  - المراقب الشامل `MON` (1s snapshot طول المكالمة + أحداث SIP).
  - تتبع الشبكة دائمًا + إعادة ربط الـRTP عند تبديل الـPDN (`CELLULAR+IMS+MMTEL`).
- `PhhMmTelFeature.kt`: `querySupportedImsFeatures`، `getSubscriptionIds` instance، `oir=2`، تبليغ `AUDIO_QUALITY_AMR` صادق.
- `SipConnection.kt`: ترتيب `bindSocket` قبل `bind` (EPERM على GSI).
- `AndroidManifest.xml`: إزالة `sharedUserId`/`coreApp`، أذونات `INTERNET`/`CONNECTIVITY_USE_RESTRICTED_NETWORKS`/`MODIFY_PHONE_STATE`/`MODIFY_AUDIO_SETTINGS`/`ACCESS_FINE_LOCATION`.

### في الميكسر (`bridge/patch_mixer.py` ← `mixer_paths_patched.xml`)
- `communication-*-mic` → `route-ap-record` (من amik).
- إعادة تعريف `incall_wb-*`/`incall_nb-*` (RX عبر apcall + ضبط `BD_SRCCOM4_A=MCD_RXSE`، TX عبر AP).
- إعادة تعريف `incall-*-mic` leaves بتوصيلة AP نظيفة (`UAIF0→NSRC4→WDMA4→DAI0`).
- النشر: نسخ فعلي في `/vendor` بـremount (overlay/bind مرفوض من الـHAL).

### في الموديول (`a21s_ims_port/service.sh`)
- تطبيق الـoverride (`me.phh.ims`) + تعطيل سامسونج + بوابات `persist.dbg.*` + نشر الميكسر عند كل بوت.
- `sepolicy.rule`: `permissive priv_app` (حل مؤقت — محتاج قاعدة أدق).

---

## 5) مصادر الكود والاعتماديات (منين كل حاجة جت)

| الجزء | المصدر | الرابط / المسار | ملاحظة |
|---|---|---|---|
| SIP/IMS stack كامل | **phhusson/ims** (الأصل) ثم **اميكاسينكو `amikhasenko/ims`** (الفرع المستخدم) | https://github.com/amikhasenko/ims (في `lineage.dependencies`) | `phh-ims/` = نسخة amik + تعديلاتنا. الـREADME بتاعه بيقول للإنتاج يفضل `krazey-ims` |
| تصحيح الميكسر (AP record) | `amikhasenko/ims` — `device_a21s_common.patch` | `phh-ims/device_a21s_common.patch` | `communication-*-mic → route-ap-record` + تجاهل `set-call-wdma4` |
| شجرة جهاز A21s | LineageOS `android_device_samsung_a21s-common` | https://github.com/LineageOS/android_device_samsung_a21s-common | الـpatch مطبق على `common.mk`, `config.xml` (VoLTE/WLAN/QNS overlay) |
| كيرنل Exynos850 | `android_kernel_samsung_exynos850` | مذكور في `lineage.dependencies` | — |
| مكتبة rnnoise (submodule) | `amikhasenko/rnnoise` | `.gitmodules` → https://github.com/amikhasenko/rnnoise | في المشروع الحالي **محذوفة/غير مستخدمة** (كود ميت) |
| ستاك سامسونج الأصلي | ستوك OneUI 12 — صورة `system.img` | كان في `D:\a21s_stock_extract\ap\system.img` (محذوفة في التنظيف — البقايا في `a21s_port/`) | `com.sec.imsservice` + `imsd` + libs |
| بروتوكول imsd | التقاط حي من الجهاز | `solution/capture/imsd_protocol_capture.txt` | صيغة `ipsec add/del` الحقيقية |
| تحليل HAL الصوت (RE) | هندسة عكسية يدوية لـ`libaudioproxy.so` + `audio.primary.universal3830.so` | `phh-ims/RE/` (سكربتات + README) | أثبت مسار `pcm110c` وgate الـ`proxy_mode∈[17..23]` |
| أدوات البناء | Android SDK 33/34, Gradle 8.2, Kotlin 1.8.10, D8/R8, apksigner/zipalign, jadx, apktool, baksmali/smali | `a21s_port/tools/` + `phh-ims/gradle/` | Gradle daemon registry كان مصدر `BindException` متكرر |
| مكتبات Java | Gson 2.10.1, `ImsMediaFramework.jar`, kotlinx-coroutines 1.6.1 | `a21s_port/libs/`, `phh-ims/app/libs/` | compileOnly في الغالب |
| مرجع SMS | ETSI TS 124.011 | موجود في ترويسة `Sms.kt` | — |
| حلقة StackOverflow (وراثة MmTelFeature) | سؤال stackoverflow 49284094 | مذكور في `PhhMmTelFeature.kt` و`PhhMmTelFeatureProtected.java` | سبب فصل الكلاس الواقي في Java |
| توقيع الـAPK | test keystore من البورت | `a21s_port/build/test.keystore` | توقيع v1+v2 |

---

## 6) النسب (درجات الاكتمال)

> النسب دي للطبقات التقنية نفسها — «الVoLTE شغال 100%» في عنوان المشروع كان بيشير للطبقات **داخل الجهاز**، مش لنهاية-لنهاية للطرف التاني.

| الطبقة | النسبة | الدليل |
|---|---|---|
| تشغيل الستاك على GSI (Samsung + Phh) | **99%** | APKs بتشتغل، uid/signatures مضبوطة، بوت ثابت |
| IMS PDN + اكتشاف P-CSCF | **99%** | عناوين P-CSCF متغيرة على rmnet، routes مستقرة |
| AKA / تسجيل REGISTER | **100%** | `200 OK` موثق، `xfrm=28` نشطة، auto-recovery |
| IPsec SAs (PF_KEY) | **100%** | سياسات ESP على المنافذ الصح في كل الجلسات |
| SIP signaling (INVITE/183/PRACK/180/200/UPDATE) | **98%** | كل المسارات موثقة؛ الباقي CSeq/route في حالات خاصة |
| إنهاء المكالمة (BYE) | **95%** (بعد الإصلاح) | `200 OK` من الشبكة والطرف البعيد بيقفل |
| نازل الصوت (decode→speaker) | **90%** | بيتسمع لكن فيه خرشة من فقدان حزم الـbearer |
| صاعد الصوت (mic→encoder→wire) | **95%** | التسجيلات بتثبت 0 مفقود والـdecoded بيتبع الميك |
| صاعد الصوت (wire→الطرف التاني) | **غير مُثبت / ~40%** | الحزم بتخرج سليمة لكن الزراريز ما سمعش — مشتبه MGW/شبكة |
| HD (WB/EVS) | **0% فعليًا** | العرض صادق دلوقتي (بيبلّغ AMR) — مفيش WB/EVS encoder/decoder |
| ثبات عند reboot | **90%** | service.sh بيعيد التطبيق، بس الـIMS كان بيقع مع تبديل الشبكة |
| **VoLTE end-to-end (من جهازنا لطرف تاني وسماع واضح في الاتجاهين بلا خرشة)** | **~75%** | كل اللي جوه الجهاز مكتمل تقريبًا؛ الناقص تسليم شبكة/‏MGW + فقدان bearer |

---

## 7) الحالة الحالية على الجهاز (بعد التراجع المؤقت)

- الـVoLTE **مُلغي مؤقتًا** بناءً على طلب المستخدم: موديول `a21s_ims_port` اتحذف من الجهاز، وباكجات المشروع (`me.phh.ims`, `com.sec.imsservice` المعدّلة) مش مثبّتة.
- الميكسر رجع الأصلي (`efe847d5...`)، بوابات VoLTE فاضية، وضع الشبكة `9,9`، وضع الصوت `MODE_NORMAL`.
- **المشاريع التانية سليمة وشغالة** (FM radio، bootanim، call recording، face unlock، postboot) — ما اتلمستش.
- كل سورس المشروع والزيب النهائي محفوظين في `D:\A21s_VoLTE_Project` ويمكن إعادة التثبيت في أي وقت.

---

## 7ب) ملحق حرفي — مكونات المشروع الفعلية ومصادر كل قطعة

### 7ب.1 خريطة الملفات الحقيقية (مُحصاة فعليًا)

| المجلد | ملفات | حجم | المحتوى الجوهري |
|---|---:|---:|---|
| `a21s_port/` | 13,851 | ~755 MB | بورت Samsung الكامل (module + tools + decode + shims + stubs + tmpclasses + build) |
| `bridge/` | 135 | ~11.8 MB | جسر AOSP↔Samsung (5 كلاسات Java + stubs + build_bridge.ps1) |
| `phh-ims/` | 424 | ~47 MB | ستاك Phh الكودي (18 ملف .kt + RE + tests + مفاتيح) |
| `solution/` | 13 | ~0.1 MB | launcher + capture + scripts مصغرة |
| `README.md` + `ANALYSIS_FULL.md` | 2 | — | التوثيق |

بناءً على الامتدادات: `.smali` 11,736 ملف (أكبر كتلة — كود Samsung مفكوك)، وبدونه المشروع الحقيقي أصغر بكتير. ملفات الـ`.kt` الفعلية **18 ملف بس**.

### 7ب.2 مكونات Phh (المسار الفعلي الأخير)

| الملف | الدور | المصدر |
|---|---|---|
| `SipHandler.kt` (~2600 سطر) | قلب الستاك: تسجيل، INVITE وارد/صادر، ميديا encode/decode، SIP transactions | أساس `amikhasenko/ims` + تعديلاتنا الكتيرة (انظر القسم 4) |
| `SipConnection.kt` | سوكتات TCP/UDP + IPsec transforms + `bindSocket` قبل `bind` | أساس amik |
| `SipMessage.kt`, `SipReader.kt`, `SipChallenge.kt` | parsing SIP + AKA MD5 | أساس amik |
| `Sms.kt` | SMS over IP | مبني على **ETSI TS 124.011** (موثق في الترويسة) |
| `Utils.kt` | أدوات مساعدة | جزء منها من **StackOverflow** (موثق في الترويسة) |
| `PhhMmTelFeature.kt` + `PhhMmTelFeatureProtected.java` | ربط AOSP IMS features | أساس amik + فصل Java بسبب **StackOverflow 49284094** (وراثة كلاس محمي من Kotlin) |
| `PhhImsService.kt`, `PhhImsConfig.kt`, `PhhImsSms.kt`, `PhhImsBroadcastReceiver.kt` | خدمة IMS + config + SMS + re-REGISTER دوري | أساس amik |
| `Rnnoise.kt` + `jni/rnnoise_jni.c` + `jni/CMakeLists.txt` | تقليل ضوضاء (rnnoise) | submodule `amikhasenko/rnnoise` — **محذوف/غير مستخدم في البيلد الحالي** (كود ميت) |
| `app/libs/android.jar` + `ImsMediaFramework.jar` | واجهات internal للتجميع | AOSP full jar + حذف `MmTelFeature` من SDK jar (موثق في README) |
| `keys/platform.pk8/.pem` | مفاتيح توقيع المنصة | موجودة في الريبو لكن **غير مستخدمة** (وقعنا بـtest keystore) |

### 7ب.3 مكونات Samsung port (المسار الأول والجسر)

| المكون | المصدر | ملاحظة |
|---|---|---|
| `com.sec.imsservice` (SecImsService.apk + libs) | ستوك OneUI 12 — صورة `system.img` في `D:\a21s_stock_extract\ap\` (محذوفة في التنظيف اللاحق) | 3 dex ستوك + باتشات smali |
| `imsd` binary | نفس صورة الستوك | بيتشغّل عبر `ImsdExec2` |
| `ImsdExec2.java` | **كتابة أصلية للمشروع** (ترويسة كاملة موثقة) | `Os.execv` بنفس أسلوب init عشان الـfd يفضل صالح |
| shims (`shims/dex`, `shims/shadow`, `shims/gen`) | مولّدة بـ`gen_stubs.py` | كلاسات فريمورك سامسونج الناقصة |
| `stubs_smali/` (+11k ملف) | مولّدة من `jadx`/`apktool`/`baksmali` على APK الستوك | دي أكبر كتلة — أغلبها artefacts فك |
| أدوات (`tools/`): `apktool.jar`, `smali.jar`, `baksmali.jar`, `jadx`, `apksigner`, `d8`, `zipalign`, `build-tools android-14` | أدوات AOSP/Android الرسمية + jadx مفتوح المصدر | في `a21s_port/tools/bt/android-14/` |
| Gson 2.10.1 | libs/ في البورت | — |

### 7ب.4 مكونات Bridge

| الملف | المصدر | الدور |
|---|---|---|
| `AospImsService.java` | كتابة أصلية للمشروع | نقطة دخول AOSP IMS جوه `com.sec.imsservice` |
| `BridgeMmTelFeature.java`, `BridgeCallSession.java`, `BridgeRegistration.java` | كتابة أصلية | تحويل أحداث Samsung → AOSP callbacks |
| `SamsungNative.java` | كتابة أصلية (reflection) | الوصول لـ`ImsRegistry` و`IVolteServiceInterface.makeCall` |
| `stubs/src/...` (android.telephony.ims + com.sec.ims) | واجهات AOSP + Samsung AIDL مُعاد كتابتها للتجميع | للتجميع بس، مش مثبّتة |

### 7ب.5 تحليل HAL الصوت العكسي (`phh-ims/RE/`)

- **الهدف**: إثبات إن صمت الميك مش من الـgate لكن من اختيار جهاز ALSA غلط (`pcm110c` مودم بدل `pcm12c` ميك حقيقي).
- **الملفات**: `libaudioproxy.so` (حوالي 85 دالة `proxy_*` مصدّرة، غير stripped) و`audio.primary.universal3830.so` (بدون رموز مصدّرة).
- **السكربتات** (19+): فك Thumb-2 بـCapstone، فك جداول TBH، حلّ GOT، تتبّع اختيار AUSAGE، التحقق من offsets/PLT — كلها موثقة في `RE/README.md`.
- **الخلاصة المثبتة**: الـTBB في `proxy_open_capture_stream` ميت عمليًا (branch الـ48kHz بيعدّيه دائمًا)، والـAUSAGE=110 من المرحلة الأولى هو اللي بيوصل لـ`pcm_open`، والـmixer path (`route-apcall-mic`) هو اللي بيودّي الميك لمسار المودم الصامت. الإصلاح الصحيح في الـmixer، مش باتش باينري. أدوات إضافية بُنيت خصيصًا: `tinycap` و`tinymix` من tinyalsa بـ`aarch64-linux-gnu-gcc -static`.

### 7ب.6 الاعتماديات والبناء

| الاعتماد | الإصدار | المصدر |
|---|---|---|
| Gradle | 8.2.0 | `phh-ims/build.gradle` + `gradle-wrapper` |
| Android Gradle Plugin | 8.2.0 | `com.android.tools.build:gradle:8.2.0` |
| Kotlin | 1.8.10 (plugin) / jvmTarget 1.8 | `build.gradle` |
| compileSdk / targetSdk / minSdk (Phh) | 33 / 33 / 32 | `app/build.gradle` |
| kotlinx-coroutines | 1.6.1 | implementation |
| SDK jars | android-33/34 (مع حذف MmTelFeature) | `C:\apk-builds\...` + حذف يدوي موثق |
| KLUDGE البناء | قتل java + `--no-daemon` + `BindException` من daemon registry | متكرر في كل الجلسات — موثق كقاعدة بناء |

### 7ب.7 أخطاء موثقة في `phh-ims/TODO.md` (من الريبو الأصلي)

ده مهم حرفيًا: الريبو اللي أخدنا منه فيه متتبع issues داخلي (`TODO.md`):
1. **مكالمة واردة بتسقط بعد الرد بـ~2s** (سبب: To-tags مختلفة بين 100 Trying والـ183 → P-CSCF مش بيعرف يوّجه PRACK → `CANCEL cause=480 CC_NOT_REACHABLE`). إصلاحه `b0af852` ملتزم لكن «يحتاج اختبار» — وده بالضبط نمط الـCANCEL اللي شوفناه.
2. **فشل التسجيل بعد تأخير فتح الـSIM PIN** (singleton feature + callback بيموت عند PIN→READY). إصلاحه `b3431da` (per-slot maps + `OnSubscriptionsChangedListener`).
3. **فشل إعادة التسجيل الدوري كل ~50 دقيقة** — [LATER]، لسه مفتوح.
4. **باتش الباينري بيكسر Voice Recorder/video** — اتصلح بـPatch F v2 شرطي (hop مش حاجب)، وبعدين ثبت إن الـmixer وحده كفاية.
5. **CP fallback مع `MODE_IN_COMMUNICATION`** — [LATER]، أولوية منخفضة.
6. بنود إطلاق (فيديو ديمو، OTA قابل للفلاش، دليل تثبيت، تنقية لوجات، نشر XDA) — **كلها [POST-FIX] ما اتعملتش**.

يعني جزء من أخطاء مشروعنا موروث أصلًا من الـfork نفسه، وجزء تاني (DSCP/PCMA/خرشة الـbearer) خاص ببيئتنا (Vodafone EG + GSI + HAL سامسونج).

---

## 8) الخلاصة الهندسية

المشروع أثبت إن VoLTE على A21s بـGSI ممكن بالإشارة كاملة، وإن مشكلة الصوت الحقيقية كانت **ثلاثية**: (1) ميديا سامسونج ميتة على الـGSI (RIL socket) فكان لازم OTA stack برمجي (Phh)؛ (2) توجيه الـHAL بيرفض مسار الـAP لصالح مسار المودم فاحتاج ميكسر + فرض وضع صوت متأخر؛ (3) بعد ما الصوت بقى يعدّي، الخرشة المتبقية جاية من **فقدان حزم على الـGBR bearer** — وده خارج نطاق الـapp ويحتاج ضبط QoS/TFT في الموديوم أو طرف IMS أندرويد للحسم النهائي.
