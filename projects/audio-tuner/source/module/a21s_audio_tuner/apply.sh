#!/system/bin/sh
# A21s Audio Tuner — apply persisted gains/curve and restart audio.
# Config: /data/adb/a21s_audio_tuner.conf  (curve=0..100 speaker=N earpiece=N headset=N)
# curve=0  -> stock default_volume_tables.xml
# curve>0  -> loud curve (mid-slider raised; 100% stays 0dB)
MODDIR=${0%/*}
CONF=/data/adb/a21s_audio_tuner.conf
[ -f "$CONF" ] || exit 0
. "$CONF" 2>/dev/null
curve=${curve:-0}; speaker=${speaker:-118}; earpiece=${earpiece:-150}; headset=${headset:-137}
# speaker = ABOX 'Speaker Volume' (0..167, stock 118). Old configs stored a
# DAC value (100..220) which does NOT drive the speaker amp; clamp it.
[ "$speaker" -gt 167 ] 2>/dev/null && speaker=167
[ "$speaker" -lt 0 ] 2>/dev/null && speaker=0

# --- volume curve (default_volume_tables.xml) ---
DST=/vendor/etc/default_volume_tables.xml
if [ "$curve" = "0" ]; then SRC=$MODDIR/default_volume_tables_stock.xml; else SRC=$MODDIR/default_volume_tables_loud.xml; fi
if [ -f "$SRC" ] && [ -f "$DST" ]; then
  S=$(md5sum "$SRC" 2>/dev/null | cut -d' ' -f1); D=$(md5sum "$DST" 2>/dev/null | cut -d' ' -f1)
  if [ "$S" != "$D" ]; then
    mount -o remount,rw /vendor 2>/dev/null
    cp "$SRC" "$DST" 2>/dev/null && chmod 0644 "$DST" 2>/dev/null
    chcon u:object_r:vendor_configs_file:s0 "$DST" 2>/dev/null
    mount -o remount,ro /vendor 2>/dev/null
  fi
fi

# --- DAC gains (mixer_gains.xml): patch values, then live tinymix ---
# Stock paths store DAC Gain as TWO values ("150 150"); the old sed only
# matched a single value, so nothing was ever rewritten. Patch each named
# path block: handset->earpiece, headset->headset. The speaker path is
# empty in stock (inherits handset), so give it its own DAC Gain block.
GAINS=/vendor/etc/mixer_gains.xml
if [ -f "$GAINS" ]; then
  mount -o remount,rw /vendor 2>/dev/null
  awk -v ear="$earpiece" -v hs="$headset" -v spk="$speaker" '
    BEGIN { section=""; in_spk=0; spk_done=0 }
    /<path name="gain-media-handset">/ { section="ear"; print; next }
    /<path name="gain-media-speaker">/ { section="spk"; in_spk=1; print; next }
    /<path name="gain-media-headset">/ { section="hs"; print; next }
    /<path name="gain-media-headphone">/ { section="hs"; print; next }
    {
      # Inside the speaker block, drop any previous DAC lines so re-applying
      # never duplicates the block across repeated applies.
      if (in_spk && ($0 ~ /<ctl name="DAC Gain"/ || $0 ~ /<ctl name="DAC Center Gain"/)) next
      # Drop stray orphan DAC lines left outside any path by the old buggy
      # insertion (they were printed AFTER </path>, so the HAL ignored them
      # and the speaker fell back to handset gains).
      if (!in_spk && section=="" && ($0 ~ /<ctl name="DAC Gain"/ || $0 ~ /<ctl name="DAC Center Gain"/)) next
      if (section=="ear") sub(/value="[0-9]+ [0-9]+"/, "value=\"" ear " " ear "\"")
      else if (section=="hs") sub(/value="[0-9]+ [0-9]+"/, "value=\"" hs " " hs "\"")
      # NOTE: DAC Gain in gain-media-speaker does not reach the speaker amp
      # (measured +0.1dB). Speaker loudness is set via 'Speaker Volume' in
      # mixer_paths dev-speaker below; here we only drop stale DAC lines.
      print
      if ($0 ~ /<\/path>/) { in_spk=0; section="" }
    }
  ' "$GAINS" > /data/local/tmp/mixer_gains.new 2>/dev/null
  if [ -s /data/local/tmp/mixer_gains.new ]; then
    cp /data/local/tmp/mixer_gains.new "$GAINS" 2>/dev/null && chmod 0644 "$GAINS" 2>/dev/null
    chcon u:object_r:vendor_configs_file:s0 "$GAINS" 2>/dev/null
  fi
  mount -o remount,ro /vendor 2>/dev/null
fi
# --- Speaker amp gain (mixer_paths.xml dev-speaker) ---
# 'Speaker Volume' (0..167) is the ABOX speaker-amp gain. Stock stream
# mapping leaves it at 118; values above raise loudness (measured +11.8dB
# at 167). The HAL applies dev-speaker on every speaker stream open.
MPATHS=/vendor/etc/mixer_paths.xml
if [ -f "$MPATHS" ]; then
  mount -o remount,rw /vendor 2>/dev/null
  awk -v spk="$speaker" '
    /<path name="dev-speaker">/ { print; print "\t\t<ctl name=\"Speaker Volume\" value=\"" spk "\" />"; indev=1; next }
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
# Live-apply immediately (tinymix writes to the running route; the file
# patches above make the values stick across streams/reboots).
tinymix 'Speaker Volume' $speaker 2>/dev/null
tinymix 'DAC Gain' $earpiece $earpiece 2>/dev/null
tinymix 'DAC Center Gain' 141 2>/dev/null

# Reload audio policy + HAL so the new curve/gains take effect now.
setprop ctl.stop audioserver
sleep 2
setprop ctl.start audioserver
exit 0
