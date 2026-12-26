#!/bin/bash
set -x
cd ~/linux-4.19.132 || exit 1
export ARCH=arm64
export CROSS_COMPILE=/mnt/c/apk-builds/BuildFiles/tools/aarch64-linux-musl-cross/bin/aarch64-linux-musl-
# Patch: skip chip software reset before MAC read (observed to make the
# device stop responding to control transfers through this hub/phone path;
# MAC in PAR is already valid after enumeration/firmware load).
sed -i 's|^\tsr_write_reg(dev, SR_NCR, NCR_RST);|\t/* patched: skip NCR_RST (device hangs after it on this path) */|' drivers/net/usb/sr9700.c
grep -n 'patched: skip' drivers/net/usb/sr9700.c
rm -f drivers/net/usb/sr9700.ko drivers/net/usb/sr9700.o drivers/net/usb/sr9700.mod.o
make -j$(nproc) drivers/net/usb/sr9700.ko > /tmp/srbuild2.log 2>&1; echo "rc=$?"
tail -6 /tmp/srbuild2.log
ls -l drivers/net/usb/sr9700.ko
cp drivers/net/usb/sr9700.ko /mnt/c/Users/hmadh/AppData/Local/Temp/opencode/sr9700_v2.ko && echo V2_COPIED
echo PATCH_DONE
