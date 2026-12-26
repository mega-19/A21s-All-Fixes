#!/system/bin/sh
echo '=== uptime ==='
uptime
cat /proc/uptime
echo '=== pstore ==='
ls -l /sys/fs/pstore/ 2>/dev/null
for f in /sys/fs/pstore/console-ramoops /sys/fs/pstore/dmesg-ramoops-*; do
  [ -f "$f" ] || continue
  echo "--- $f (tail) ---"
  tail -30 "$f" 2>/dev/null
done
echo '=== last_kmsg ==='
ls -l /proc/last_kmsg 2>/dev/null && tail -20 /proc/last_kmsg 2>/dev/null
echo '=== insmod again ==='
insmod /data/local/tmp/sr9700.ko 2>&1
echo "rc=$?"
lsmod | grep 9700
echo DONE_REBOOTCHK
