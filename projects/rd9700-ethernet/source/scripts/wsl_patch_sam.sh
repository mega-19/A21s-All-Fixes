#!/bin/bash
set -x
cd ~/samsung/kernel || exit 1
grep -n 'SR_NCR, NCR_RST' drivers/net/usb/sr9700.c
sed -i 's|sr_write_reg(dev, SR_NCR, NCR_RST);|/* patched: skip chip reset before MAC read (device drops off bus after it) */|' drivers/net/usb/sr9700.c
grep -n 'patched: skip' drivers/net/usb/sr9700.c
export PLATFORM_VERSION=12
rm -f drivers/net/usb/sr9700.ko drivers/net/usb/sr9700.o
make ARCH=arm64 CROSS_COMPILE=/usr/bin/aarch64-linux-gnu- CC=/opt/toolchains/clang-r353983c/bin/clang CLANG_TRIPLE=aarch64-linux-gnu- KCFLAGS='-Wno-unknown-warning-option -Wno-error -Wno-gnu-variable-sized-type-not-at-end' -j4 drivers/net/usb/sr9700.ko > ~/samsung/build_patch.log 2>&1
echo "patch build rc=$?"
tail -5 ~/samsung/build_patch.log
ls -l drivers/net/usb/sr9700.ko
strings drivers/net/usb/sr9700.ko | grep vermagic | head -1
cp drivers/net/usb/sr9700.ko /mnt/c/Users/hmadh/AppData/Local/Temp/opencode/sr9700_patch.ko && echo PATCH_KO_COPIED
echo PATCH_SAM_DONE
