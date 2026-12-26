#!/system/bin/sh
echo '=== modules ==='
ls /data/adb/modules/
echo '=== curve + mixer md5 ==='
md5sum /vendor/etc/default_volume_tables.xml /vendor/etc/mixer_paths.xml
echo '=== backup dir ==='
ls -lh /data/local/tmp/volbackup/ 2>/dev/null
echo '=== speaker/handset DAC gains ==='
grep -A4 -E 'gain-media-speaker"|gain-media-handset"|gain-communication-handset"' /vendor/etc/mixer_gains.xml | head -60
echo '=== media curve points now ==='
grep -A6 'DEFAULT_MEDIA_VOLUME_CURVE' /vendor/etc/default_volume_tables.xml | head -20
echo DONE_STATE
