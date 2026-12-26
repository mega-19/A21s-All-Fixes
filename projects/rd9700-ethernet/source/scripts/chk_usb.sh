#!/system/bin/sh
echo '=== kernel ==='
uname -a
echo '=== usb devices in sysfs ==='
for v in /sys/bus/usb/devices/*/idVendor; do
  d=${v%idVendor}
  echo "$d vendor=$(cat $v 2>/dev/null) product=$(cat ${d}idProduct 2>/dev/null) speed=$(cat ${d}speed 2>/dev/null) manuf=$(cat ${d}manufacturer 2>/dev/null) prod=$(cat ${d}product 2>/dev/null)"
done
echo '=== usb host mode / otg ==='
getprop | grep -iE 'usb|otg' | head -20
echo '=== net interfaces ==='
ls /sys/class/net/
echo DONE_USB
