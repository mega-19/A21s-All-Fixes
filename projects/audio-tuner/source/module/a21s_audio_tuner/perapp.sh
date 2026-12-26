#!/system/bin/sh
# Per-app media volume daemon (root). Polls the foreground activity package
# and applies its saved STREAM_MUSIC level from /data/adb/perapp.conf.
# Format: pkg=level,balance,bass,treble per line (level 0..25). Missing = leave alone.
# Runs unconditionally (creates an empty conf if needed) so saving a level
# later takes effect without a reboot; started by service.sh at boot.
CONF=/data/adb/perapp.conf
touch "$CONF" 2>/dev/null
get_level() {
  # $1 = package -> prints level or empty
  grep -E "^$1=" "$CONF" 2>/dev/null | head -1 | cut -d= -f2 | cut -d, -f1
}
cur=""
while true; do
  # Foreground package from activity dumps (reliable on this ROM).
  pkg=$(dumpsys activity activities 2>/dev/null | grep -m1 topResumedActivity | sed -n 's/.* u0 \([a-zA-Z0-9._]*\)\/.*/\1/p')
  if [ -n "$pkg" ] && [ "$pkg" != "$cur" ]; then
    lvl=$(get_level "$pkg")
    if [ -n "$lvl" ]; then
      curvol=$(cmd media_session volume --stream 3 --get 2>/dev/null | grep -oE 'volume is [0-9]+' | grep -oE '[0-9]+$')
      if [ "$lvl" != "$curvol" ]; then
        cmd media_session volume --stream 3 --set "$lvl" >/dev/null 2>&1
      fi
    fi
    cur="$pkg"
  fi
  sleep 2
done
