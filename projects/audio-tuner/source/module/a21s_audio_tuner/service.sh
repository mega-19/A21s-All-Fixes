#!/system/bin/sh
# A21s Audio Tuner — runs after boot: restore curve/gains + per-app watcher.
MODDIR=${0%/*}
until [ "$(getprop sys.boot_completed)" = "1" ]; do sleep 2; done
sleep 3
sh "$MODDIR/apply.sh"
# Per-app volume watcher: always run (it no-ops until levels are saved).
nohup sh "$MODDIR/perapp.sh" >/dev/null 2>&1 &
echo $! > /data/adb/perapp.pid
# Ensure the tuner app itself is present (installed as priv-app by Magisk;
# this is a fallback in case the overlay was not mounted yet).
if ! pm path com.a21s.audiotuner >/dev/null 2>&1; then
  if [ -f "$MODDIR/audiotuner.apk" ]; then
    pm install -r "$MODDIR/audiotuner.apk" >/dev/null 2>&1
  fi
fi
exit 0
