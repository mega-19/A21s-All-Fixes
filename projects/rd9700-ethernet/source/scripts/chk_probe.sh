#!/system/bin/sh
echo '=== latest usb probe/disconnect sequence ==='
dmesg 2>/dev/null | grep -iE 'sr9700|usb 1-1|usb 1-1\.1|hub_port|disconnect|timeout|Error reading|xhci.*timeout|reset' | tail -35
echo '=== uptime ==='
uptime
echo DONE_PROBE
