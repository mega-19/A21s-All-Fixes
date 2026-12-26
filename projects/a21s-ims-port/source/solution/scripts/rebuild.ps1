param(
    [switch]$Deploy,
    [switch]$Reboot,
    [int]$WaitSec = 20
)
$ErrorActionPreference = 'Continue'
$dl = 'D:\a21s_port\tools'
$build = 'D:\a21s_port\build'
$bt = "$dl\bt\android-14"
$adb = 'C:\platform-tools\adb.exe'
$cp = 'D:\a21s_port\libs\android-stubs.jar'

Write-Output "=== 0. extra compile stubs (android.os.UserHandle) ==="
Remove-Item 'D:\a21s_port\libs\extrastubs_classes' -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path 'D:\a21s_port\libs\extrastubs_classes' | Out-Null
& javac -nowarn -encoding UTF-8 -d 'D:\a21s_port\libs\extrastubs_classes' 'D:\a21s_port\libs\extrastubs\android\os\UserHandle.java' 2>&1 | Select-Object -First 5
$cpAll = "$cp;D:\a21s_port\libs\extrastubs_classes"

Write-Output "=== 0a. compile shims ==="
$shim = 'D:\a21s_port\shims'
Remove-Item "$shim\classes\*" -Recurse -Force -ErrorAction SilentlyContinue
$files = @(Get-ChildItem "$shim\src" -Recurse -Filter '*.java' | ForEach-Object { $_.FullName })
if ($files) {
    & javac -source 8 -target 8 -nowarn -encoding UTF-8 -classpath $cpAll -d "$shim\classes" $files 2>&1 | Select-Object -First 15
    Remove-Item "$shim\dex" -Recurse -Force -ErrorAction SilentlyContinue
    New-Item -ItemType Directory -Force -Path "$shim\dex" | Out-Null
    $classes = @(Get-ChildItem "$shim\classes" -Recurse -Filter '*.class' | ForEach-Object { $_.FullName })
    & "$bt\d8.bat" --min-api 31 --output "$shim\dex" $classes 2>&1 | Select-Object -Last 3
}

Write-Output "=== 0b. compile shadow classes ==="
$shadow = 'D:\a21s_port\shims\src_shadow'
Remove-Item "$shim\shadow_classes" -Recurse -Force -ErrorAction SilentlyContinue
Remove-Item "$shim\shadow" -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path "$shim\shadow" | Out-Null
$files = @(Get-ChildItem $shadow -Recurse -Filter '*.java' | ForEach-Object { $_.FullName })
& javac -source 8 -target 8 -nowarn -encoding UTF-8 -classpath $cpAll -d "$shim\shadow_classes" $files 2>&1 | Select-Object -First 20
$classes = @(Get-ChildItem "$shim\shadow_classes" -Recurse -Filter '*.class' | ForEach-Object { $_.FullName })
& "$bt\d8.bat" --min-api 31 --output "$shim\shadow" $classes 2>&1 | Select-Object -Last 3

Write-Output "=== 0c. regenerate + assemble stubs ==="
python "$dl\gen_stubs.py" | Select-Object -Last 3
New-Item -ItemType Directory -Force -Path "$shim\gen" | Out-Null
& java -jar "$dl\smali.jar" a --api 31 'D:\a21s_port\stubs_smali' -o "$shim\gen\classes.dex" 2>&1 | Select-Object -Last 5

Write-Output "=== 1. patch manifest + smali ==="
python "$dl\prep_manifest.py"
python "$dl\patch_smali.py"

Write-Output "=== 2. apktool build ==="
& java -jar "$dl\apktool.jar" b -f "$build\imsservice_test" -o "$build\imsservice_test_unsigned.apk" 2>&1 |
    Select-String -Pattern 'Built apk|error|Exception' | Select-Object -Last 5

Write-Output "=== 3. add dex + align + sign ==="
python 'C:\Users\hmadh\AppData\Local\Temp\opencode\adddex.py' | Select-Object -Last 2
& "$bt\zipalign.exe" -f -p 4 "$build\imsservice_test_dex.apk" "$build\imsservice_test_aligned.apk" 2>&1 | Out-Null
& "$bt\apksigner.bat" sign --ks "$build\test.keystore" --ks-pass pass:android --key-pass pass:android --v1-signing-enabled true --v2-signing-enabled true --out "$build\imsservice_test_signed.apk" "$build\imsservice_test_aligned.apk" 2>&1 | Select-Object -Last 2
Get-Item "$build\imsservice_test_signed.apk" | ForEach-Object { "signed apk {0:N0} bytes" -f $_.Length }

Write-Output "=== 4. module ==="
python "$dl\gen_module.py" | Select-Object -First 1

if ($Deploy) {
    Write-Output "=== 5. deploy module ==="
    & $adb push 'D:\a21s_port\module\a21s_ims_port' /data/local/tmp/ 2>&1 | Select-Object -Last 1
    & $adb shell "su -c 'rm -rf /data/adb/modules/a21s_ims_port && cp -r /data/local/tmp/a21s_ims_port /data/adb/modules/a21s_ims_port && chown -R 0:0 /data/adb/modules/a21s_ims_port && find /data/adb/modules/a21s_ims_port/system -type f -exec chmod 0644 {} \; && find /data/adb/modules/a21s_ims_port -type d -exec chmod 0755 {} \; && chmod 0755 /data/adb/modules/a21s_ims_port/service.sh /data/adb/modules/a21s_ims_port/uninstall.sh'" 2>&1
}

if ($Reboot) {
    Write-Output "=== 6. reboot ==="
    & $adb reboot 2>&1
    Start-Sleep -Seconds 10
    & $adb wait-for-device 2>&1
    $n = 0
    do {
        Start-Sleep -Seconds 5
        $n++
        $b = (& $adb shell getprop sys.boot_completed 2>&1 | Out-String).Trim()
    } while ($b -ne '1' -and $n -lt 40)
    Write-Output "boot_completed=$b after $n polls"
    Start-Sleep -Seconds $WaitSec
}

Write-Output "=== 7. status ==="
& $adb shell "pidof com.sec.imsservice"
$out = & $adb logcat -d 2>&1
$n2 = ($out | Select-String -Pattern 'FATAL EXCEPTION' | Select-Object -Last 1).LineNumber
if ($n2) {
    for ($i = $n2; $i -le [Math]::Min($n2 + 24, $out.Count); $i++) { $out[$i - 1] }
} else {
    Write-Output "no fatal exception"
}
