#!/bin/bash
set -x
export DEBIAN_FRONTEND=noninteractive
apt-get update -qq && apt-get install -y -qq make bc bison flex libssl-dev libelf-dev xz-utils python3 > /tmp/apt.log 2>&1
echo "apt done rc=$?"
cd ~
if [ ! -d linux-4.19.132 ]; then
  tar -xf /mnt/c/Users/hmadh/AppData/Local/Temp/opencode/linux-4.19.132.tar.xz
fi
ls -d linux-4.19.132
ls linux-4.19.132/drivers/net/usb/sr9700.c
echo BUILD1_DONE
