#!/system/bin/sh
echo '=== typec ==='
for f in /sys/class/typec/*/data_role /sys/class/typec/*/power_role /sys/class/typec/*/port_type; do
  [ -f "$f" ] && echo "$f = $(cat $f 2>/dev/null)"
done
ls /sys/class/typec/ 2>/dev/null
echo '=== usb_role nodes ==='
find /sys/class/usb_role /sys/class/typec -maxdepth 2 -name role 2>/dev/null | while read r; do echo "$r = $(cat $r 2>/dev/null)"; done
find /sys/devices -maxdepth 6 -name role -path '*usb*' 2>/dev/null | head -5 | while read r; do echo "$r = $(cat $r 2>/dev/null)"; done
echo '=== dwc3 mode ==='
cat /sys/devices/platform/13600000.dwc3/mode 2>/dev/null
cat /sys/devices/platform/13600000.dwc3/usb3-mock* 2>/dev/null
ls /sys/devices/platform/ 2>/dev/null | grep -iE 'usb|dwc|typec|otg' | head -15
echo '=== props ==='
getprop | grep -iE 'role|otg|typec|usb.host|host' | head -15
echo '=== dmesg role/otg/dwc3/vbus ==='
dmesg 2>/dev/null | grep -iE 'dwc3|role|otg|vbus|iddig|usb.*mode|host' | tail -25
echo DONE_ROLE
