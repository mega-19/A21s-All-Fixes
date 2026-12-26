#!/bin/bash
set -x
cd ~/samsung/kernel || exit 1
F=drivers/net/usb/sr9700.c
python3 - <<'PYEOF'
import pathlib
p = pathlib.Path('drivers/net/usb/sr9700.c')
t = p.read_text()
old = '/* p9: skip PRR assert */'
new = 'sr_write_reg(dev, SR_PRR, 0); /* p10: deassert PHY reset only (assert stalls) */'
print('found:', t.count(old))
t = t.replace(old, new, 1)
p.write_text(t)
PYEOF
grep -n 'SR_PRR' $F
export PLATFORM_VERSION=12
rm -f drivers/net/usb/sr9700.ko drivers/net/usb/sr9700.o
make ARCH=arm64 CROSS_COMPILE=/usr/bin/aarch64-linux-gnu- CC=/opt/toolchains/clang-r353983c/bin/clang CLANG_TRIPLE=aarch64-linux-gnu- KCFLAGS='-Wno-unknown-warning-option -Wno-error -Wno-gnu-variable-sized-type-not-at-end' -j4 drivers/net/usb/sr9700.ko > ~/samsung/build_patch10.log 2>&1
echo "patch10 rc=$?"
ls -l drivers/net/usb/sr9700.ko
cp drivers/net/usb/sr9700.ko /mnt/c/Users/hmadh/AppData/Local/Temp/opencode/sr9700_patch10.ko && echo PATCH10_COPIED
echo PATCH10_DONE
