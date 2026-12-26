#!/bin/bash
set -x
cd ~/linux-4.19.132 || exit 1
export ARCH=arm64
export CROSS_COMPILE=/mnt/c/apk-builds/BuildFiles/tools/aarch64-linux-musl-cross/bin/aarch64-linux-musl-
$CROSS_COMPILE-gcc --version | head -1
cp /mnt/c/Users/hmadh/AppData/Local/Temp/opencode/kconfig.txt .config
grep -E '^CONFIG_MODULE_UNLOAD|^CONFIG_MODVERSIONS' .config
sed -i 's/^CONFIG_LOCALVERSION=.*/CONFIG_LOCALVERSION="-24202344"/' .config
sed -i 's/^CONFIG_LOCALVERSION_AUTO=y/# CONFIG_LOCALVERSION_AUTO is not set/' .config
sed -i 's/^# CONFIG_USB_NET_SR9700 is not set/CONFIG_USB_NET_SR9700=m/' .config
grep -E '^CONFIG_USB_NET_SR9700|^CONFIG_LOCALVERSION' .config
make olddefconfig > /tmp/olddef.log 2>&1; echo "olddef rc=$?"
grep -E '^CONFIG_USB_NET_SR9700' .config
make modules_prepare -j$(nproc) > /tmp/prep.log 2>&1; echo "prep rc=$?"
tail -5 /tmp/prep.log
make -j$(nproc) drivers/net/usb/sr9700.ko > /tmp/srbuild.log 2>&1; echo "sr9700 rc=$?"
tail -15 /tmp/srbuild.log
ls -l drivers/net/usb/sr9700.ko 2>/dev/null
strings drivers/net/usb/sr9700.ko 2>/dev/null | grep -E 'vermagic|depends' | head -5
cp drivers/net/usb/sr9700.ko /mnt/c/Users/hmadh/AppData/Local/Temp/opencode/sr9700.ko && echo KO_COPIED
echo BUILD2_DONE
