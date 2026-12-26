#!/system/bin/sh
LOG=/data/local/tmp/monitor.log
: > $LOG
echo "monitor start $(date) uptime=$(cat /proc/uptime)" >> $LOG
i=0
while [ $i -lt 240 ]; do
  devs=$(ls /sys/bus/usb/devices/ 2>/dev/null | tr '\n' ',' )
  mod=$(lsmod 2>/dev/null | grep -c 9700)
  eth=$(ls /sys/class/net/ 2>/dev/null | grep -E '^(eth0|enx)' | tr '\n' ',')
  echo "$(date +%T) t=$(cut -d' ' -f1 /proc/uptime) devs=$devs mod9700=$mod eth=$eth" >> $LOG
  i=$((i+1))
  sleep 1
done
echo "monitor end $(date)" >> $LOG
dmesg 2>/dev/null | grep -iE 'sr9700|9700|usb 1-1|MAC|panic|BUG|Unable' | tail -30 >> $LOG
