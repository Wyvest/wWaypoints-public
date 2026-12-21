<#
.SYNOPSIS
Builds the public cohort jars one narrowed Stonecutter target at a time.

.DESCRIPTION
"gradlew buildCohorts" asks a single Gradle invocation for 52 subproject tasks, so Gradle has to
configure all of them (plus the always-included active and version-control nodes) before it can
execute anything. Every node applies Architectury Loom, ForgeGradle, or the NeoForged plugins, and
on a mechanical disk that configuration phase dominates the build.

This script instead runs one invocation per target with -Pwwaypoints.targets set, so each
invocation configures a handful of projects rather than the whole matrix. The Gradle daemon stays
warm between invocations and the build cache carries shared task output across them, so the
repeated start-up cost is small compared with what is saved.

Collected jars accumulate in build/cohorts exactly as buildCohorts leaves them.

An anchor whose jar covers several Minecraft versions also runs verifySharedJar, which fails when
the jar calls something one of those versions does not have.

.PARAMETER Targets
Explicit Stonecutter nodes to build. Defaults to the full public cohort set.

.PARAMETER Loader
Restricts the default target set to one loader: fabric, neoforge, or forge.

.PARAMETER Clean
Deletes previously collected cohort jars first, so stale versions do not linger.

.PARAMETER ContinueOnFailure
Keeps going after a target fails and reports every failure at the end.

.EXAMPLE
.\scripts\build-cohorts-fast.ps1 -Clean

.EXAMPLE
.\scripts\build-cohorts-fast.ps1 -Loader fabric -ContinueOnFailure
#>
[CmdletBinding()]
param(
    [string[]] $Targets,
    [ValidateSet('fabric', 'neoforge', 'forge')]
    [string] $Loader,
    [switch] $Clean,
    [switch] $ContinueOnFailure
)

$ErrorActionPreference = 'Stop'
$repositoryRoot = Split-Path -Parent $PSScriptRoot

$gradleWrapper = Join-Path $repositoryRoot 'gradlew.bat'
if (-not (Test-Path -LiteralPath $gradleWrapper)) { throw "Missing Gradle wrapper: $gradleWrapper" }

# Gradle writes ordinary notes ("Note: Some input files use ... a deprecated API.") to stderr.
# Under ErrorActionPreference = 'Stop', PowerShell turns a native command's stderr into a
# terminating NativeCommandError, which would abort the run on a harmless compiler note, so the
# preference is relaxed around the call and the exit code is the only success signal.
#
# Gradle's own output goes straight to the host rather than down the pipeline: anything a
# PowerShell function writes to the success stream becomes part of its return value, so letting
# the build log through here would turn the exit code into an array.
function Invoke-Gradle {
    param([string[]] $Arguments)
    $previous = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try {
        & $script:gradleWrapper @Arguments | Out-Host
    } finally {
        $ErrorActionPreference = $previous
    }
}

# Kept in step with stonecutter.gradle.kts. Only the oldest node of each compatibility group emits
# a public jar, which is why these are anchors rather than every supported Minecraft version.
$fabricAnchors = @(
    '1.20', '1.20.2', '1.20.3', '1.20.5',
    '1.21', '1.21.2', '1.21.4', '1.21.5', '1.21.6', '1.21.9', '1.21.11',
    '26.1', '26.2', '26.3', '26.4', '26.4.1'
)
$neoForgeAnchors = @('1.20.1') + @($fabricAnchors | Where-Object { $_ -ne '1.20' } | ForEach-Object {
    $_
    if ($_ -eq '1.20.3') { '1.20.4' }
})
$forgeVersions = @(
    '1.20', '1.20.1', '1.20.2', '1.20.3', '1.20.4', '1.20.6',
    '1.21', '1.21.1', '1.21.3', '1.21.4', '1.21.5', '1.21.6', '1.21.7', '1.21.8',
    '1.21.9', '1.21.10', '1.21.11', '26.1', '26.2', '26.3', '26.4', '26.4.1'
)

# Later versions served by an anchor's jar, kept in step with gradle/compatibility-cohorts.gradle.kts.
# They are configured only so verifySharedJar can link the jar against their Minecraft classes.
$sharedMembers = @{
    '1.20' = @('1.20.1'); '1.20.3' = @('1.20.4'); '1.20.5' = @('1.20.6'); '1.21' = @('1.21.1')
    '1.21.2' = @('1.21.3'); '1.21.6' = @('1.21.7', '1.21.8'); '1.21.9' = @('1.21.10')
    '26.1' = @('26.1.1', '26.1.2')
}

if (-not $Targets) {
    $Targets = @()
    if (-not $Loader -or $Loader -eq 'fabric') { $Targets += $fabricAnchors | ForEach-Object { "$_-fabric" } }
    if (-not $Loader -or $Loader -eq 'neoforge') { $Targets += $neoForgeAnchors | ForEach-Object { "$_-neoforge" } }
    if (-not $Loader -or $Loader -eq 'forge') { $Targets += $forgeVersions | ForEach-Object { "$_-forge" } }
}

if ($Clean) {
    Write-Host '[wWaypoints] Removing previously collected cohort jars...'
    Invoke-Gradle @('cleanCohorts', '--console=plain', '-Pwwaypoints.targets=1.21.11-fabric')
    if ($LASTEXITCODE -ne 0) { throw "cleanCohorts failed with exit code $LASTEXITCODE" }
}

$started = [Diagnostics.Stopwatch]::StartNew()
$failed = [Collections.Generic.List[string]]::new()
$index = 0

foreach ($target in $Targets) {
    $index++
    $elapsed = $started.Elapsed.ToString('hh\:mm\:ss')
    Write-Host "[wWaypoints] ($index/$($Targets.Count)) $target  [elapsed $elapsed]"

    $minecraft, $targetLoader = $target -split '-', 2
    $nodes = @($target)
    $tasks = @(":${target}:buildAndCollect")
    # NeoForge 1.20.3 and Forge before 26.1 ship one jar per version.
    $shared = switch ($targetLoader) {
        'fabric' { $true }
        'neoforge' { $minecraft -ne '1.20.3' }
        'forge' { $minecraft -eq '26.1' }
        default { $false }
    }
    if ($shared -and $sharedMembers.ContainsKey($minecraft)) {
        $nodes += $sharedMembers[$minecraft] | ForEach-Object { "$_-$targetLoader" }
        $tasks += ":${target}:verifySharedJar"
    }
    Invoke-Gradle ($tasks + @('--console=plain', "-Pwwaypoints.targets=$($nodes -join ',')"))
    if ($LASTEXITCODE -ne 0) {
        if (-not $ContinueOnFailure) { throw "$target failed with exit code $LASTEXITCODE" }
        Write-Warning "$target failed with exit code $LASTEXITCODE"
        $failed.Add($target)
    }
}

$started.Stop()
$collected = @(Get-ChildItem -LiteralPath (Join-Path $repositoryRoot 'build\cohorts') -Filter '*.jar' -ErrorAction SilentlyContinue)
Write-Host ''
Write-Host "[wWaypoints] Finished in $($started.Elapsed.ToString('hh\:mm\:ss')); $($collected.Count) jars in build/cohorts."
if ($failed.Count -gt 0) {
    Write-Host "[wWaypoints] Failed targets: $($failed -join ', ')"
    exit 1
}
