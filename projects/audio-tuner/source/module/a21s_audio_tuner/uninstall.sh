#!/system/bin/sh
# A21s Audio Tuner uninstall: restore stock curve + gains, remove config.
MODDIR=${0%/*}
DST=/vendor/etc/default_volume_tables.xml
SRC=$MODDIR/default_volume_tables_stock.xml
if [ -f "$SRC" ] && [ -f "$DST" ]; then
  mount -o remount,rw /vendor 2>/dev/null
  cp "$SRC" "$DST" 2>/dev/null && chmod 0644 "$DST" 2>/dev/null
  chcon u:object_r:vendor_configs_file:s0 "$DST" 2>/dev/null
  mount -o remount,ro /vendor 2>/dev/null
fi
# Restore stock speaker-amp gain (118) in dev-speaker.
MPATHS=/vendor/etc/mixer_paths.xml
if [ -f "$MPATHS" ]; then
  mount -o remount,rw /vendor 2>/dev/null
  awk '
    /<path name="dev-speaker">/ { print; print "\t\t<ctl name=\"Speaker Volume\" value=\"118\" />"; indev=1; next }
    indev && /<ctl name="Speaker Volume"/ { next }
    /<\/path>/ { indev=0 }
    { print }
  ' "$MPATHS" > /data/local/tmp/mixer_paths.new 2>/dev/null
  if [ -s /data/local/tmp/mixer_paths.new ]; then
    cp /data/local/tmp/mixer_paths.new "$MPATHS" 2>/dev/null && chmod 0644 "$MPATHS" 2>/dev/null
    chcon u:object_r:vendor_configs_file:s0 "$MPATHS" 2>/dev/null
  fi
  mount -o remount,ro /vendor 2>/dev/null
fi
tinymix 'Speaker Volume' 118 2>/dev/null
tinymix 'DAC Gain' 0 0 2>/dev/null
tinymix 'DAC Center Gain' 0 2>/dev/null
tinymix 'AVC Gain' 0 2>/dev/null
setprop ctl.stop audioserver
sleep 1
setprop ctl.start audioserver
rm -f /data/adb/a21s_audio_tuner.conf /data/adb/perapp.conf
exit 0
