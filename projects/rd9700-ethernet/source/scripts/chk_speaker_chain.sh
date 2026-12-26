#!/system/bin/sh
echo '=== conf ==='
cat /data/adb/a21s_audio_tuner.conf 2>/dev/null
echo '=== media index ==='
cmd media_session volume --stream 3 --get 2>/dev/null | grep volume
echo '=== live DAC ==='
tinymix 'DAC Gain' 2>/dev/null
tinymix 'DAC Center Gain' 2>/dev/null
tinymix 'AVC Gain' 2>/dev/null
echo '=== speaker-related controls (live) ==='
tinymix 2>/dev/null | grep -iE 'speaker|spk|asi|amp|rx.*vol|playback.*vol' | head -40
echo '=== mixer_paths speaker path ==='
grep -n -A30 'name="speaker"' /vendor/etc/mixer_paths.xml 2>/dev/null | head -45
echo '=== mixer_paths media speaker route ==='
grep -n -B2 -A12 'media-speaker"' /vendor/etc/mixer_paths.xml 2>/dev/null | head -60
echo DONE_CHAIN
