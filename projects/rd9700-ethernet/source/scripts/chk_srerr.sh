#!/system/bin/sh
echo '=== dmesg around sr9700 probe ==='
dmesg 2>/dev/null | grep -n -iE 'sr9700|1-1\.1|usbnet|error reading|MAC|control.*fail|timeout|reset.*hub|hub.*reset' | tail -40
echo '=== bound driver now ==='
ls -l /sys/bus/usb/devices/1-1.1:1.0/driver 2>/dev/null || echo 'no driver bound'
ls /sys/class/net/ | grep -iE 'eth|enx' || echo 'no eth iface'
echo '=== lsmod ==='
lsmod | grep 9700
echo DONE_SRERR
