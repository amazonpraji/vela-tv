# Convenience wrapper for building Vela TV with the local portable toolchain.
# Usage:
#   .\build.ps1                              # assemble debug APK
#   .\build.ps1 :app:testDebugUnitTest       # run unit tests
#   .\build.ps1 :app:assembleDebug :app:testDebugUnitTest
param(
    [Parameter(ValueFromRemainingArguments = $true)]
    [string[]]$Tasks = @(':app:assembleDebug')
)

$ErrorActionPreference = 'Stop'

$toolchain = 'D:\tools\android-toolchain'
$jdk = Join-Path $toolchain 'jdk\jdk-21.0.13.1+2'
$sdk = Join-Path $toolchain 'sdk'
$gradle = Join-Path $toolchain 'gradle\gradle-9.9.4\bin\gradle.bat'

if (Test-Path $jdk) {
    $env:JAVA_HOME = $jdk
    $env:Path = "$jdk\bin;$env:Path"
}
if (Test-Path $sdk) {
    $env:ANDROID_HOME = $sdk
    $env:ANDROID_SDK_ROOT = $sdk
    $env:Path = "$env:Path;$sdk\platform-tools"
}

Push-Location $PSScriptRoot
try {
    if (Test-Path $gradle) {
        & $gradle @Tasks --console=plain
    }
    else {
        & (Join-Path $PSScriptRoot 'gradlew.bat') @Tasks --console=plain
    }
    exit $LASTEXITCODE
}
finally {
    Pop-Location
}
