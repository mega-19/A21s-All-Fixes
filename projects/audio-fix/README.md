# A21s Audio Fix / إصلاح صوت A21s

Restores the stock-correct `/vendor/etc/mixer_paths.xml`, `mixer_gains.xml` and `default_volume_tables.xml` (with a proper loudspeaker DAC gain block), undoing manual edits that broke loudspeaker/FM audio. The pristine stock files extracted from the official ROM (`A217FXXSCDXE2`) are kept in `stock-backup/`.  
بيرجّع ملفات `/vendor/etc/mixer_paths.xml` و`mixer_gains.xml` و`default_volume_tables.xml` الأصلية السليمة (مع بلوك كسب سماعة خارجية صح)، ويلغي تعديلات يدوية كسرت صوت السماعة والراديو. الملفات الأصلية المستخرجة من الروم الرسمي (`A217FXXSCDXE2`) محفوظة في `stock-backup/`.

## Install / التركيب
1. Flash `a21s_audio_fix-v1.zip` in Magisk and reboot.  
   ثبّت `a21s_audio_fix-v1.zip` من Magisk ثم أعد التشغيل.
2. File overlays take effect at boot; `service.sh` re-applies sane live gains (DAC 150/150, Speaker Volume 118).  
   ملفات الـoverlay بتتفعّل عند الإقلاع؛ والـ`service.sh` بيضبط القيم الحية السليمة.

MD5 (v1): `8d43666cf7ea23954505d61adcb5e818` (with stock mixer files; earlier build had a hand-fixed gains file)

## Uninstall / الإزالة
Remove the module in Magisk — the stock `/vendor` files come back automatically (overlays disappear).  
احذف الموديول من Magisk — ملفات الـ`/vendor` الستوك بترجع لوحدها (الـoverlays بتختفي).
