# WiFi ADB Keeper (SM-A217F)

Keeps ADB-over-WiFi (TCP port 5555) alive on the phone **without a USB cable** —
it survives USB unplug, USB host (OTG) flips and reboots, so the phone stays
reachable at its WLAN IP the whole time (e.g. while testing OTG devices on the
single USB-C port).

## Install (one time, needs one USB connection)
1. Flash `wifi_adb_keeper-v1.zip` in Magisk and reboot.
   MD5: `6b1802ba1cf8481b405c23259a878dfb`
2. `service.sh` sets `persist.adb.tcp.port=5555` and starts `watcher.sh`,
   which re-enables TCP mode and restarts `adbd` whenever it drops
   (checked every 5 s).

## Connect from PC
- USB attached (auto-detect IP): `powershell -ExecutionPolicy Bypass -File .\connect-wifi.ps1`
- No USB: `powershell -ExecutionPolicy Bypass -File .\connect-wifi.ps1 192.168.137.215`
  (phone IP = `ip -4 addr show wlan0` on the phone; it was 192.168.137.215 on
  the PC hotspot, 192.168.1.x on the home LAN).

## Uninstall
Remove the module in Magisk; its `uninstall.sh` clears the persisted TCP port.
