#!/bin/bash
set -x
cd ~/samsung/kernel || exit 1
export ARCH=arm64
export CROSS_COMPILE=/mnt/c/apk-builds/BuildFiles/tools/aarch64-linux-musl-cross/bin/aarch64-linux-musl-
export CC=/opt/toolchains/clang-r353983c/bin/clang
export CLANG_TRIPLE=aarch64-linux-gnu-
export PLATFORM_VERSION=12
cp ~/linux-4.19.132/scripts/kconfig/zconf.gperf scripts/kconfig/ 2>/dev/null
make exynos850-a21snsxx_defconfig > /tmp/sam_defconfig.log 2>&1; echo "defconfig rc=$?"
tail -5 /tmp/sam_defconfig.log
scripts/config --module USB_NET_SR9700
sed -i 's/^CONFIG_LOCALVERSION=.*/CONFIG_LOCALVERSION="-24202344"/' .config
sed -i 's/^CONFIG_LOCALVERSION_AUTO=y/# CONFIG_LOCALVERSION_AUTO is not set/' .config
grep -E '^CONFIG_USB_NET_SR9700|^CONFIG_LOCALVERSION|^# CONFIG_LOCALVERSION_AUTO|^CONFIG_MODVERSIONS|^CONFIG_MODULE_UNLOAD|^CONFIG_PREEMPT=' .config
make olddefconfig > /tmp/sam_olddef.log 2>&1; echo "olddef rc=$?"
make modules_prepare -j4 > /tmp/sam_prep.log 2>&1; echo "prep rc=$?"
tail -5 /tmp/sam_prep.log
cat include/generated/utsrelease.h 2>/dev/null
echo SAM_CFG_DONE
