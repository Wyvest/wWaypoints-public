# Experimental compact bundles by loader

This opt-in packager creates three client mod JARs: one shared Fabric/Quilt bundle,
one Forge bundle and one NeoForge bundle. Each includes its supported Minecraft
versions. Normal cohort builds and release uploads are unchanged.
Python 3.11+ and a Java 25+ compiler are build tools; the mod adds no runtime dependency.

## Build

First build and qualify the ordinary cohort JARs with the repository's existing
target checks. Compact packaging cannot repair an incompatible implementation.
NeoForge 1.20.3 and 1.20.4 are separate cohort anchors because their networking
APIs differ. Both must be collected; a legacy shared 1.20.3 archive needs an
explicit dedicated 1.20.4 input instead.

```powershell
.\scripts\build-compact-bundles.ps1 `
  -ReportDirectory '../wwaypoints-reports/compact-review'
```

`-BuildPayloads` refreshes the generated `build/cohorts` collection first, then
checks/builds the dedicated 1.20.4 target. It does not run every cohort's test gate.
Custom cohort directories supply prebuilt inputs and cannot use `-BuildPayloads`.
`-CohortDirectory`, `-OutputDirectory`, `-Python`, `-Javac` and `-ClasspathDirectory` allow
explicit inputs. An existing classpath directory must contain the six JSON exports
named in `compile_bootstrap.py`; otherwise the opt-in Gradle init script resolves
the matching loader APIs. Use a fresh external report directory for each run.

Discovery derives supported targets from `settings.gradle.kts` and coverage from
the expanded input descriptors, rejects incomplete or ambiguous coverage, checks
the release resources and SHA-256s, and writes an explicit input manifest. The
optional `-DedicatedNeoForge1204Jar` overrides only that target. Build reports, input
manifests and reconstructed test files belong outside the repository.

To package one loader group from a previously reviewed full manifest directly:

```text
python tools/universal-bundle/compile_bootstrap.py --classpath-dir <exports> --output <fresh-classes> --javac <javac25>
python tools/universal-bundle/build.py --manifest <inputs.json> --bootstrap-classes <fresh-classes> --loader-group fabric-quilt --output <fabric-quilt.jar> --report-dir <external-reports>
python -m unittest discover -s tools/universal-bundle/tests -v
```

## Storage and startup

Choose `fabric-quilt`, `forge` or `neoforge`. The wrapper builds all three, with
separate reports under each group name and outputs in `build/compact` by default.

`storage.py` stores a base payload once per bundle, deduplicates entry contents by SHA-256,
and compresses changed entries with the last 32 KiB of the base or a preceding
variant as a zlib dictionary. It independently reconstructs every serialized
block and every canonical payload before packaging. Java `CompactPayloads`
reconstructs only the selected implementation and its required blocks, verifies
the canonical JAR checksum, and reuses a checksum-verified temporary cache.
Class and resource bytes are preserved; ZIP order/timestamps/compression are
normalized, so the reconstructed JAR's hash differs from the input archive hash.
Resource-only Quilt descriptors use exact validated Minecraft predicates: Quilt
interprets a bare singleton version as a compatible-major range, which otherwise
lets another implementation's resources/mixins win discovery. Only these stub
predicates change; reconstructed payload descriptors and resources retain their bytes.

Each archive contains only its group's target mappings and root loader descriptors.
Fabric/Quilt retain resource-only child descriptors with the actual `wwaypoints`
identity. An eager language adapter adds the reconstructed classes before mod
initializers and mixins. Forge/NeoForge treat the outer archive as an FML library;
dependency locators submit the selected reconstructed mod to native discovery.
The NeoForge archive also retains Forge's legacy locator SPI for NeoForge 1.20.1,
whose native fork uses Forge packages; it advertises only NeoForge in root metadata.
The separate wrapper remains `wwaypoints_compact_prototype` while the real mod ID,
release header, packages, configuration and saved data stay unchanged.

## Verification and review boundaries

Python tests cover storage, discovery and metadata failures. The standalone Java
fixture `tests/DecoderRegression.java` exercises cold reconstruction, warm reuse,
corrupt-cache repair, wrong checksums and unknown payloads, and emits each restored
path for independent ZIP-entry comparison. Compile it against each compact
JAR and run with a fresh `-Djava.io.tmpdir=<external-fixture>` and an external TSV
output path. Native startup checks must use that exact outer artifact, complete
current account options, and the repository's isolated packaged-client workflow.
Startup success does not establish gameplay, rendering, world mixins or sharing.

Before promotion, review the internal Fabric/Quilt classpath hook and Quilt's
earlier transform-cache stage, exercise gameplay and compatibility with other
mods, and qualify remaining matrix members. Cross-process cold-cache concurrency,
cache lifecycle/disk usage, interrupted writes, stricter decoder input bounds and
wrapper visibility in mod lists also require review. This is a review prototype;
it does not switch the existing public release pipeline.

## Modrinth metadata

Each bundle exposes only its group's standard root descriptors and exact versions.
`META-INF/wwaypoints-supported-targets.json` records that same coverage. Use three
Modrinth listings: Fabric/Quilt together, Forge, and NeoForge. The shared listing
would also offer Quilt 26.4 and 26.4.1, which cannot start there; see below. Fabric
API is required only for that listing; the native bundles have no Fabric API dependency.

The current matrix covers 26 Minecraft versions for Fabric, 24 for Quilt, 24 for Forge,
and 25 for NeoForge. Forge excludes 1.20.5 and 1.21.2; NeoForge excludes 1.20.
No official matching loader builds exist for those combinations. Both native
loaders include 26.4 and 26.4.1. Their Quilt nodes are compile-only until Quilt supports Fabric Loader 0.20.0.
A payload asking for a newer Fabric Loader than Quilt provides (`QUILT_FABRIC_LOADER` in
`metadata.py`) is therefore bundled for Fabric only. NeoForge 1.20.1 uses Forge packages and manifest routing;
its root upload descriptor still identifies the bundle solely as NeoForge.
