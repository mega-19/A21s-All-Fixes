# RD9700 USB Ethernet / إيثرنت USB (SM-A217F, kernel 4.19.132-24202344)

Bringing up a USB 2.0 10/100 Ethernet dongle (CoreChip RD9700, `0fe6:9700`, MAC `00:e0:4c:53:44:58`) on the A21s over OTG. Status: enumeration, MAC read, interface registration and link detection all proven working; traffic still stalls on this phone's full-speed host path (see Diagnosis). Phone was left clean (no module loaded).  
تشغيل محوّل إيثرنت USB 2.0 ‏10/100 (CoreChip RD9700، `0fe6:9700`) على الـA21s عبر OTG. الحالة: التعديد وقراءة الـMAC وتسجيل الواجهة وكشف اللينك كلها شغالة ومثبتة؛ الترافيك لسه بيعلّق على مسار الـfull-speed بتاع التليفون (شوف التشخيص). التليفون اتساب نضيف (من غير موديول محمّل).

## Modules (`modules/`) — all built for kernel `4.19.132-24202344`
| File | Built against | Notes |
|---|---|---|
| `sr9700_samsung.ko` | Samsung official kernel source | **Stock driver, correct one to use.** Safe (no panic); probe fails at MAC read through the FS hub path. |
| `sr9700_patch.ko` | Samsung source | Skips chip reset (`NCR_RST`) only. |
| `sr9700_patch3.ko` | Samsung source | Skips chip reset + PHY reset + BMCR/Advertise/NWAY. MAC read works, `eth0` registers, link-ups seen. |
| `sr9700_patch5.ko` | Samsung source | patch3 + skip mdio advertise/NWAY (markers). |
| `sr9700_patch7.ko` | Samsung source | patch3 base + restored PRR/BMCR/advertise (only chip reset skipped). |
| `sr9700_patch9.ko` | Samsung source | patch3 + fake carrier in `link_reset` (no mdio reads at open). Register works, TX stalls. |
| `sr9700_patch10.ko` | Samsung source | patch9 + single PRR=0 deassert write. PRR write itself stalls. |
| `sr9700_patch11.ko` | Samsung source | patch9 + PRR pulse with 30 s timeouts. Still stalls (host stop-EP timeout). |
| `sr9700.ko`, `sr9700_v2.ko` | **Generic** linux-4.19.132 | **DO NOT LOAD** — wrong headers/ABI vs Samsung kernel: MAC timeout, and v2 (skip-reset) panics the kernel on probe. Kept for the record only. |

Load test pattern:
```sh
su -c 'insmod /data/local/tmp/sr9700_samsung.ko'   # or any .ko here
```

## Source (`source/`)
- `sr9700_samsung_patched.c` — current driver source state in the Samsung
  kernel tree (patched through patch11 lineage, with SRDBG markers).
- `vendor-zip-drivers/` — the vendor driver zip as supplied, plus its
  extracted `sr9700.c/.h` and `qf9700.c/.h` (identical register protocol).
- `kconfig-device.txt` — exact config pulled from the running kernel
  (`/proc/config.gz`): `MODVERSIONS=y`, `PREEMPT=y`, `SR9700` not set in stock.
- `Module.symvers` — from the full Samsung kernel build in WSL
  (`~/samsung/kernel` inside the Ubuntu WSL distro), needed to rebuild
  modules with matching symbol CRCs.
- `scripts/` — every build/diagnostic script used (WSL build steps
  `wsl_build*.sh`, `wsl_sam_*.sh`, `wsl_patch*.sh`; phone-side checks
  `chk_*.sh`, `insmod_*.sh`, `monitor_rd.sh`, `kmsg_cap.sh`).

## Rebuild recipe (proven)
1. Samsung official source for **A217FXXSCDXE2** (exact phone build):
   `SM-A217F_CIS_12_Opensource.zip` from opensource.samsung.com
   (uploadId `12606`), extract `Kernel.tar.gz`.
2. Toolchain: AOSP Clang r353983c (kclinx mirror tarball) +
   `aarch64-linux-gnu-` binutils (Ubuntu `gcc-aarch64-linux-gnu` in WSL;
   **not** the `/mnt/c` musl-cross — `which elfedit` fails there and clang
   ends up calling `/..//bin/as`).
3. In WSL (Ubuntu):
   ```sh
   export PLATFORM_VERSION=12   # required by Samsung Kconfig macros
   make ARCH=arm64 CROSS_COMPILE=/usr/bin/aarch64-linux-gnu- \
     CC=<clang-r353983c>/bin/clang CLANG_TRIPLE=aarch64-linux-gnu- \
     exynos850-a21snsxx_defconfig
   scripts/config --module USB_NET_SR9700
   # force exact vermagic: CONFIG_LOCALVERSION="-24202344", disable AUTO
   make ... olddefconfig modules_prepare -j4
   make ... -j4        # full build (Module.symvers), resumable; -j2 if OOM
   ```
   Note: do **not** pass `EXTRA_CFLAGS` on the make command line — it
   overrides subdir `-D` flags (breaks sdcardfs). Use `KCFLAGS` only.
   Also symlink the tree's vendored clang path if the Makefile asks for
   `./toolchain/clang/.../clang-r353983c`:
   `ln -s <your-clang-r353983c> ~/samsung/kernel/toolchain/clang/host/linux-x86/clang-r353983c`

## Diagnosis summary (evidence-based)
- Dongle enumerates fine on PC (Windows, direct) and on the phone through a
  **powered** hub; direct-to-phone enumeration is flaky (power-up timing).
- Stock bind sequence: chip reset (`NCR_RST`) → read MAC (`PAR`) → PHY
  reset pulse (`PRR`) → multicast setup → PHY advertise.
- Through the phone's full-speed host path, register writes to the PHY
  reset register (`PRR`, 0x1f) stall the control endpoint >10 s; Samsung
  xhci's 5 s stop-endpoint watchdog then declares the host controller dead
  (`HC died`) and the whole bus drops until the hub is replugged / reboot.
- Skipping all resets (patch3/9) fixes bind + MAC + register + link-up
  detection, but the first TX then stalls (PHY left in reset), ending in
  the same HC-dead teardown. Catch-22 at full-speed through this host.
- **Next decisive test:** a USB3/high-speed powered hub (device then runs
  at high speed like on PC) with the **stock** `sr9700_samsung.ko`.

## Phone state at archive time
- No sr9700 module loaded, kernel stock. WiFi ADB keeper module
  (`../wifi-adb-keeper/`) installed and working (survives USB/OTG flips).
