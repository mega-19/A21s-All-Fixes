#!/system/bin/sh
# (Re)start the per-app volume watcher with the latest /data/adb/perapp.conf.
# NOTE: never `pkill -f perapp.sh` here — this script's own process line
# contains that string, so it would kill itself before starting the watcher.
MODDIR=${0%/*}
PIDF=/data/adb/perapp.pid
if [ -f "$PIDF" ]; then
  oldpid=$(cat "$PIDF" 2>/dev/null)
  [ -n "$oldpid" ] && kill "$oldpid" 2>/dev/null
fi
sleep 1
nohup sh "$MODDIR/perapp.sh" >/dev/null 2>&1 &
echo $! > "$PIDF"
exit 0
