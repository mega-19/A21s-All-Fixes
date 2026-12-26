#!/bin/bash
set -x
cd ~/samsung/kernel || exit 1
F=drivers/net/usb/sr9700.c
python3 - <<'PYEOF'
import pathlib, re
p = pathlib.Path('drivers/net/usb/sr9700.c')
t = p.read_text()
m = re.search(r'static int sr_write_reg\(struct usbnet \*dev, u8 reg, u8 value\)\s*\{.*?\n\}\n', t, re.S)
print('sr_write_reg found:', bool(m))
if m:
    fn = m.group(0)
    helper = fn.replace('sr_write_reg(struct usbnet *dev, u8 reg, u8 value)',
                        'sr_write_reg_to(struct usbnet *dev, u8 reg, u8 value, int timeout_ms)')
    helper = helper.replace('USB_CTRL_SET_TIMEOUT', 'timeout_ms')
    if 'sr_write_reg_to' not in t:
        t = t.replace(fn, fn + '\n' + helper, 1)
        print('helper inserted, timeout replaced:', 'timeout_ms' in helper)
# restore PRR pulse with long timeouts
t = t.replace('sr_write_reg(dev, SR_PRR, 0); /* p10: deassert PHY reset only (assert stalls) */',
              'pr_info("SRDBG p11 PRR assert (long timeout)\\n");\n\tsr_write_reg_to(dev, SR_PRR, PRR_PHY_RST, 30000);', 1)
t = t.replace('/* p9: skip PRR deassert */',
              'sr_write_reg_to(dev, SR_PRR, 0, 30000); /* p11: PRR deassert long timeout */', 1)
p.write_text(t)
print('patch11 applied')
PYEOF
grep -n 'sr_write_reg_to\|SR_PRR' $F | head -10
export PLATFORM_VERSION=12
rm -f drivers/net/usb/sr9700.ko drivers/net/usb/sr9700.o
make ARCH=arm64 CROSS_COMPILE=/usr/bin/aarch64-linux-gnu- CC=/opt/toolchains/clang-r353983c/bin/clang CLANG_TRIPLE=aarch64-linux-gnu- KCFLAGS='-Wno-unknown-warning-option -Wno-error -Wno-gnu-variable-sized-type-not-at-end' -j4 drivers/net/usb/sr9700.ko > ~/samsung/build_patch11.log 2>&1
echo "patch11 rc=$?"
tail -4 ~/samsung/build_patch11.log
ls -l drivers/net/usb/sr9700.ko
cp drivers/net/usb/sr9700.ko /mnt/c/Users/hmadh/AppData/Local/Temp/opencode/sr9700_patch11.ko && echo PATCH11_COPIED
echo PATCH11_DONE
