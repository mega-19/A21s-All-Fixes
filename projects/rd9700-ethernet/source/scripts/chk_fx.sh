#!/system/bin/sh
echo '=== effects in log ==='
grep -i -E 'aec|agc|noise.?suppress|AudioEffect' /data/local/tmp/phh_in15.txt | head -30
echo '=== capture open lines ==='
grep -m5 -E 'open_capture|AudioFlinger.*input|proxy_open_input' /data/local/tmp/phh_in15.txt
echo '=== audio_effects.xml ==='
cat /vendor/etc/audio_effects.xml
