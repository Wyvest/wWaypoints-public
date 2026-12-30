"""Package validated payloads and precompiled Java 17 bootstrap classes (Python 3.11+)."""
import argparse
import json
from pathlib import Path
import tempfile
import zipfile

from discover import sha, validate_manifest
from metadata import LOADERS, read_jar, safe_path
from storage import (PREFIX, canonical, index_bytes, make_model, metadata_stub,
                     metadata_stub_resources, restore_all, zip_write)

PACKAGE = "com/wwaypoints/bundleprototype/"
BOOTSTRAP = ("BundleSupport", "CanonicalJar", "CompactFabricAdapter", "CompactPayloads",
             "CompactQuiltAdapter", "ForgeLocator", "LegacyForgeLocator", "LegacyNeoLocator",
             "ModernForgeLocator", "NeoLocator")
WRAPPER_ID = "wwaypoints_compact_prototype"
LOADER_GROUPS = {"fabric-quilt": ("fabric", "quilt"), "forge": ("forge",), "neoforge": ("neoforge",)}


def outside_repository(directory):
    directory = directory.resolve()
    if any((ancestor / ".git").exists() for ancestor in (directory, *directory.parents)):
        raise ValueError("Generated report directory must be outside every Git repository")
    return directory


def compiled_classes(directory):
    classes = {}
    for path in sorted(directory.rglob("*.class")):
        name = path.relative_to(directory).as_posix()
        safe_path(name)
        stem = path.stem.split("$", 1)[0]
        if not name.startswith(PACKAGE) or stem not in BOOTSTRAP:
            raise ValueError(f"Unexpected bootstrap class: {name}")
        data = path.read_bytes()
        if len(data) < 8 or data[:4] != b"\xca\xfe\xba\xbe" or int.from_bytes(data[6:8], "big") != 61:
            raise ValueError(f"Bootstrap class must target Java 17: {name}")
        classes[name] = data
    missing = [PACKAGE + name + ".class" for name in BOOTSTRAP if PACKAGE + name + ".class" not in classes]
    if missing:
        raise ValueError("Missing bootstrap classes: " + ", ".join(missing))
    return classes


def exact_game(version):
    return version + ".0" if version.count(".") == 1 else version


def root_metadata(version, targets, stub_paths, loader_group=None, quilt_stub_paths=None):
    selected_loaders = LOADER_GROUPS[loader_group] if loader_group else LOADERS
    games = {loader: [target.rsplit("-", 1)[0] for target in targets
                      if target.endswith("-" + loader)] for loader in LOADERS}
    fabric = {"schemaVersion": 1, "id": WRAPPER_ID, "version": version,
              "name": "wWaypoints Compact Prototype", "environment": "client",
              "depends": {"fabricloader": ">=0.18.2", "java": ">=17", "wwaypoints": version,
                          "minecraft": ["=" + exact_game(game) for game in games["fabric"]]},
              "languageAdapters": {"wwaypoints_compact": "com.wwaypoints.bundleprototype.CompactFabricAdapter"},
              "jars": [{"file": path} for path in stub_paths]}
    quilt = {"schema_version": 1, "quilt_loader": {
        "intermediate_mappings": "net.fabricmc:intermediary", "group": "com.wwaypoints",
        "id": WRAPPER_ID, "version": version, "metadata": {"name": "wWaypoints Compact Prototype"},
        "depends": [{"id": "minecraft", "versions": ["=" + exact_game(game) for game in games["quilt"]]},
                    {"id": "quilt_loader", "versions": ">=0.30.0"}, {"id": "java", "versions": ">=17"},
                    {"id": "wwaypoints", "versions": version}],
        "language_adapters": {"wwaypoints_compact": "com.wwaypoints.bundleprototype.CompactQuiltAdapter"},
        "jars": stub_paths if quilt_stub_paths is None else quilt_stub_paths}, "minecraft": {"environment": "client"}}
    result = {}
    if "fabric" in selected_loaders:
        result["fabric.mod.json"] = json.dumps(fabric, indent=2).encode()
        result["quilt.mod.json"] = json.dumps(quilt, indent=2).encode()
    for loader, filename in (("forge", "mods.toml"), ("neoforge", "neoforge.mods.toml")):
        if loader not in selected_loaders:
            continue
        ranges = ",".join("[" + exact_game(game) + "]" for game in games[loader])
        descriptor = (f'modLoader="javafml"\nloaderVersion="[1,)"\nlicense="AGPL-3.0-only"\n'
                      f'[[mods]]\nmodId="{WRAPPER_ID}"\nversion="{version}"\n'
                      'displayName="wWaypoints Compact Prototype"\n'
                      f'[[dependencies.{WRAPPER_ID}]]\nmodId="minecraft"\nmandatory=true\n'
                      f'type="required"\nversionRange="{ranges}"\nordering="NONE"\nside="CLIENT"\n')
        result["META-INF/" + filename] = descriptor.encode()
    result["META-INF/wwaypoints-supported-targets.json"] = json.dumps(
        {"modVersion": version, "loaderGroup": loader_group,
         "loaders": {loader: games[loader] for loader in selected_loaders}, "supportedTargets": targets}, indent=2).encode()
    return result


def property_value(value):
    # java.util.Properties.load(InputStream) reads ISO-8859-1 and interprets escapes.
    units = value.encode("utf-16-be")
    return "".join(chr(int.from_bytes(units[i:i + 2], "big")) if 32 <= int.from_bytes(units[i:i + 2], "big") < 127
                   else "\\u" + units[i:i + 2].hex() for i in range(0, len(units), 2))


def build(manifest_path, bootstrap_dir, output, report_dir, loader_group=None):
    report_dir = outside_repository(report_dir)
    manifest = json.loads(manifest_path.read_text(encoding="utf-8-sig"))
    version, targets, payloads, mapping = validate_manifest(manifest, manifest_path.parent)
    # Validate the complete source matrix before narrowing the output artifact.
    if loader_group is not None:
        if loader_group not in LOADER_GROUPS:
            raise ValueError(f"Unsupported loader group: {loader_group}")
        selected_loaders = LOADER_GROUPS[loader_group]
        targets = [target for target in targets if target.rsplit("-", 1)[1] in selected_loaders]
        payloads = [payload for payload in payloads if any(loader in selected_loaders for loader in payload["loaders"])]
        mapping = {target: mapping[target] for target in targets}
        if not targets:
            raise ValueError(f"Manifest has no targets for loader group: {loader_group}")
        report_dir /= loader_group
    output = output.resolve()
    protected = {manifest_path.resolve(), *(Path(row["file"]) if Path(row["file"]).is_absolute()
                                          else manifest_path.parent / row["file"] for row in manifest["payloads"])}
    if output in {path.resolve() for path in protected}:
        raise ValueError("Output must not overwrite the manifest or an input payload")
    classes = compiled_classes(bootstrap_dir)
    base, pieces, index, identities = make_model(payloads, mapping)
    stubs = {payload["entry"]: metadata_stub(payload["files"], payload["gameVersions"]) for payload in payloads
             if "fabric" in payload["loaders"]}
    quilt_stubs = [payload["entry"] for payload in payloads if "quilt" in payload["loaders"]]
    selection = {target: {"entry": mapping[target]["entry"],
                          "sha256": identities[mapping[target]["entry"]]["canonicalSha256"],
                          "originalSha256": mapping[target]["originalSha256"]} for target in targets}
    properties = []
    for target, row in selection.items():
        game, loader = target.rsplit("-", 1)
        key = loader + "." + game
        properties.extend((key + ".path=" + property_value(row["entry"]), key + ".sha256=" + row["sha256"]))
    output.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.NamedTemporaryFile(prefix="compact-", suffix=".jar", dir=output.parent, delete=False) as temporary:
        temporary_path = Path(temporary.name)
    try:
        with zipfile.ZipFile(temporary_path, "w", zipfile.ZIP_STORED) as archive:
            outer_manifest = b"Manifest-Version: 1.0\r\n"
            if loader_group != "fabric-quilt":
                outer_manifest += b"FMLModType: LIBRARY\r\n"
            outer_manifest += b"Automatic-Module-Name: com.wwaypoints.bundleprototype\r\n\r\n"
            zip_write(archive, "META-INF/MANIFEST.MF", outer_manifest)
            for name, data in classes.items():
                zip_write(archive, name, data)
            for api, locator in (("net.minecraftforge.forgespi.locating.IDependencyLocator", "ForgeLocator"),
                                 ("net.neoforged.neoforgespi.locating.IDependencyLocator", "NeoLocator")):
                if loader_group == "fabric-quilt" or (loader_group == "forge" and locator == "NeoLocator"):
                    continue
                zip_write(archive, "META-INF/services/" + api, ("com.wwaypoints.bundleprototype." + locator + "\n").encode())
            zip_write(archive, PREFIX + "base.bin", base["raw"])
            zip_write(archive, PREFIX + "index.bin.z", index_bytes(pieces, index))
            for digest, piece in pieces.items():
                zip_write(archive, PREFIX + "pieces/" + digest, piece["packed"])
            for name, data in stubs.items():
                zip_write(archive, name, data)
            zip_write(archive, "META-INF/wwaypoints-bundle.properties", ("\n".join(properties) + "\n").encode("ascii"))
            for name, data in root_metadata(version, targets, list(stubs), loader_group, quilt_stubs).items():
                zip_write(archive, name, data)
        with zipfile.ZipFile(temporary_path) as archive:
            reconstructed = restore_all(archive)
            for payload in payloads:
                entry = payload["entry"]
                if reconstructed[entry] != payload["files"]:
                    raise ValueError(f"Serialized reconstruction changed original file bytes: {entry}")
                if sha(canonical(reconstructed[entry])) != identities[entry]["canonicalSha256"]:
                    raise ValueError(f"Reconstructed canonical JAR identity mismatch: {entry}")
                if entry in stubs:
                    expected = metadata_stub_resources(payload["files"], payload["gameVersions"])
                    if read_jar(archive.read(entry)) != expected:
                        raise ValueError(f"Metadata stub changed resource bytes: {entry}")
        temporary_path.replace(output)
    finally:
        temporary_path.unlink(missing_ok=True)
    audit = {"bundle": str(output), "sha256": sha(output.read_bytes()), "bytes": output.stat().st_size,
             "modVersion": version, "loaderGroup": loader_group, "mappedTargets": len(targets), "payloads": len(payloads),
             "metadataChildren": len(stubs), "bootstrapClassMajors": [61], "basePayload": base["entry"],
             "dictionaryPieces": sum(bool(piece["parent"]) for piece in pieces.values()),
             "uniqueDeltaPieces": len(pieces), "allOriginalEntriesVerified": True,
             "allSerializedPayloadsRestored": True, "runtimeTested": False}
    report_dir.mkdir(parents=True, exist_ok=True)
    for name, data in (("bundle-audit.json", audit), ("selection-map.json", selection), ("payload-identity.json", identities)):
        (report_dir / name).write_text(json.dumps(data, indent=2) + "\n", encoding="utf-8")
    return audit


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--manifest", type=Path, required=True)
    parser.add_argument("--bootstrap-classes", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--report-dir", type=Path, required=True)
    parser.add_argument("--loader-group", choices=LOADER_GROUPS, required=True)
    args = parser.parse_args()
    try:
        result = build(args.manifest, args.bootstrap_classes, args.output, args.report_dir, args.loader_group)
    except (ValueError, OSError, KeyError, zipfile.BadZipFile) as error:
        parser.exit(1, f"Compact packaging failed: {error}\n")
    print(json.dumps(result))


if __name__ == "__main__":
    main()
