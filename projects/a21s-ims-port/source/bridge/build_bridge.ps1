# Builds the AOSP IMS bridge dex, merges it into the ported SecImsService APK
# (with the bridge service declared in the manifest), signs and installs it,
# then points AOSP telephony at com.sec.imsservice via the carrier override.
param([int]$WaitSec = 10)
$ErrorActionPreference = 'Continue'

$port   = 'D:\A21s_VoLTE_Project\a21s_port'
$bridge = 'D:\A21s_VoLTE_Project\bridge'
$dl     = "$port\tools"
$bt     = "$dl\bt\android-14"
$build  = "$port\build"
$src    = "$build\imsservice_test"
$adb    = 'C:\platform-tools\adb.exe'
$jar    = 'C:\apk-builds\BuildFiles\android-sdk\platforms\android-34\android.jar'
$unsigned = "$build\imsservice_test_unsigned.apk"
$merged   = "$build\imsservice_test_bridge2.apk"
$aligned  = "$build\imsservice_test_bridge2_aligned.apk"
$signed   = "$build\imsservice_test_bridge2_signed.apk"
$goodApk  = "$bridge\rollback\SecImsService_prebridge.apk"

Write-Output "=== 0. patch manifest (bridge service) ==="
python "$bridge\patch_manifest.py" "$src\AndroidManifest.xml"
python "$bridge\patch_manifest.py" "$port\decode\imsservice\AndroidManifest.xml"
python "$bridge\patch_networkstats.py"
python "$bridge\patch_stk.py"

Write-Output "=== 0b. compile bridge ==="
$classes = "$bridge\classes"
Remove-Item $classes -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $classes | Out-Null
$bsrcs = Get-ChildItem "$bridge\src" -Recurse -Filter *.java | ForEach-Object { $_.FullName }
& javac -source 11 -target 11 -nowarn -encoding UTF-8 -classpath $jar `
    -sourcepath "$bridge\stubs\src;$bridge\src" `
    -d $classes $bsrcs 2>&1 | Select-Object -First 30
if ($LASTEXITCODE -ne 0) { throw "bridge javac failed" }

Write-Output "=== 0c. d8 bridge dex ==="
$dexdir = "$bridge\dex"
Remove-Item $dexdir -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force -Path $dexdir | Out-Null
$bclasses = Get-ChildItem "$classes\com\sec\internal\ims\bridge" -Filter *.class | ForEach-Object { $_.FullName }
& "$bt\d8.bat" --min-api 31 --lib $jar --output $dexdir $bclasses 2>&1 | Select-Object -Last 5
if ($LASTEXITCODE -ne 0) { throw "bridge d8 failed" }

Write-Output "=== 1. apktool build (existing pipeline steps 0-1 outputs reused if present) ==="
if (-not (Test-Path $unsigned)) { throw "unsigned apk missing - run build_install.ps1 steps 0-1 first" }
& java -jar "$dl\apktool.jar" b -f $src -o $unsigned 2>&1 | Select-String -Pattern 'Built apk|error|Exception' | Select-Object -Last 5
if ($LASTEXITCODE -ne 0) { throw "apktool build failed (stale unsigned apk must not be reused)" }

Write-Output "=== 2. merge dexes (proven layout + stock dexes + bridge last) ==="
$shimDex = "$port\shims\dex\classes.dex"
$shadowDex = "$port\shims\shadow\classes.dex"
$genDex = "$port\shims\gen\classes.dex"
$bridgeDex = "$dexdir\classes.dex"
python "$bridge\merge_v3.py" $unsigned $goodApk $merged $shimDex $shadowDex $genDex $bridgeDex
& "$bt\zipalign.exe" -f -p 4 $merged $aligned 2>&1 | Out-Null
& "$bt\apksigner.bat" sign --ks "$build\test.keystore" --ks-pass pass:android --key-pass pass:android `
    --v1-signing-enabled true --v2-signing-enabled true --out $signed $aligned 2>&1 | Select-Object -Last 3

Write-Output "=== 3. stage into module + deploy (adb push + replace module dir) ==="
Copy-Item $signed "$port\module\a21s_ims_port\system\priv-app\SecImsService\SecImsService.apk" -Force
& $adb root | Out-Null
& $adb wait-for-device
& $adb push "$port\module\a21s_ims_port" /data/local/tmp/ 2>&1 | Select-Object -Last 1
& $adb shell "su -c 'rm -rf /data/adb/modules/a21s_ims_port && cp -r /data/local/tmp/a21s_ims_port /data/adb/modules/a21s_ims_port && chown -R 0:0 /data/adb/modules/a21s_ims_port && find /data/adb/modules/a21s_ims_port/system -type f -exec chmod 0644 {} \; && find /data/adb/modules/a21s_ims_port -type d -exec chmod 0755 {} \; && chmod 0755 /data/adb/modules/a21s_ims_port/service.sh /data/adb/modules/a21s_ims_port/uninstall.sh && echo DEPLOY_OK'"
& $adb shell "cmd appops set com.sec.imsservice SCHEDULE_EXACT_ALARM allow" 2>&1 | Out-Null
& $adb shell "cmd appops set com.sec.imsservice USE_EXACT_ALARM allow" 2>&1 | Out-Null

Write-Output "=== 4. reboot + set carrier IMS override (feature MMTEL, slot 0) ==="
& $adb reboot 2>&1 | Out-Null
& $adb wait-for-device
$n = 0
do {
    Start-Sleep -Seconds 5; $n++
    $b = (& $adb shell getprop sys.boot_completed 2>&1 | Out-String).Trim()
} while ($b -ne '1' -and $n -lt 40)
Write-Output "boot_completed=$b after $($n*5)s"
Start-Sleep -Seconds 25
& $adb shell "cmd phone ims set-ims-service -s 0 -f 1 -c com.sec.imsservice" 2>&1 | Select-Object -First 2
Start-Sleep -Seconds $WaitSec

Write-Output "=== 5. result: telephony accounts / ims binding ==="
& $adb shell "ps -A | grep -i imsservice"
& $adb shell dumpsys telecom 2>&1 | Select-String -Pattern 'PhoneAccount:' | Select-Object -First 10
& $adb shell "cmd phone ims get-ims-service -s 0 -c -f 1"
& $adb logcat -d 2>&1 | Select-String -Pattern 'ImsResolver|ImsServiceManager|A21sImsBridge|ImsBridge' | Select-Object -Last 25
