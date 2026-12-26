#!/system/bin/sh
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
  dumpsys connectivity 2>/dev/null | grep "extra: ims" | \
  sed -n 's/.*InterfaceName: \([a-zA-Z0-9_]*\).*PcscfAddresses: \[ \([^]]*\) \].*::\/0 -> \([0-9a-fA-F:]*\) .*/\1|\2|\3/p' | \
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
