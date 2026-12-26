#!/bin/bash
set -x
cd ~/samsung/kernel || exit 1
F=drivers/net/usb/sr9700.c
python3 - <<'PYEOF'
import pathlib
p = pathlib.Path('drivers/net/usb/sr9700.c')
t = p.read_text()
reps = [
 ('/* patched: skip PHY reset (device drops after it) */',
  'sr_write_reg(dev, SR_PRR, PRR_PHY_RST);'),
 ('/* patched: skip PHY un-reset */',
  'sr_write_reg(dev, SR_PRR, 0);'),
 ('/* patched: skip BMCR reset */',
  'sr_mdio_write(netdev, mii->phy_id, MII_BMCR, BMCR_RESET);'),
 ('/* patched5: skip mdio advertise write (stalls 10s then device dies) */',
  'sr_mdio_write(netdev, mii->phy_id, MII_ADVERTISE, ADVERTISE_ALL | ADVERTISE_CSMA | ADVERTISE_PAUSE_CAP);'),
 ('/* patched5: skip nway restart */',
  'mii_nway_restart(mii);'),
]
for a, b in reps:
    n = t.count(a)
    print('restore count', n, a[:36])
    t = t.replace(a, b, 1)
p.write_text(t)
print('done')
PYEOF
grep -n 'SR_PRR\|BMCR_RESET\|ADVERTISE_ALL\|nway_restart\|patched' $F | head -14
export PLATFORM_VERSION=12
rm -f drivers/net/usb/sr9700.ko drivers/net/usb/sr9700.o
make ARCH=arm64 CROSS_COMPILE=/usr/bin/aarch64-linux-gnu- CC=/opt/toolchains/clang-r353983c/bin/clang CLANG_TRIPLE=aarch64-linux-gnu- KCFLAGS='-Wno-unknown-warning-option -Wno-error -Wno-gnu-variable-sized-type-not-at-end' -j4 drivers/net/usb/sr9700.ko > ~/samsung/build_patch7.log 2>&1
echo "patch7 rc=$?"
tail -4 ~/samsung/build_patch7.log
ls -l drivers/net/usb/sr9700.ko
cp drivers/net/usb/sr9700.ko /mnt/c/Users/hmadh/AppData/Local/Temp/opencode/sr9700_patch7.ko && echo PATCH7_COPIED
echo PATCH7_DONE
