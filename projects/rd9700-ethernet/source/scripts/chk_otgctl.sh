#!/system/bin/sh
echo '=== usb devices now ==='
ls /sys/bus/usb/devices/
echo '=== root hub port1 controls ==='
for f in /sys/bus/usb/devices/usb1/1-0:1.0/usb1-port1/*; do
  case "$f" in *connect*|*port_power*|*authorized*|*level*|*speed*|*state*) echo "$f = $(cat $f 2>/dev/null) perm=$(stat -c %a $f 2>/dev/null)";; esac
done
echo '=== usb_notify controls ==='
ls /sys/devices/virtual/usb_notify/usb_control/ 2>/dev/null
for f in /sys/devices/virtual/usb_notify/usb_control/*; do echo "$f = $(cat $f 2>/dev/null)"; done
echo '=== power_supply s2mu106 files ==='
ls /sys/class/power_supply/ 2>/dev/null
for d in /sys/class/power_supply/*; do
  case "$d" in *s2mu106*|*usb*|*charger*) echo "--- $d"; ls $d 2>/dev/null | tr '\n' ' '; echo;; esac
done
echo '=== otg current props ==='
getprop | grep -iE 'otg|vbus' | head -10
for f in /sys/class/power_supply/*/otg_current_max /sys/class/power_supply/*/input_current_limit /sys/class/power_supply/*/current_max; do
  [ -f "$f" ] && echo "$f = $(cat $f 2>/dev/null)"
done
echo DONE_OTGCTL
