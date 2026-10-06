<#
.SYNOPSIS
Packages validated release JARs into compact Fabric/Quilt, Forge and NeoForge bundles.
.DESCRIPTION
Requires Python 3.11+ and javac 25+. Leaves ordinary cohort builds and publication unchanged.
Use -BuildPayloads to refresh the generated cohort collection and build the dedicated NeoForge 1.20.4
payload first. Collection is not a test gate; qualify the payloads before promotion.
#>
[CmdletBinding()]
param(
    [string] $CohortDirectory,
    [string] $DedicatedNeoForge1204Jar,
    [Parameter(Mandatory = $true)] [string] $ReportDirectory,
    [string] $ClasspathDirectory,
    [string] $OutputDirectory,
    [string] $Version,
    [string] $Python = 'python',
    [string] $Javac = 'javac',
    [switch] $BuildPayloads
)

$ErrorActionPreference = 'Stop'
$repositoryRoot = Split-Path -Parent $PSScriptRoot
$toolRoot = Join-Path $repositoryRoot 'tools/universal-bundle'
$reportPath = [IO.Path]::GetFullPath($ReportDirectory)
$repositoryPath = [IO.Path]::GetFullPath($repositoryRoot).TrimEnd('\', '/')
if ($reportPath.Equals($repositoryPath, [StringComparison]::OrdinalIgnoreCase) -or
    $reportPath.StartsWith($repositoryPath + [IO.Path]::DirectorySeparatorChar, [StringComparison]::OrdinalIgnoreCase)) {
    throw 'ReportDirectory must be outside this repository.'
}
for ($ancestor = [IO.DirectoryInfo]::new($reportPath); $null -ne $ancestor; $ancestor = $ancestor.Parent) {
    if (Test-Path -LiteralPath (Join-Path $ancestor.FullName '.git')) {
        throw 'ReportDirectory must be outside every Git repository.'
    }
}
New-Item -ItemType Directory -Path $reportPath -Force | Out-Null
$defaultCohortDirectory = Join-Path $repositoryRoot 'build/cohorts'
if (-not $CohortDirectory) { $CohortDirectory = $defaultCohortDirectory }
if ($BuildPayloads -and -not [IO.Path]::GetFullPath($CohortDirectory).TrimEnd('\', '/').Equals(
    [IO.Path]::GetFullPath($defaultCohortDirectory).TrimEnd('\', '/'), [StringComparison]::OrdinalIgnoreCase)) {
    throw 'BuildPayloads collects into build/cohorts; use custom CohortDirectory only with prebuilt inputs.'
}

function Invoke-CheckedNative {
    param([string] $Executable, [string[]] $Arguments)
    $previousPreference = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try { & $Executable @Arguments | Out-Host; $nativeExit = $LASTEXITCODE }
    finally { $ErrorActionPreference = $previousPreference }
    if ($nativeExit -ne 0) { throw "$Executable failed with exit code $nativeExit" }
}

Push-Location $repositoryRoot
try {
    if ($BuildPayloads) {
        & (Join-Path $PSScriptRoot 'build-cohorts-fast.ps1') -Clean
        Invoke-CheckedNative (Join-Path $repositoryRoot 'gradlew.bat') @(
            '-Pwwaypoints.targets=1.20.4-neoforge', ':1.20.4-neoforge:check', ':1.20.4-neoforge:build', '--console=plain'
        )
    }
    if (-not $Version) {
        $versionLine = Get-Content -LiteralPath (Join-Path $repositoryRoot 'stonecutter.properties.toml') |
            Select-String '^mod\.version\s*=\s*"([^"]+)"' | Select-Object -First 1
        if (-not $versionLine) { throw 'Cannot resolve the configured mod version.' }
        $Version = $versionLine.Matches[0].Groups[1].Value
    }
    $manifest = Join-Path $reportPath 'inputs.json'
    $discoveryArguments = @(
        (Join-Path $toolRoot 'discover.py'), '--cohort-dir', $CohortDirectory,
        '--settings', (Join-Path $repositoryRoot 'settings.gradle.kts'), '--version', $Version, '--output', $manifest
    )
    if ($DedicatedNeoForge1204Jar) {
        $discoveryArguments += @('--dedicated-neoforge-1.20.4', $DedicatedNeoForge1204Jar)
    }
    Invoke-CheckedNative $Python $discoveryArguments
    $version = (Get-Content -LiteralPath $manifest -Raw | ConvertFrom-Json).version
    if (-not $OutputDirectory) { $OutputDirectory = Join-Path $repositoryRoot 'build/compact' }
    if (-not $ClasspathDirectory) {
        $ClasspathDirectory = Join-Path $reportPath 'classpaths'
        foreach ($target in @('1.20-forge', '1.21.11-forge', '1.20.2-neoforge', '26.2-neoforge', '1.21.11-fabric', '1.21.11-quilt')) {
            Invoke-CheckedNative (Join-Path $repositoryRoot 'gradlew.bat') @(
                "-Pwwaypoints.targets=$target", "-Pwwaypoints.universalClasspathDir=$ClasspathDirectory",
                '--init-script', (Join-Path $repositoryRoot 'gradle/universal-bundle-classpaths.init.gradle'),
                ":${target}:writeUniversalBootstrapClasspath", '--console=plain'
            )
        }
    }
    $classes = Join-Path $reportPath ('bootstrap-classes-' + [Guid]::NewGuid().ToString('N'))
    Invoke-CheckedNative $Python @(
        (Join-Path $toolRoot 'compile_bootstrap.py'), '--classpath-dir', $ClasspathDirectory,
        '--output', $classes, '--javac', $Javac
    )
    foreach ($group in @(
        @{ Id = 'fabric-quilt'; Label = 'Fabric-Quilt' },
        @{ Id = 'forge'; Label = 'Forge' },
        @{ Id = 'neoforge'; Label = 'NeoForge' }
    )) {
        $bundleOutput = Join-Path $OutputDirectory "wWaypoints $version Compact $($group.Label) EXPERIMENTAL.jar"
        Invoke-CheckedNative $Python @(
            (Join-Path $toolRoot 'build.py'), '--manifest', $manifest, '--bootstrap-classes', $classes,
            '--loader-group', $group.Id, '--output', $bundleOutput, '--report-dir', $reportPath
        )
        Write-Host "[wWaypoints] Experimental $($group.Label) bundle: $bundleOutput"
    }
} finally {
    Pop-Location
}
