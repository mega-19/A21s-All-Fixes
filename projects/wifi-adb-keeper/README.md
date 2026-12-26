# WiFi ADB Keeper (SM-A217F) / حارس ADB الواي-فاي

Keeps ADB-over-WiFi (TCP port 5555) alive on the phone **without a USB cable** — it survives USB unplug, USB host (OTG) flips and reboots, so the phone stays reachable at its WLAN IP the whole time (e.g. while testing OTG devices on the single USB-C port).  
بيخلي ADB على الواي-فاي (بورت 5555) شغال دايمًا **من غير كابل USB** — بيتحمل فصل الـUSB وتبديل وضع الـOTG Host والريبووت، فالتليفون يفضل ممكن الوصول ليه بعنوانه على الشبكة طول الوقت (مثلًا وانت بتجرّب أجهزة OTG على منفذ الـUSB-C الوحيد).

## Install / التركيب (one time, needs one USB connection / مرة واحدة، محتاج توصيلة USB واحدة)
1. Flash `wifi_adb_keeper-v1.zip` in Magisk and reboot.  
   ثبّت `wifi_adb_keeper-v1.zip` من Magisk ثم أعد التشغيل.
   MD5: `6b1802ba1cf8481b405c23259a878dfb`
2. `service.sh` sets `persist.adb.tcp.port=5555` and starts `watcher.sh`, which re-enables TCP mode and restarts `adbd` whenever it drops (checked every 5 s).  
   الـ`service.sh` بيضبط `persist.adb.tcp.port=5555` وبيشغّل `watcher.sh` اللي بيرجع وضع TCP ويعيد تشغيل `adbd` كل ما يقع (فحص كل 5 ثواني).

## Connect from PC / التوصيل من الكمبيوتر
- USB attached (auto-detect IP): `powershell -ExecutionPolicy Bypass -File .\connect-wifi.ps1`  
  مع الـUSB راكب (بيكتشف الـIP لوحده): `powershell -ExecutionPolicy Bypass -File .\connect-wifi.ps1`
- No USB: `powershell -ExecutionPolicy Bypass -File .\connect-wifi.ps1 192.168.137.215`  
  من غير USB: `powershell -ExecutionPolicy Bypass -File .\connect-wifi.ps1 192.168.137.215`
  (phone IP = `ip -4 addr show wlan0` on the phone; it was 192.168.137.215 on the PC hotspot, 192.168.1.x on the home LAN).  
  (عنوان التليفون = `ip -4 addr show wlan0` على التليفون نفسه؛ كان 192.168.137.215 على هوتسبوت الكمبيوتر، و192.168.1.x على شبكة البيت.)

## Uninstall / الإزالة
Remove the module in Magisk; its `uninstall.sh` clears the persisted TCP port.  
احذف الموديول من Magisk؛ الـ`uninstall.sh` بيمسح بورت الـTCP المحفوظ.
