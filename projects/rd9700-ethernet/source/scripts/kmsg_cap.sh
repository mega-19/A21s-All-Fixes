#!/system/bin/sh
# Stream kernel log to storage so the panic reason survives a reboot.
LOG=/data/local/tmp/kmsg_stream.log
: > $LOG
echo "capture start $(date) uptime=$(cat /proc/uptime)" >> $LOG
cat /dev/kmsg >> $LOG 2>/dev/null
