#!/bin/bash
cd ~/samsung/kernel || exit 1
export PLATFORM_VERSION=12
make ARCH=arm64 CROSS_COMPILE=/usr/bin/aarch64-linux-gnu- CC=/opt/toolchains/clang-r353983c/bin/clang CLANG_TRIPLE=aarch64-linux-gnu- KCFLAGS='-Wno-unknown-warning-option -Wno-error -Wno-gnu-variable-sized-type-not-at-end' EXTRA_CFLAGS='-Wno-unknown-warning-option -Wno-error' -j4 > ~/samsung/build.log 2>&1
echo "kernel build rc=$?"
tail -8 ~/samsung/build.log
ls -l drivers/net/usb/sr9700.ko 2>/dev/null
strings drivers/net/usb/sr9700.ko 2>/dev/null | grep -E 'vermagic' | head -2
cp drivers/net/usb/sr9700.ko /mnt/c/Users/hmadh/AppData/Local/Temp/opencode/sr9700_samsung.ko && echo SAM_KO_COPIED
echo SAM_BUILD_DONE
