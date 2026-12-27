# A21s Quick Glance Off / إيقاف النظرة السريعة

Disables the launcher's **Quick Glance (At a Glance / Smartspace)** feature — weather and upcoming-event cards on the home/lock screens — on the Samsung Galaxy A21s (SM-A217F) running PixelExperience 13 (NexusLauncherRelease v13).
بيوقف ميزة **النظرة السريعة (At a Glance / Smartspace)** في اللانشر — كروت الطقس والأحداث القادمة على الشاشة الرئيسية وشاشة القفل — على Samsung Galaxy A21s (SM-A217F) بروم PixelExperience 13 (NexusLauncherRelease v13).

## How it works / إزاي بيشتغل

The launcher's own "نظرة سريعة" toggle (Home settings) writes the secure setting `smartspace` (verified on device: toggling it off set `Settings.Secure smartspace=0` and removed the weather line; no launcher prefs files changed). This module re-applies `settings put secure smartspace 0` on every boot via `service.sh` and restarts the launcher so it takes effect immediately.
زرار «نظرة سريعة» نفسه في إعدادات اللانشر بيكتب إعداد السيكيور `smartspace` (تم التحقق على الجهاز: الإيقاف من الواجهة خلّى `secure smartspace=0` وشال سطر الطقس، ومن غير تغيير في ملفات تفضيلات اللانشر). الموديول بيعيد تطبيق `settings put secure smartspace 0` مع كل إقلاع وبيعيد تشغيل اللانشر عشان يتفعّل فورًا.

**Date line / سطر التاريخ (v1.5):** The official toggle alone leaves the date header visible on this launcher fork (the launcher itself always adds a fallback date target, `date_card_794317_92634`, featureType=1, via `LX1/s->d()` when the target list is empty, and `date_plus_extras.xml` is re-shown by code). v1.5 therefore also ships a patched `NexusLauncherRelease.apk` overlay (rebuilt with apktool, signed with the local fm key): `date_plus_extras.xml` root set to `gone`, and `LX1/s->d()` disabled so no fallback date card is created. Verified on device: after reboot the home screen shows no date, weather, or events, and the UI hierarchy contains no `id/date` node.
الزرار الرسمي لوحده بيخلي سطر التاريخ ظاهر في فورك اللانشر ده (اللانشر نفسه بيضيف دايمًا هدف تاريخ احتياطي `date_card_794317_92634` بنوع 1 عبر `LX1/s->d()` لما القائمة تبقى فاضية، وكود الـcontainer بيعيد إظهار `date_plus_extras.xml`). عشان كده نسخة 1.5 بتركّب كمان لانشر معاد بناؤه (apktool وموقّع بمفتاح fm المحلي): جذر `date_plus_extras.xml` بقى `gone`، ودالة `LX1/s->d()` اتعطّلت فمش بيتنشأ كارت تاريخ احتياطي. تم التحقق على الجهاز: بعد الريبووت الشاشة الرئيسية من غير تاريخ ولا طقس ولا أحداث، وشجرة الواجهة مافيهاش عقدة `id/date`.

**Free top row / تحرير الصف العلوي (v1.9):** Hiding the date card alone left the (empty) Smartspace container occupying the whole top row of the first workspace page: it was marked as occupied cells, included in drag-reorder computations (`canReorder=false` intersecting views hard-fail rearrangement), and `Workspace.setDropLayoutForDragObject` explicitly nulled the drop layout over its rect — so nothing could be placed there, and after moving a placed icon away it could not be put back. v1.9 additionally: (1) adds the pinned container with `markCells=false`, (2) excludes the full-width non-reorderable pinned view from `CellLayout.copyCurrentStateToSolution`, (3) disables the pinned-rect branch in `setDropLayoutForDragObject`, and (4) gives the pinned container a 0×0 cell span so no occupancy/intersection/`getChildAt` computation sees it. Verified on device: a shortcut can be placed in the top row, moved below, and placed back on top again.
إخفاء كارت التاريخ لوحده كان سايب حاوية الـSmartspace الفاضية محتلة الصف العلوي كله في أول صفحة: متعلمة كخلايا مشغولة، وداخلة في حسابات إعادة الترتيب وقت السحب (عنصر `canReorder=false` متقاطع بيبوّظ الحل)، ودالة `setDropLayoutForDragObject` كانت بتلغي هدف الإسقاط فوق مستطيلها صراحة — فمفيش حاجة كانت بتتحط هناك، وبعد نقل أيقونة من هناك ما كانتش بترجع. نسخة 1.9 كمان: (1) بتضيف الحاوية من غير تعليم خلايا مشغولة، (2) بتستثني الحاوية كاملة العرض من `CellLayout.copyCurrentStateToSolution`، (3) بتعطّل فرع مستطيل الحاوية في `setDropLayoutForDragObject`، و(4) بتدي الحاوية امتداد خلية 0×0 فمفيش أي حساب شغل/تقاطع/`getChildAt` بيشوفها. تم التحقق على الجهاز: الشورت كت بتتحط في الصف العلوي، وتتنقل لتحت، وترجع تتحط فوق تاني.

## Install / التركيب

1. Flash `a21s_quick_glance_off-v1.9.zip` in Magisk and reboot.  
   ثبّت `a21s_quick_glance_off-v1.9.zip` من Magisk ثم أعد التشغيل.
2. Verify: `settings get secure smartspace` returns `0`, the date/weather/event line is gone from the home screen, and shortcuts can be placed in the top row (place one, move it down, place it back).  
   للتحقق: `settings get secure smartspace` يرجّع `0`، وسطر التاريخ/الطقس/الأحداث يختفي من الشاشة الرئيسية، والشورت كت بتتحط في الصف العلوي (حط واحدة، انقلها تحت، ورجّعها فوق).

MD5 (v1.9 zip): `f6b9a8ded2e4d073458ae182dd472cbc` · Patched launcher APK MD5: `59600b2155f7ea9497cf8ea3165654bf`

## Uninstall / الإزالة

Remove the module in Magisk and reboot — its `uninstall.sh` restores `secure smartspace=1`, and removing the overlay restores the stock signed NexusLauncher APK. You can also just re-enable "نظرة سريعة" in Home settings while the module is installed; it will be switched back off at the next boot (the patched launcher still hides the date until the module is removed).  
احذف الموديول من Magisk وأعد التشغيل — والـ`uninstall.sh` بيرجّع `secure smartspace=1`، وحذف الأوفرلاي بيرجّع لانشر Nexus الأصلي الموقّع. أو فعّل «نظرة سريعة» من إعدادات الشاشة الرئيسية والموديول موجود؛ هترجع تتقفل مع الإقلاع اللي بعده (واللانشر المعدّل هيفضل مخفي التاريخ لحد ما الموديول يتشال).
