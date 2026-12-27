# Windows helper for JDK workers that cannot read non-ASCII @argfile paths.
# The drive aliases last only for this build. No project or cache files are removed.
[CmdletBinding()]
param(
    [string] $GradleHome = '',
    [string] $CacheDirectory = '',
    [switch] $Offline,
    [switch] $Release,
    [switch] $DeviceTests
)
$ErrorActionPreference = 'Stop'
$previousHome = $env:GRADLE_USER_HOME
$oldJava = $env:JAVA_HOME
$previousLocation = Get-Location
$created = [Collections.Generic.List[string]]::new()
function Resolve-AsciiBuildDirectory([string]$Directory) {
    $real = (Resolve-Path -LiteralPath $Directory).Path
    if ($real -notmatch '[^\x00-\x7F]') { return $real }
    foreach ($code in 90..72) {
        $drive = ([string][char]$code) + ':'
        if (Test-Path -LiteralPath ($drive + '\')) { continue }
        & subst.exe $drive $real
        if ($LASTEXITCODE -eq 0) {
            $created.Add($drive)
            return $drive + '\'
        }
    }
    throw 'No free drive letter. Use an ASCII-only build directory and cache path.'
}
try {
    if (-not $CacheDirectory) {
        $CacheDirectory = $env:GRADLE_USER_HOME
        if (-not $CacheDirectory) { $CacheDirectory = Join-Path $env:USERPROFILE '.gradle' }
    }
    [void](New-Item -ItemType Directory -Path $CacheDirectory -Force)
    $env:GRADLE_USER_HOME = Resolve-AsciiBuildDirectory $CacheDirectory
    $project = Resolve-AsciiBuildDirectory $PSScriptRoot
    if ($env:JAVA_HOME) {
        # UTP resolves java.home as a directory. A bare drive root can turn into
        # a drive-relative "X:bin\java" path in a Windows child process.
        $javaRoot = (Get-Item -LiteralPath $env:JAVA_HOME).FullName
        if ($javaRoot -match '[^\x00-\x7F]' -and (Split-Path -Leaf $javaRoot) -notmatch '[^\x00-\x7F]') {
            $parent = Resolve-AsciiBuildDirectory (Split-Path -Parent $javaRoot)
            $env:JAVA_HOME = Join-Path $parent (Split-Path -Leaf $javaRoot)
        } else {
            $env:JAVA_HOME = $javaRoot
        }
        if (-not (Test-Path -LiteralPath (Join-Path $env:JAVA_HOME 'bin\java.exe') -PathType Leaf)) {
            throw 'JAVA_HOME must point to a complete JDK 17 installation.'
        }
    }
    $bat = Join-Path $project 'gradlew.bat'
    if ($GradleHome) { $bat = Join-Path (Resolve-AsciiBuildDirectory $GradleHome) 'bin\gradle.bat' }
    Set-Location -LiteralPath $project
    $tasks = @('--no-daemon','--console=plain',':app:assembleDebug',':app:testDebugUnitTest',':app:lintDebug')
    if ($Offline) { $tasks += '--offline' }
    if ($Release) { $tasks += ':app:assembleRelease' }
    if ($DeviceTests) { $tasks += ':app:connectedDebugAndroidTest' }
    & $bat @tasks
    if ($LASTEXITCODE -ne 0) { throw "Gradle finished with exit code $LASTEXITCODE" }
    Write-Output "Debug APK: $PSScriptRoot\app\build\outputs\apk\debug\app-debug.apk"
}
finally {
    Set-Location -LiteralPath $previousLocation
    $env:GRADLE_USER_HOME = $previousHome
    $env:JAVA_HOME = $oldJava
    foreach ($d in $created) {
        & subst.exe $d /D
    }
}
