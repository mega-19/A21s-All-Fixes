#!/system/bin/sh
echo '=== pm list ims ==='
pm list packages | grep -i ims
echo '=== system priv-app ims dirs ==='
ls -d /system/priv-app/*[Ii]ms* /product/priv-app/*[Ii]ms* /vendor/priv-app/*[Ii]ms* 2>/dev/null
echo '=== find SecIms/Phh apks (system/product/vendor, depth-limited) ==='
find /system /product /vendor -maxdepth 5 -iname '*imsservice*' -o -maxdepth 5 -iname '*phhims*' 2>/dev/null | head -20
echo '=== module dirs ==='
ls /data/adb/modules/
echo DONE_GONE
