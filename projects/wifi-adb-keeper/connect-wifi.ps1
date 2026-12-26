# Connect to the A21s over WiFi ADB (port 5555).
# Usage:  powershell -ExecutionPolicy Bypass -File .\connect-wifi.ps1 [IP]
# - No USB device needed if you pass the phone IP (shown in the module README).
# - If a USB device is attached, it auto-detects the WLAN IP, enables TCP
#   mode and connects.
param([string]$Ip = "")
$ADB = "C:\platform-tools\adb.exe"

# Drop stale offline entries so tcpip/connect don't fail with duplicates.
& $ADB disconnect 192.168.137.215:5555 2>$null | Out-Null
& $ADB disconnect 192.168.1.3:5555 2>$null | Out-Null

if (-not $Ip) {
    $usb = (& $ADB devices) -match "^\S+\s+device$"
    if (-not $usb) {
        Write-Host "No USB device and no IP given. Plug USB once or pass the phone IP:"
        Write-Host "  .\connect-wifi.ps1 192.168.137.215"
        exit 1
    }
    $Ip = (& $ADB shell "ip -4 addr show wlan0 | grep inet | awk '{print \$2}' | cut -d/ -f1").Trim()
    if (-not $Ip) { Write-Host "Could not read wlan0 IP from phone."; exit 1 }
    & $ADB tcpip 5555 | Out-Null
    Start-Sleep -Seconds 3
}
& $ADB connect "${Ip}:5555"
Start-Sleep -Seconds 1
& $ADB devices
& $ADB -s "${Ip}:5555" shell "echo connected; getprop ro.product.model"
