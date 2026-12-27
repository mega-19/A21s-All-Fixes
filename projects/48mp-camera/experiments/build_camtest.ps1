$ErrorActionPreference = 'Continue'
$srcRoot = 'D:\programs\2_SOFTWARE\SM-A21s\Roms\Custom roms\Android 13\pixel rom\Pixel Experience\fix-zips\48mp-camera\experiments\camtest48'
$sdk  = 'C:\apk-builds\BuildFiles\android-sdk'
$bt   = "$sdk\build-tools\34.0.0"
$jar  = "$sdk\platforms\android-34\android.jar"
$work = 'G:\a217f-48mp-work\camtest_build'
$out  = "$work\out"
New-Item -ItemType Directory -Force -Path $out, "$work\gen", "$work\classes", "$work\res" | Out-Null

Write-Output '== aapt2 compile =='
& "$bt\aapt2.exe" compile --dir "$srcRoot\res" -o "$work\res\res.zip"
if ($LASTEXITCODE -ne 0) { throw "aapt2 compile failed" }

Write-Output '== aapt2 link =='
& "$bt\aapt2.exe" link -o "$out\base-unsigned.apk" `
    -I "$jar" `
    --manifest "$srcRoot\AndroidManifest.xml" `
    --java "$work\gen" `
    --min-sdk-version 33 --target-sdk-version 33 `
    --auto-add-overlay `
    "$work\res\res.zip"
if ($LASTEXITCODE -ne 0) { throw "aapt2 link failed" }

Write-Output '== javac =='
$srcs = Get-ChildItem "$srcRoot/src","$work\gen" -Recurse -Filter *.java | ForEach-Object { $_.FullName }
& javac -source 11 -target 11 -encoding UTF-8 -nowarn -classpath "$jar" -d "$work\classes" $srcs
if ($LASTEXITCODE -ne 0) { throw "javac failed" }

Write-Output '== d8 =='
$cls = Get-ChildItem "$work\classes" -Recurse -Filter *.class | ForEach-Object { $_.FullName }
& "$bt\d8.bat" --min-api 33 --lib "$jar" --output "$out" $cls
if ($LASTEXITCODE -ne 0) { throw "d8 failed" }

Write-Output '== package =='
Push-Location $out
& "$bt\aapt.exe" add -f base-unsigned.apk classes.dex
if ($LASTEXITCODE -ne 0) { throw "aapt add failed" }
Pop-Location

Write-Output '== align + sign =='
$ksOrig = 'D:\a21s_fm\build\fm.keystore'
$ks = "$work\fm.keystore"
if (Test-Path $ksOrig) { Copy-Item $ksOrig $ks -Force }
elseif (-not (Test-Path $ks)) {
    & keytool -genkeypair -keystore $ks -storepass android -keypass android `
        -alias fmkey -keyalg RSA -keysize 2048 -validity 10000 `
        -dname "CN=A21s CamTest, O=A21s, C=EG" | Out-Null
}
& "$bt\zipalign.exe" -f 4 "$out\base-unsigned.apk" "$out\camtest-aligned.apk"
& "$bt\apksigner.bat" sign --ks $ks --ks-pass pass:android --key-pass pass:android `
    --min-sdk-version 33 --out "$out\CamTest48.apk" "$out\camtest-aligned.apk"
if ($LASTEXITCODE -ne 0) { throw "apksigner failed" }

Get-Item "$out\CamTest48.apk" | ForEach-Object { "APK: {0}  {1} bytes" -f $_.FullName, $_.Length }
Write-Output 'CAMTEST_BUILD_OK'
