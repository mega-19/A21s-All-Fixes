#!/bin/bash
cd ~/samsung/kernel || exit 1
export PLATFORM_VERSION=12
make ARCH=arm64 CROSS_COMPILE=/usr/bin/aarch64-linux-gnu- CC=/opt/toolchains/clang-r353983c/bin/clang CLANG_TRIPLE=aarch64-linux-gnu- KCFLAGS='-Wno-unknown-warning-option -Wno-error -Wno-gnu-variable-sized-type-not-at-end' -j4 > ~/samsung/build2.log 2>&1
echo "kernel build2 rc=$?"
grep -cE 'error:' ~/samsung/build2.log
grep -E 'error:' ~/samsung/build2.log | head -10
tail -6 ~/samsung/build2.log
ls -l drivers/net/usb/sr9700.ko 2>/dev/null
strings drivers/net/usb/sr9700.ko 2>/dev/null | grep vermagic | head -2
cp drivers/net/usb/sr9700.ko /mnt/c/Users/hmadh/AppData/Local/Temp/opencode/sr9700_samsung.ko && echo SAM_KO_COPIED
echo SAM_BUILD2_DONE
