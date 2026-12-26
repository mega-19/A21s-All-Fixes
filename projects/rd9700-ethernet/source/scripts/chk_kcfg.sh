#!/system/bin/sh
echo '=== kernel config USB_NET ==='
if [ -f /proc/config.gz ]; then
  zcat /proc/config.gz 2>/dev/null | grep -iE 'USB_NET|SR9700|RD9700|R8152|CDC_ETHER|USB_USBNET|CONFIG_USB_NET_' | head -40
else
  echo 'no /proc/config.gz'
fi
echo '=== modules sr9700/r8152 loaded ==='
lsmod 2>/dev/null | grep -iE '9700|8152|usbnet|cdc'
echo '=== module files on device ==='
find /vendor/lib/modules /system/lib/modules /odm/lib/modules -name '*9700*' -o -name '*8152*' -o -name '*usbnet*' 2>/dev/null | head -20
echo DONE_KCFG
