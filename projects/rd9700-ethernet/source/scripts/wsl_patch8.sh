#!/bin/bash
set -x
cd ~/samsung/kernel || exit 1
F=drivers/net/usb/sr9700.c
grep -n 'USB_CTRL' $F | head -10
grep -rn 'define USB_CTRL_SET_TIMEOUT\|define USB_CTRL_GET_TIMEOUT' drivers/net/usb/ include/linux/usb/ 2>/dev/null | head -5
# Patch8 (on top of patch3 state currently in tree):
#  - shorten ctrl transfer timeouts if defined locally
# Restore PRR writes? NO (patch3 state). Only timeout change if macro found in sr9700.c:
grep -n 'TIMEOUT' $F | head -10
echo PATCH8_PREP_DONE
