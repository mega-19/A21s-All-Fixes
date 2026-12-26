#!/system/bin/sh
# A21s Audio Fix — live-apply sane gains after boot (defaults after manual edits).
MODDIR=${0%/*}
until [ "$(getprop sys.boot_completed)" = "1" ]; do sleep 2; done
# Stock-correct live values (file overlays handle persistence).
tinymix 'DAC Gain' 150 150 2>/dev/null
tinymix 'DAC Center Gain' 141 2>/dev/null
tinymix 'Speaker Volume' 118 2>/dev/null
exit 0
