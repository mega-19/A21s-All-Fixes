#!/system/bin/sh
echo '=== devices ==='
for v in /sys/bus/usb/devices/*/idVendor; do
  d=${v%idVendor}
  echo "$(basename $d) vendor=$(cat $v 2>/dev/null) product=$(cat ${d}idProduct 2>/dev/null) speed=$(cat ${d}speed 2>/dev/null) prod=$(cat ${d}product 2>/dev/null)"
done
echo '=== interface driver for 1-1.1 ==='
for i in /sys/bus/usb/devices/1-1.1:1.0; do
  [ -e "$i" ] || continue
  echo "iface=$i class=$(cat $i/bInterfaceClass 2>/dev/null) subclass=$(cat $i/bInterfaceSubClass 2>/dev/null) proto=$(cat $i/bInterfaceProtocol 2>/dev/null)"
  ls -l $i/driver 2>/dev/null | sed 's/.*-> //'
done
echo '=== net interfaces (new?) ==='
ls /sys/class/net/
echo '=== dmesg usb tail ==='
dmesg 2>/dev/null | grep -iE 'usb 1-1|0fe6|9700|cdc|usbnet|eth' | tail -20
echo DONE_RD
