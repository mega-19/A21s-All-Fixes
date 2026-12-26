#!/bin/bash
set -x
cd ~/samsung/kernel || exit 1
F=drivers/net/usb/sr9700.c
python3 - <<'PYEOF'
import pathlib, re
p = pathlib.Path('drivers/net/usb/sr9700.c')
t = p.read_text()
# Remove the mdio advertise write (multi-line call) and nway restart lines, keep markers around them.
t2 = re.sub(r'sr_mdio_write\(netdev, mii->phy_id, MII_ADVERTISE,[^;]*;', '/* patched5: skip mdio advertise write (stalls 10s then device dies) */', t, count=1, flags=re.S)
print('advertise removed:', t2 != t)
t = t2
t2 = t.replace('mii_nway_restart(mii);', '/* patched5: skip nway restart */', 1)
print('nway removed:', t2 != t)
p.write_text(t2)
PYEOF
grep -n 'patched5\|SRDBG' $F
export PLATFORM_VERSION=12
rm -f drivers/net/usb/sr9700.ko drivers/net/usb/sr9700.o
make ARCH=arm64 CROSS_COMPILE=/usr/bin/aarch64-linux-gnu- CC=/opt/toolchains/clang-r353983c/bin/clang CLANG_TRIPLE=aarch64-linux-gnu- KCFLAGS='-Wno-unknown-warning-option -Wno-error -Wno-gnu-variable-sized-type-not-at-end' -j4 drivers/net/usb/sr9700.ko > ~/samsung/build_patch5.log 2>&1
echo "patch5 rc=$?"
tail -4 ~/samsung/build_patch5.log
ls -l drivers/net/usb/sr9700.ko
cp drivers/net/usb/sr9700.ko /mnt/c/Users/hmadh/AppData/Local/Temp/opencode/sr9700_patch5.ko && echo PATCH5_COPIED
echo PATCH5_DONE
