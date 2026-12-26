#!/system/bin/sh
insmod /data/local/tmp/sr9700_samsung.ko
echo "insmod rc=$?"
lsmod | grep 9700
echo '--- net ---'
ls /sys/class/net/
echo '--- dmesg probe ---'
dmesg 2>/dev/null | grep -iE 'sr9700|9700|MAC|usbnet' | tail -12
echo INSMOD_SAM_DONE
