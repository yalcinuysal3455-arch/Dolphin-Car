# Dolphin Car - hizli derleme kontrolu (tam APK degil, sadece Java derlemesi)
Set-Location -Path $PSScriptRoot
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_SDK_ROOT = "D:\Android\Sdk"
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
Write-Host "JAVA_HOME = $env:JAVA_HOME"
& .\gradlew.bat :fermata:compileAutoReleaseJavaWithJavac -PABI=arm64-v8a
Write-Host "BITTI_KOD=$LASTEXITCODE"
