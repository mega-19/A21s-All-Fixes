#!/system/bin/sh
echo '=== saved conf ==='
cat /data/adb/a21s_audio_tuner.conf 2>/dev/null
echo '=== live tinymix ==='
tinymix 'DAC Gain' 2>/dev/null
tinymix 'DAC Center Gain' 2>/dev/null
tinymix 'AVC Gain' 2>/dev/null
echo '=== mixer_gains media DAC values ==='
grep -A4 -E 'name="gain-media' /vendor/etc/mixer_gains.xml | head -50
echo '=== curve md5 ==='
md5sum /vendor/etc/default_volume_tables.xml
echo DONE_LIVE
