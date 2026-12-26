#!/system/bin/sh
echo '=== usb sysfs devices ==='
for v in /sys/bus/usb/devices/*/idVendor; do
  d=${v%idVendor}
  echo "$d vendor=$(cat $v 2>/dev/null) product=$(cat ${d}idProduct 2>/dev/null) speed=$(cat ${d}speed 2>/dev/null) manuf=$(cat ${d}manufacturer 2>/dev/null) prod=$(cat ${d}product 2>/dev/null) class=$(cat ${d}bDeviceClass 2>/dev/null)"
done
echo '=== usb role / mode ==='
getprop sys.usb.state
ls /sys/class/udc/ 2>/dev/null
for r in /sys/class/usb_role/*/role; do echo "$r = $(cat $r 2>/dev/null)"; done
echo '=== net interfaces ==='
ls /sys/class/net/
echo '=== dmesg usb tail ==='
dmesg 2>/dev/null | grep -iE 'usb|9700|cdc|eth|sr9700' | tail -30
echo DONE_USB2
