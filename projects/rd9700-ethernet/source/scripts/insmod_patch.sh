#!/system/bin/sh
echo '=== devices before ==='
ls /sys/bus/usb/devices/
rmmod sr9700 2>/dev/null
echo "rmmod rc=$?"
insmod /data/local/tmp/sr9700_patch.ko
echo "insmod rc=$?"
lsmod | grep 9700
echo '=== devices after ==='
ls /sys/bus/usb/devices/
echo '=== net ==='
ls /sys/class/net/
echo '=== probe dmesg ==='
dmesg 2>/dev/null | grep -iE 'sr9700|9700|MAC' | tail -10
echo INSMOD_PATCH_DONE
