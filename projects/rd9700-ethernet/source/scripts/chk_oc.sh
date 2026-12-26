#!/system/bin/sh
echo '=== recent ocp/current/vbus errors ==='
dmesg 2>/dev/null | grep -iE 'ocp|over.?current|over.?load|vbus.*(fail|error|drop|off)|current.*limit|717|port.*error|disconnect' | tail -25
echo '=== last xhci/port events ==='
dmesg 2>/dev/null | grep -iE 'xhci|hub 1-0|usb 1-1|port.*connect|Connect' | tail -25
echo '=== charger-otg current setting ==='
dmesg 2>/dev/null | grep -iE 'otg.*current|set_chgin|input_current' | tail -8
echo DONE_OC
