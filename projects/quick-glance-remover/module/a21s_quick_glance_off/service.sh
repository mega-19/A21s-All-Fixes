#!/system/bin/sh
# A21s Quick Glance Off — keep Smartspace (At a Glance) disabled.
# The launcher's own "Quick Glance" toggle writes Settings.Secure
# key "smartspace" (verified on device); we re-apply 0 every boot
# and restart the launcher so it takes effect immediately.
MODDIR=${0%/*}
until [ "$(getprop sys.boot_completed)" = "1" ]; do sleep 2; done
settings put secure smartspace 0
am force-stop com.google.android.apps.nexuslauncher
exit 0
