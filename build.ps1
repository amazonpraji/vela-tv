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
$gradleWrapper = Join-Path $PSScriptRoot 'gradlew.bat'

if (-not (Test-Path -LiteralPath $gradleWrapper -PathType Leaf)) {
    throw "Gradle wrapper not found: $gradleWrapper"
}

Push-Location $PSScriptRoot
try {
    & $gradleWrapper @Tasks --console=plain
    exit $LASTEXITCODE
}
finally {
    Pop-Location
}
