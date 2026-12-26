#!/bin/bash
set -x
cd ~/samsung/kernel || exit 1
F=drivers/net/usb/sr9700.c
python3 - <<'PYEOF'
import pathlib, re
p = pathlib.Path('drivers/net/usb/sr9700.c')
t = p.read_text()
# 1) re-skip PHY reset writes (patch3 behavior again: they stall 10s)
t = t.replace('sr_write_reg(dev, SR_PRR, PRR_PHY_RST);', '/* p9: skip PRR assert */', 1)
t = t.replace('sr_write_reg(dev, SR_PRR, 0);', '/* p9: skip PRR deassert */', 1)
# 2) re-skip BMCR reset + advertise + nway (stall via mdio)
t = t.replace('sr_mdio_write(netdev, mii->phy_id, MII_BMCR, BMCR_RESET);', '/* p9: skip BMCR reset */', 1)
t = re.sub(r'sr_mdio_write\(netdev, mii->phy_id, MII_ADVERTISE,[^;]*;', '/* p9: skip advertise */', t, count=1, flags=re.S)
t = t.replace('mii_nway_restart(mii);', '/* p9: skip nway */', 1)
# 3) neutralize link_reset: find its function and replace body
m = re.search(r'static int sr9700_link_reset\(struct usbnet \*dev\)\s*\{', t)
print('link_reset found:', bool(m))
if m:
    i = m.end()
    depth = 1
    j = i
    while j < len(t) and depth > 0:
        if t[j] == '{':
            depth += 1
        elif t[j] == '}':
            depth -= 1
        j += 1
    body = ('\n\tpr_info("SRDBG p9 link_reset: fake carrier on, skip mdio\\n");\n'
            '\tnetif_carrier_on(dev->net);\n\treturn 0;\n')
    t = t[:i] + body + t[j-1:]
    print('link_reset replaced')
p.write_text(t)
print('patch9 applied')
PYEOF
grep -n 'p9:\|sr9700_link_reset' $F | head -12
sed -n '/sr9700_link_reset/,/^}/p' $F | head -12
export PLATFORM_VERSION=12
rm -f drivers/net/usb/sr9700.ko drivers/net/usb/sr9700.o
make ARCH=arm64 CROSS_COMPILE=/usr/bin/aarch64-linux-gnu- CC=/opt/toolchains/clang-r353983c/bin/clang CLANG_TRIPLE=aarch64-linux-gnu- KCFLAGS='-Wno-unknown-warning-option -Wno-error -Wno-gnu-variable-sized-type-not-at-end' -j4 drivers/net/usb/sr9700.ko > ~/samsung/build_patch9.log 2>&1
echo "patch9 rc=$?"
tail -4 ~/samsung/build_patch9.log
ls -l drivers/net/usb/sr9700.ko
cp drivers/net/usb/sr9700.ko /mnt/c/Users/hmadh/AppData/Local/Temp/opencode/sr9700_patch9.ko && echo PATCH9_COPIED
echo PATCH9_DONE
