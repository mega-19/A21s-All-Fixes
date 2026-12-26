#!/system/bin/sh
echo '=== vendor/etc audio-ish files ==='
ls /vendor/etc/ | grep -i -E 'gain|platform|audio|mixer'
echo '=== vendor/etc/audio ==='
ls /vendor/etc/audio/ 2>/dev/null
echo '=== mic gain controls (tinymix) ==='
tinymix 2>/dev/null | grep -i -E 'mic.*gain|gain.*mic|adc.*gain|pga|adc volume|mic1.*volume|mic2.*volume' | head -25
