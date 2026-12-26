import os, shutil, json

root = r"D:\a21s_port\module\a21s_ims_port"
if os.path.isdir(root):
    shutil.rmtree(root)

def w(rel, text, mode=None):
    p = os.path.join(root, rel)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w", encoding="utf-8", newline="\n") as f:
        f.write(text)
    if mode:
        os.chmod(p, mode)

w("module.prop", """id=a21s_ims_port
name=A21s IMS/VoLTE Port (test)
version=v0.1-test
versionCode=1
author=mega_19
description=Ports the Samsung OneUI 12 IMS stack (com.sec.imsservice) onto the PixelExperience 13 GSI for SM-A217F. Installs the patched service as a privileged app. Fully removable.
""")

priv = ["android.permission.ACCESS_IMS_CALL_SERVICE",
        "android.permission.CONNECTIVITY_USE_RESTRICTED_NETWORKS",
        "android.permission.MANAGE_USERS",
        "android.permission.MODIFY_PHONE_STATE",
        "android.permission.MONITOR_DEFAULT_SMS_PACKAGE",
        "android.permission.READ_PRIVILEGED_PHONE_STATE",
        "android.permission.READ_PRECISE_PHONE_STATE",
        "android.permission.INTERACT_ACROSS_USERS",
        "android.permission.INTERACT_ACROSS_USERS_FULL",
        "android.permission.WRITE_APN_SETTINGS",
        "android.permission.MODIFY_NETWORK_ACCOUNTING",
        "android.permission.READ_NETWORK_USAGE_HISTORY",
        "android.permission.PACKAGE_USAGE_STATS",
        "android.permission.NETWORK_SETTINGS",
        "android.permission.CHANGE_CONFIGURATION",
        "android.permission.UPDATE_DEVICE_STATS",
        "android.permission.WRITE_SECURE_SETTINGS",
        "android.permission.REAL_GET_TASKS"]
x = ['<?xml version="1.0" encoding="utf-8"?>', "<permissions>"]
x += ['    <privapp-permissions package="com.sec.imsservice">']
x += ['        <permission name="%s"/>' % p for p in priv]
x += ['    </privapp-permissions>', "</permissions>", ""]
w("system/etc/permissions/privapp-permissions-com.sec.imsservice.xml", "\n".join(x))

danger = ["READ_PHONE_STATE", "READ_SMS", "READ_CONTACTS", "WRITE_CONTACTS",
          "RECORD_AUDIO", "CAMERA", "ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION",
          "READ_EXTERNAL_STORAGE", "WRITE_EXTERNAL_STORAGE", "GET_ACCOUNTS",
          "PROCESS_OUTGOING_CALLS", "RECEIVE_WAP_PUSH"]
y = ['<?xml version="1.0" encoding="utf-8"?>', "<exceptions>",
     '    <exception package="com.sec.imsservice">']
y += ['        <permission name="android.permission.%s" fixed="false"/>' % p for p in danger]
y += ['    </exception>', "</exceptions>", ""]
w("system/etc/default-permissions/com.sec.imsservice.xml", "\n".join(y))

w("service.sh", """#!/system/bin/sh
# late_start service: runs after boot when the package manager is ready
until [ "$(getprop sys.boot_completed)" = "1" ]; do sleep 2; done
sleep 3

settings put global hidden_api_policy 1

cmd appops set com.sec.imsservice SCHEDULE_EXACT_ALARM allow 2>/dev/null

for p in READ_PHONE_STATE READ_SMS READ_CONTACTS WRITE_CONTACTS RECORD_AUDIO CAMERA \\
         ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION READ_EXTERNAL_STORAGE \\
         WRITE_EXTERNAL_STORAGE GET_ACCOUNTS PROCESS_OUTGOING_CALLS RECEIVE_WAP_PUSH; do
  pm grant com.sec.imsservice "android.permission.$p" 2>/dev/null
done

# Keep the IMS IPv6 policy route + P-CSCF routes alive for the whole uptime.
nohup sh /data/adb/modules/a21s_ims_port/ims_net_fix.sh >/dev/null 2>&1 &

exit 0
""", 0o755)

# SELinux: the stack runs in the priv_app domain and must read the kernel's
# IPv6 interface list. Without it GetAddrByInf() finds no local address, no V6
# transport is created and every REGISTER dies with (101) ENETUNREACH.
# The rule lives here (not in service.sh) so Magisk applies it at policy load.
w("sepolicy.rule", """allow priv_app proc_net file { open read getattr }
allow priv_app proc_net dir { search read open getattr }
""")

# IPv6 plumbing for the IMS PDN: Android never consults table main, and the IMS
# PDN only publishes P-CSCF IPv6 addresses with a link-local gateway. Pin the
# IMS uid to main and keep /128 routes there for every advertised P-CSCF.
w("ims_net_fix.sh", """#!/system/bin/sh
# Persistent IPv6 + policy-route fix for the Samsung IMS PDN (A21s port).
LOG=/data/local/tmp/ims_net_fix.log
IMSUID=$(stat -c %u /data/user_de/0/com.sec.imsservice 2>/dev/null)
[ -z "$IMSUID" ] && IMSUID=10172
RULE=15400
ensure_rule() {
  ip -6 rule 2>/dev/null | grep -q "^$RULE:.*uidrange $IMSUID-$IMSUID.*lookup main" && return 0
  ip -6 rule add pref $RULE uidrange $IMSUID-$IMSUID iif lo lookup main 2>/dev/null
}
while true; do
  ensure_rule
  dumpsys connectivity 2>/dev/null | grep "extra: ims" | \\
  sed -n 's/.*InterfaceName: \\([a-zA-Z0-9_]*\\).*PcscfAddresses: \\[ \\([^]]*\\) \\].*::\\/0 -> \\([0-9a-fA-F:]*\\) .*/\\1|\\2|\\3/p' | \\
  while IFS='|' read -r iface pc gw; do
    [ -z "$iface" ] && continue
    if ! ip -6 addr show dev "$iface" 2>/dev/null | grep -q "scope link"; then
      ip -6 addr add fe80::a21:1/64 dev "$iface" 2>/dev/null && echo "$(date) link-local $iface" >> $LOG
    fi
    for a in $(echo "$pc" | tr ',' ' ' | tr -d '/'); do
      [ -z "$a" ] && continue
      if [ -n "$gw" ]; then
        ip -6 route replace "$a/128" via "$gw" dev "$iface" 2>/dev/null
      else
        ip -6 route replace "$a/128" dev "$iface" 2>/dev/null
      fi
    done
    echo "$(date) iface=$iface gw=$gw pcscf=$pc rule=$(ip -6 rule | grep -c "^$RULE:")" >> $LOG
  done
  tail -400 $LOG > $LOG.tmp 2>/dev/null && mv $LOG.tmp $LOG
  sleep 2
done
""", 0o755)

w("uninstall.sh", """#!/system/bin/sh
settings delete global hidden_api_policy 2>/dev/null
exit 0
""", 0o755)

apk = r"D:\a21s_port\build\imsservice_test_signed.apk"
dst = os.path.join(root, "system/priv-app/SecImsService/SecImsService.apk")
os.makedirs(os.path.dirname(dst), exist_ok=True)
shutil.copy2(apk, dst)

# Samsung native IMS engine + its dependencies that the GSI does not ship.
# They live next to the APK so PackageManager exposes them as the app's
# nativeLibraryDir (/system/priv-app/SecImsService/lib/arm64).
libs = {
    "libsec-ims.so": r"D:\a21s_stock_extract\libs\libsec-ims.so",
    "libresampler_ims.so": r"D:\a21s_stock_extract\libs\libresampler_ims.so",
    "libaresdns.so": r"D:\a21s_stock_extract\libs\libaresdns.so",
    "libcurl2.so": r"D:\a21s_stock_extract\libs\libcurl2.so",
}
for name, src in libs.items():
    ldir = os.path.join(root, "system/priv-app/SecImsService/lib/arm64")
    os.makedirs(ldir, exist_ok=True)
    shutil.copy2(src, os.path.join(ldir, name))

print("module built at", root)
for dp, _, fns in os.walk(root):
    for fn in fns:
        p = os.path.join(dp, fn)
        print("  %-64s %8d" % (os.path.relpath(p, root), os.path.getsize(p)))