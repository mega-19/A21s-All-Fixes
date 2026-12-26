#!/system/bin/sh
# A21s IMSD permanent launcher
# Runs stock Samsung imsd via an execv launcher (preserves the init-style socket fd),
# creates /dev/socket/imsd, sets it world-writable so the u0a172 IMS stack can connect.
MODDIR=${0%/*}
LOG=/data/local/tmp/imsd_service.log
DEX="$MODDIR/imsdexec2.dex"
[ -f "$DEX" ] || DEX=/data/local/tmp/imsdexec2.dex

# magiskd runs this with a minimal environment; app_process needs the Android env.
export ANDROID_ROOT=/system
export ANDROID_DATA=/data
export ANDROID_ART_ROOT=/apex/com.android.art
export ANDROID_I18N_ROOT=/apex/com.android.i18n
export ANDROID_TZDATA_ROOT=/apex/com.android.tzdata
export EXTERNAL_STORAGE=/sdcard
export PATH=/product/bin:/apex/com.android.runtime/bin:/apex/com.android.art/bin:/system_ext/bin:/system/bin:/system/xbin:/odm/bin:/vendor/bin:/vendor/xbin

echo "=== service.sh start $(date) MODDIR=$MODDIR DEX=$DEX ===" >> "$LOG"

# wait for full boot
i=0
while [ "$(getprop sys.boot_completed)" != "1" ]; do
  sleep 3
  i=$((i+1))
  [ $i -gt 200 ] && break
done
echo "boot_completed=$(getprop sys.boot_completed) after ${i} loops" >> "$LOG"

# allow the IMS stack (priv_app) to connect to our socket across MCS categories
magiskpolicy --live "permissive priv_app" 2>>"$LOG"

# give the IMS stack time to come up; it retries every ~30s anyway
sleep 12

while true; do
  if [ -z "$(pidof imsd)" ]; then
    echo "launching imsd $(date)" >> "$LOG"
    pkill -f ImsdExec2 2>/dev/null
    rm -f /dev/socket/imsd 2>/dev/null
    CLASSPATH="$DEX" setsid /system/bin/app_process /system/bin ImsdExec2 /dev/socket/imsd /system/bin/imsd >> "$LOG" 2>&1 &
    sleep 4
    echo "imsd pid now: $(pidof imsd)" >> "$LOG"
  fi
  sleep 20
done
