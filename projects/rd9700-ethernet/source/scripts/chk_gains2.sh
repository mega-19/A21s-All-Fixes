#!/system/bin/sh
echo '=== tinymix DAC/AVC controls ==='
tinymix 2>/dev/null | grep -i -E 'DAC Gain|DAC Center|AVC Gain' | head -20
echo '=== mixer_gains paths (names only) ==='
grep -E '<path name="gain-' /vendor/etc/mixer_gains.xml | head -80
echo '=== speaker/headset/handset blocks ==='
grep -A5 -E 'name="gain-media-speaker"|name="gain-media-handset"|name="gain-media-headset"|name="gain-communication-speaker"|name="gain-communication-handset"' /vendor/etc/mixer_gains.xml | head -60
echo DONE_GAINS
