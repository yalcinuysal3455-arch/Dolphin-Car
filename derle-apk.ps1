# Dolphin Car - tam kurulabilir imzali APK (arm64-v8a)
Set-Location -Path $PSScriptRoot
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_SDK_ROOT = "D:\Android\Sdk"
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
Write-Host "APK derleniyor (birkac dakika surer)..."
& .\gradlew.bat ':fermata:packageAutoReleaseUniversalApk' '-PABI=arm64-v8a' '-PAPP_ID_SFX=.dolphin'
if ($LASTEXITCODE -eq 0) {
    $src = Get-ChildItem -Path .\fermata\build\outputs -Recurse -Filter "fermata*auto-release*.apk" -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($src) {
        New-Item -ItemType Directory -Force -Path ..\cikti | Out-Null
        $dst = "..\cikti\Dolphin-Car-3-arm64.apk"
        Copy-Item $src.FullName $dst -Force
        Write-Host "APK: $((Resolve-Path $dst).Path)"
        Write-Host ("Boyut: {0:N0} MB" -f ((Get-Item $dst).Length / 1MB))
    } else {
        Write-Host "APK dosyasi bulunamadi, build/outputs altina bak."
    }
}
Write-Host "BITTI_KOD=$LASTEXITCODE"
