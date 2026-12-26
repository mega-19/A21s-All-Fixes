#!/bin/bash
set -x
cd ~/samsung/kernel || exit 1
F=drivers/net/usb/sr9700.c
python3 - <<'PYEOF'
import pathlib
p = pathlib.Path('drivers/net/usb/sr9700.c')
t = p.read_text()
subs = [
  ('if (sr_read(dev, SR_PAR, ETH_ALEN, netdev->dev_addr) < 0) {',
   'pr_info("SRDBG before MAC read\\n");\n\tif (sr_read(dev, SR_PAR, ETH_ALEN, netdev->dev_addr) < 0) {'),
  ('sr9700_set_multicast(netdev);',
   'pr_info("SRDBG before set_multicast\\n");\n\tsr9700_set_multicast(netdev);\n\tpr_info("SRDBG after set_multicast\\n");'),
  ('sr_mdio_write(netdev, mii->phy_id, MII_ADVERTISE,',
   'pr_info("SRDBG before mdio advertise\\n");\n\tsr_mdio_write(netdev, mii->phy_id, MII_ADVERTISE,'),
  ('mii_nway_restart(mii);',
   'pr_info("SRDBG before nway restart\\n");\n\tmii_nway_restart(mii);\n\tpr_info("SRDBG after nway restart - bind done\\n");'),
]
for a, b in subs:
    n = t.count(a)
    print('marker target count', n, a[:40])
    t = t.replace(a, b, 1)
p.write_text(t)
print('markers inserted')
PYEOF
grep -n SRDBG $F
export PLATFORM_VERSION=12
rm -f drivers/net/usb/sr9700.ko drivers/net/usb/sr9700.o
make ARCH=arm64 CROSS_COMPILE=/usr/bin/aarch64-linux-gnu- CC=/opt/toolchains/clang-r353983c/bin/clang CLANG_TRIPLE=aarch64-linux-gnu- KCFLAGS='-Wno-unknown-warning-option -Wno-error -Wno-gnu-variable-sized-type-not-at-end' -j4 drivers/net/usb/sr9700.ko > ~/samsung/build_patch4.log 2>&1
echo "patch4 rc=$?"
tail -4 ~/samsung/build_patch4.log
ls -l drivers/net/usb/sr9700.ko
cp drivers/net/usb/sr9700.ko /mnt/c/Users/hmadh/AppData/Local/Temp/opencode/sr9700_patch4.ko && echo PATCH4_COPIED
echo PATCH4_DONE
