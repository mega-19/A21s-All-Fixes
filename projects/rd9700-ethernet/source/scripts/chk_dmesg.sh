#!/system/bin/sh
echo '=== all usb device / xhci messages ==='
dmesg 2>/dev/null | grep -iE 'usb [0-9]-|new .*USB device|idVendor|supports reset|device descriptor|set address|not accepting|error -|0fe6|9700|initializing|hub ' | tail -40
echo '=== current sysfs again ==='
for v in /sys/bus/usb/devices/*/idVendor; do
  d=${v%idVendor}
  echo "$(basename $d) vendor=$(cat $v) product=$(cat ${d}idProduct) speed=$(cat ${d}speed)"
done
echo '=== xhci/dwc3 recent ==='
dmesg 2>/dev/null | grep -iE 'xhci|dwc3' | tail -20
echo DONE_DMESG
