#!/bin/bash
cd ~/samsung/kernel || exit 1
grep -n 'usb_control_msg' drivers/net/usb/sr9700.c
sed -n '50,110p' drivers/net/usb/sr9700.c
