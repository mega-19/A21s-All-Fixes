#!/system/bin/sh
zcat /proc/config.gz 2>/dev/null | grep -E '^CONFIG_(MODVERSIONS|MODULE_SIG|MODULE_SIG_FORCE|LOCALVERSION|USB_NET_SR9700|USB_USBNET|NET_CORE|IKCONFIG)'
echo '--- vermagic-ish ---'
zcat /proc/config.gz 2>/dev/null | grep -E 'CONFIG_LOCALVERSION|CONFIG_SMP|CONFIG_PREEMPT' | head -8
uname -v
echo DONE_MODCFG
