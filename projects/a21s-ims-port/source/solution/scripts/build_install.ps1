param(
    [string]$Src = 'D:\a21s_port\build\imsservice_test',
    [int]$WaitSec = 8
)
$ErrorActionPreference = 'Continue'
$dl = 'D:\a21s_port\tools'
$bt = "$dl\bt\android-14"
$build = 'D:\a21s_port\build'
$adb = 'C:\platform-tools\adb.exe'
$unsigned = "$build\imsservice_test_unsigned.apk"

Write-Output "=== 0. compile shims ==="
$shim = 'D:\a21s_port\shims'
Remove-Item "$shim\classes\*" -Recurse -Force -ErrorAction SilentlyContinue
$cp = 'D:\a21s_port\libs\android-stubs.jar'
$files = @(Get-ChildItem "$shim\src" -Recurse -Filter '*.java' | ForEach-Object { $_.FullName })
if ($files) {
    & javac -source 8 -target 8 -nowarn -encoding UTF-8 -classpath $cp -d "$shim\classes" $files 2>&1 | Select-Object -First 15
    Remove-Item "$shim\dex" -Recurse -Force -ErrorAction SilentlyContinue
    New-Item -ItemType Directory -Force -Path "$shim\dex" | Out-Null
    $classes = @(Get-ChildItem "$shim\classes" -Recurse -Filter '*.class' | ForEach-Object { $_.FullName })
    & "$bt\d8.bat" --min-api 31 --output "$shim\dex" $classes 2>&1 | Select-Object -Last 5
}

Write-Output "=== 0b. compile shadow classes ==="
$shadow = 'D:\a21s_port\shims\src_shadow'
if (Test-Path $shadow) {
    Remove-Item 'D:\a21s_port\shims\shadow_classes' -Recurse -Force -ErrorAction SilentlyContinue
    Remove-Item 'D:\a21s_port\shims\shadow' -Recurse -Force -ErrorAction SilentlyContinue
    New-Item -ItemType Directory -Force -Path 'D:\a21s_port\shims\shadow' | Out-Null
    $files = @(Get-ChildItem $shadow -Recurse -Filter '*.java' | ForEach-Object { $_.FullName })
    if ($files) {
        & javac -source 8 -target 8 -nowarn -encoding UTF-8 -classpath $cp -d 'D:\a21s_port\shims\shadow_classes' $files 2>&1 | Select-Object -First 15
        $classes = @(Get-ChildItem 'D:\a21s_port\shims\shadow_classes' -Recurse -Filter '*.class' | ForEach-Object { $_.FullName })
        & "$bt\d8.bat" --min-api 31 --output 'D:\a21s_port\shims\shadow' $classes 2>&1 | Select-Object -Last 5
    }
}

Write-Output "=== 0c. regenerate + assemble stubs ==="
python 'D:\a21s_port\tools\gen_stubs.py'
New-Item -ItemType Directory -Force -Path 'D:\a21s_port\shims\gen' | Out-Null
java -jar "$dl\smali.jar" a --api 31 'D:\a21s_port\stubs_smali' -o 'D:\a21s_port\shims\gen\classes.dex' 2>&1 | Select-Object -Last 8

Write-Output "=== 1. apktool build ==="
Remove-Item $unsigned -Force -ErrorAction SilentlyContinue
& java -jar "$dl\apktool.jar" b -f $Src -o $unsigned 2>&1 | Select-String -Pattern 'Built apk|error|Exception' | Select-Object -Last 5

Write-Output "=== 2. add dex + align + sign ==="
python 'C:\Users\hmadh\AppData\Local\Temp\opencode\adddex.py' | Out-Null
& "$bt\zipalign.exe" -f -p 4 "$build\imsservice_test_dex.apk" "$build\imsservice_test_aligned.apk" 2>&1 | Out-Null
& "$bt\apksigner.bat" sign --ks "$build\test.keystore" --ks-pass pass:android --key-pass pass:android --v1-signing-enabled true --v2-signing-enabled true --out "$build\imsservice_test_signed.apk" "$build\imsservice_test_aligned.apk" 2>&1 | Select-Object -Last 3

Write-Output "=== 3. install ==="
& $adb root | Out-Null
& $adb wait-for-device
& $adb install -g -r -d "$build\imsservice_test_signed.apk" 2>&1 | Select-String -Pattern 'Success|Failure|failed' | Select-Object -First 3

Write-Output "=== 3b. appops for exact alarms ==="
& $adb shell "cmd appops set com.sec.imsservice SCHEDULE_EXACT_ALARM allow" 2>&1 | Out-Null
& $adb shell "cmd appops set com.sec.imsservice USE_EXACT_ALARM allow" 2>&1 | Out-Null

Write-Output "=== 4. start service ==="
& $adb logcat -c
& $adb shell "am force-stop com.sec.imsservice" 2>&1 | Out-Null
& $adb shell "am start-foreground-service -n com.sec.imsservice/com.sec.internal.ims.imsservice.ImsService" 2>&1 | Select-Object -First 2
Start-Sleep -Seconds $WaitSec

Write-Output "=== 5. result: process ==="
& $adb shell "ps -A | grep -i imsservice"

Write-Output "=== 6. fatal / class errors ==="
& $adb logcat -d 2>&1 | Select-String -Pattern 'ImsFrameworkApp|FATAL|AndroidRuntime: java|Caused by|ClassNotFound|NoClassDefFound|NoSuchMethod|NoSuchField|Unable to|ImsService' | Select-Object -First 40
