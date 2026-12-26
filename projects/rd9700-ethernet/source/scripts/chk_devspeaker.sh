#!/system/bin/sh
echo '=== dev-speaker path ==='
grep -n -A25 '<path name="dev-speaker">' /vendor/etc/mixer_paths.xml | head -30
echo '=== Speaker Volume live + range ==='
tinymix 'Speaker Volume' 2>/dev/null
echo '=== ABOX controls live ==='
tinymix 2>/dev/null | grep -iE 'ABOX.*(Vol|Gain|Sound)' | head -25
echo '=== gain-media-speaker in mixer_gains ==='
grep -n -A5 'name="gain-media-speaker"' /vendor/etc/mixer_gains.xml
echo '=== who references gain-media-speaker ==='
grep -rn 'gain-media-speaker' /vendor/etc/ 2>/dev/null | head -10
echo DONE_DEV
