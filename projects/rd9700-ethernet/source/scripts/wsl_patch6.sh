#!/bin/bash
set -x
cd ~/samsung/kernel || exit 1
F=drivers/net/usb/sr9700.c
grep -n 'ndo_open\|link_reset\|sr9700_open\|set_multicast' $F | head -12
python3 - <<'PYEOF'
import pathlib
p = pathlib.Path('drivers/net/usb/sr9700.c')
t = p.read_text()
# marker at start of set_multicast function body
old = 'sr9700_set_multicast(struct net_device *net)\n{'
if old in t and 'SRDBG set_multicast enter' not in t:
    t = t.replace(old, old + '\n\tpr_info("SRDBG set_multicast enter\\n");', 1)
    print('multicast marker added')
# print errors in sr_write_reg helper returns: find sr_write_reg function and add error print before return
old2 = 'static int sr_write_reg(struct usbnet *dev, u8 reg, u8 value)\n{'
if old2 in t and 'SRDBG wr_reg' not in t:
    # add pr_info at function entry via inserting after opening brace line
    t = t.replace(old2, old2 + '\n\tpr_info("SRDBG wr_reg reg=0x%02x val=0x%02x\\n", reg, value);', 1)
    print('wr_reg marker added')
old3 = '.ndo_open'
print('ndo_open occurrences:', t.count(old3))
p.write_text(t)
PYEOF
grep -n 'SRDBG' $F | head -12
export PLATFORM_VERSION=12
rm -f drivers/net/usb/sr9700.ko drivers/net/usb/sr9700.o
make ARCH=arm64 CROSS_COMPILE=/usr/bin/aarch64-linux-gnu- CC=/opt/toolchains/clang-r353983c/bin/clang CLANG_TRIPLE=aarch64-linux-gnu- KCFLAGS='-Wno-unknown-warning-option -Wno-error -Wno-gnu-variable-sized-type-not-at-end' -j4 drivers/net/usb/sr9700.ko > ~/samsung/build_patch6.log 2>&1
echo "patch6 rc=$?"
ls -l drivers/net/usb/sr9700.ko
cp drivers/net/usb/sr9700.ko /mnt/c/Users/hmadh/AppData/Local/Temp/opencode/sr9700_patch6.ko && echo PATCH6_COPIED
echo PATCH6_DONE
