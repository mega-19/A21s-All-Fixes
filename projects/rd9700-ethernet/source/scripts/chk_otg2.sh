#!/system/bin/sh
echo '=== power_supply/otg ==='
for f in /sys/class/power_supply/otg/*; do
  b=$(basename $f)
  case "$b" in device|power|subsystem|uevent) continue;; esac
  echo "$b = $(cat $f 2>/dev/null)"
done
echo '=== muic-manager ==='
for f in /sys/class/power_supply/muic-manager/*; do
  b=$(basename $f)
  case "$b" in device|power|subsystem|uevent) continue;; esac
  echo "$b = $(cat $f 2>/dev/null)"
done
echo DONE_OTG2
