#!/system/bin/sh
echo '=== all usb devices ==='
for v in /sys/bus/usb/devices/*/idVendor; do
  d=${v%idVendor}
  echo "$(basename $d) vendor=$(cat $v 2>/dev/null) product=$(cat ${d}idProduct 2>/dev/null) speed=$(cat ${d}speed 2>/dev/null) prod=$(cat ${d}product 2>/dev/null)"
done
echo '=== hub ports ==='
for p in /sys/bus/usb/devices/1-1/1-1-port*; do
  [ -d "$p" ] || continue
  echo "$p portpower=$(cat $p/port_power 2>/dev/null) authorized=$(cat $p/authorized 2>/dev/null)"
done
echo '=== downstream devices under 1-1 ==='
ls /sys/bus/usb/devices/ | grep '^1-1' 
echo '=== dmesg recent usb ==='
dmesg 2>/dev/null | grep -iE 'usb 1-|hub_port|idVendor=0|1-1\.|new .*USB device' | tail -20
echo DONE_HUB
