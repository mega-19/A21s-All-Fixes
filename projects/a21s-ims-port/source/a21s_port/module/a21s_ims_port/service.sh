#!/system/bin/sh
# late_start service: runs after boot when the package manager is ready
until [ "$(getprop sys.boot_completed)" = "1" ]; do sleep 2; done
sleep 3

settings put global hidden_api_policy 1

cmd appops set com.sec.imsservice SCHEDULE_EXACT_ALARM allow 2>/dev/null

for p in READ_PHONE_STATE READ_SMS READ_CONTACTS WRITE_CONTACTS RECORD_AUDIO CAMERA \
         ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION READ_EXTERNAL_STORAGE \
         WRITE_EXTERNAL_STORAGE GET_ACCOUNTS PROCESS_OUTGOING_CALLS RECEIVE_WAP_PUSH \
         MODIFY_AUDIO_SETTINGS; do
  pm grant com.sec.imsservice "android.permission.$p" 2>/dev/null
done

# Keep the IMS IPv6 policy route + P-CSCF routes alive for the whole uptime.
nohup sh /data/adb/modules/a21s_ims_port/ims_net_fix.sh >/dev/null 2>&1 &

# VoLTE platform gates (ImsManager reads these debug properties first).
[ -z "$(getprop persist.dbg.volte_avail_ovr)" ] && setprop persist.dbg.volte_avail_ovr 1
[ -z "$(getprop persist.dbg.wfc_avail_ovr)" ] && setprop persist.dbg.wfc_avail_ovr 1
[ -z "$(getprop persist.dbg.allow_ims_off)" ] && setprop persist.dbg.allow_ims_off 1

# Point AOSP telephony at the Phh IMS service (me.phh.ims). The carrier IMS
# override is volatile (lost on reboot), so re-apply it here until telephony
# confirms it, retrying while the phone process comes up. The Samsung stack
# package stays installed (disabled via pm) for instant rollback: set the
# override back to com.sec.imsservice and pm enable it.
pm disable com.sec.imsservice 2>/dev/null
pm grant me.phh.ims android.permission.RECORD_AUDIO 2>/dev/null
pm grant me.phh.ims android.permission.READ_PHONE_STATE 2>/dev/null
pm grant me.phh.ims android.permission.ACCESS_FINE_LOCATION 2>/dev/null
for i in 1 2 3 4 5 6 7 8 9 10 11 12 13 14 15 16 17 18 19 20 21 22 23 24; do
  cur=$(cmd phone ims get-ims-service -s 0 -c -f 1 2>/dev/null)
  case "$cur" in
    *me.phh.ims*) break ;;
  esac
  cmd phone ims set-ims-service -s 0 -f 1 -c me.phh.ims >/dev/null 2>&1
  sleep 5
done

# Software-IMS audio routing: communication mic paths -> AP record instead
# of modem. Deploy by copying the patched file into the /vendor overlay
# (remount rw). Magisk file overlays / bind mounts over this path are
# rejected by the audio HAL ("Failed to open mixer_paths.xml: Permission
# denied" -> no audio routes at all), so the real overlayfs upper file is
# the only reliable vehicle. Idempotent via md5; audioserver restart
# cascades to the audio HAL, which then loads the patched mixer.
MIXER_SRC=/data/adb/modules/a21s_ims_port/mixer_paths_patched.xml
MIXER_DST=/vendor/etc/mixer_paths.xml
if [ -f "$MIXER_SRC" ] && [ -f "$MIXER_DST" ]; then
  SRC_MD5=$(md5sum "$MIXER_SRC" 2>/dev/null | cut -d' ' -f1)
  DST_MD5=$(md5sum "$MIXER_DST" 2>/dev/null | cut -d' ' -f1)
  if [ -n "$SRC_MD5" ] && [ "$SRC_MD5" != "$DST_MD5" ]; then
    if mount -o remount,rw /vendor 2>/dev/null; then
      cp "$MIXER_SRC" "$MIXER_DST" 2>/dev/null && chmod 0644 "$MIXER_DST" 2>/dev/null
      mount -o remount,ro /vendor 2>/dev/null
      stop audioserver 2>/dev/null
      sleep 1
      start audioserver 2>/dev/null
    fi
  fi
fi

exit 0
