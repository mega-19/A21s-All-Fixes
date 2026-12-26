#!/system/bin/sh
echo '=== power_supply usb ==='
for d in /sys/class/power_supply/usb /sys/class/power_supply/s2mu106_charger /sys/class/power_supply/battery; do
  [ -d "$d" ] || continue
  echo "--- $d ---"
  for f in type online status voltage_now current_now current_max voltage_max input_current_limit usb_type real_type otg_present; do
    [ -f "$d/$f" ] && echo "$f = $(cat $d/$f 2>/dev/null)"
  done
done
echo '=== typec partner ==='
cat /sys/class/typec/port0-partner/data_role 2>/dev/null
cat /sys/class/typec/port0-partner/power_role 2>/dev/null
cat /sys/class/typec/port0/data_role 2>/dev/null
echo '=== muic / otg state files ==='
find /sys/devices -maxdepth 5 -name '*otg*' -type f 2>/dev/null | head -10 | while read f; do echo "$f = $(cat $f 2>/dev/null)"; done
echo DONE_PWR
