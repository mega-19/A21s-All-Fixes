#!/bin/bash
set -x
cd ~/samsung/kernel || exit 1
F=drivers/net/usb/sr9700.c
grep -n 'SR_PRR\|PRR_PHY_RST\|BMCR_RESET' $F | head -8
sed -i 's|sr_write_reg(dev, SR_PRR, PRR_PHY_RST);|/* patched: skip PHY reset (device drops after it) */|' $F
sed -i 's|sr_write_reg(dev, SR_PRR, 0);|/* patched: skip PHY un-reset */|' $F
sed -i 's|sr_mdio_write(netdev, mii->phy_id, MII_BMCR, BMCR_RESET);|/* patched: skip BMCR reset */|' $F
grep -n 'patched:' $F
export PLATFORM_VERSION=12
rm -f drivers/net/usb/sr9700.ko drivers/net/usb/sr9700.o
make ARCH=arm64 CROSS_COMPILE=/usr/bin/aarch64-linux-gnu- CC=/opt/toolchains/clang-r353983c/bin/clang CLANG_TRIPLE=aarch64-linux-gnu- KCFLAGS='-Wno-unknown-warning-option -Wno-error -Wno-gnu-variable-sized-type-not-at-end' -j4 drivers/net/usb/sr9700.ko > ~/samsung/build_patch3.log 2>&1
echo "patch3 rc=$?"
tail -4 ~/samsung/build_patch3.log
ls -l drivers/net/usb/sr9700.ko
cp drivers/net/usb/sr9700.ko /mnt/c/Users/hmadh/AppData/Local/Temp/opencode/sr9700_patch3.ko && echo PATCH3_COPIED
echo PATCH3_DONE
