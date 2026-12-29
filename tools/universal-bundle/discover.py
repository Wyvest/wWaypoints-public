"""Create and validate a compact-bundle input manifest from expanded cohort JARs."""
import argparse
import hashlib
import json
from pathlib import Path
import re

from metadata import declared_targets, payload_metadata, read_jar, safe_path, target_key, version_key


def sha(data):
    return hashlib.sha256(data).hexdigest()


def read_payload(path, targets, version):
    raw = path.read_bytes()
    files = read_jar(raw)
    loaders, actual_version, games = payload_metadata(files, targets)
    if actual_version != version:
        raise ValueError(f"Mod version mismatch in {path}: {actual_version!r} != {version!r}")
    release = files.get("assets/wwaypoints/release-version.txt")
    if release is None or release.decode("utf-8").strip() != version:
        raise ValueError(f"Release-version resource mismatch in {path}")
    if not games:
        raise ValueError(f"No declared target covered by {path}")
    return {"file": str(path.resolve()), "loaders": loaders, "gameVersions": games, "sha256": sha(raw)}


def validate_manifest(manifest, directory):
    """Validate every independent source hash and descriptor before constructing storage."""
    version = manifest.get("version")
    if not isinstance(version, str) or not re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9.+_-]*", version):
        raise ValueError("Manifest needs a safe nonempty mod version")
    targets = manifest.get("targets", [])
    if not targets or len(targets) != len(set(targets)):
        raise ValueError("Manifest target matrix must be nonempty and unique")
    targets = sorted(targets, key=target_key)
    rows = manifest.get("payloads", [])
    if not rows or len(rows) > 100:
        raise ValueError("Manifest payload count exceeds bootstrap limits")
    payloads = []
    mapping = {}
    source_paths = set()
    resource_paths = set()
    for row in rows:
        path = (directory / row["file"]).resolve()
        if path in source_paths:
            raise ValueError(f"Duplicate source payload: {path}")
        source_paths.add(path)
        safe_path(path.name)
        raw = path.read_bytes()
        expected = row.get("sha256")
        if not isinstance(expected, str) or not re.fullmatch(r"[0-9a-f]{64}", expected) or sha(raw) != expected:
            raise ValueError(f"Original SHA-256 mismatch: {path}")
        files = read_jar(raw)
        loaders, actual_version, advertised = payload_metadata(files, targets)
        if actual_version != version:
            raise ValueError(f"Mod version mismatch: {path}")
        if files.get("assets/wwaypoints/release-version.txt", b"").decode("utf-8").strip() != version:
            raise ValueError(f"Release-version resource mismatch: {path}")
        if row.get("loaders") != loaders:
            raise ValueError(f"Manifest loaders disagree with metadata: {path}")
        games = row.get("gameVersions", [])
        if not games or len(games) != len(set(games)):
            raise ValueError(f"Invalid payload gameVersions: {path}")
        games = sorted(games, key=version_key)
        # The dedicated native 1.20.4 implementation is the only supported coverage override.
        removed = set(advertised) - set(games)
        if set(games) - set(advertised) or (removed and (loaders != ["neoforge"] or removed != {"1.20.4"})):
            raise ValueError(f"Manifest coverage disagrees with metadata: {path}")
        entry = "META-INF/wwaypoints-bundle/" + loaders[0] + "/" + path.name
        if entry in resource_paths:
            raise ValueError(f"Duplicate payload resource path: {entry}")
        resource_paths.add(entry)
        payload = {"entry": entry, "raw": raw, "files": files, "originalSha256": expected,
                   "loaders": loaders, "gameVersions": games, "removed": removed}
        payloads.append(payload)
        for loader in loaders:
            for game in games:
                target = game + "-" + loader
                if target not in targets:
                    raise ValueError(f"Undeclared target: {target}")
                if target in mapping:
                    raise ValueError(f"Duplicate target mapping: {target}")
                mapping[target] = payload
    missing = set(targets) - set(mapping)
    if missing:
        raise ValueError("Missing target mappings: " + ", ".join(sorted(missing, key=target_key)))
    for payload in payloads:
        if payload["removed"]:
            dedicated = mapping.get("1.20.4-neoforge")
            if dedicated is None or dedicated["gameVersions"] != ["1.20.4"]:
                raise ValueError("NeoForge coverage override requires a dedicated 1.20.4 payload")
    return version, targets, sorted(payloads, key=lambda item: item["entry"]), mapping


def discover(cohort_dir, dedicated, settings, version):
    targets = declared_targets(settings)
    paths = sorted(cohort_dir.glob("*.jar"))
    if not paths:
        raise ValueError("No cohort JARs found")
    rows = [read_payload(path, targets, version) for path in paths]
    # Settings also declares Quilt targets that only compile; their JARs cannot start on Quilt.
    fabric_only = {game + "-quilt" for row in rows if row["loaders"] == ["fabric"] for game in row["gameVersions"]}
    targets = [target for target in targets if target not in fabric_only]
    if dedicated is None:
        candidates = [row for row in rows if row["loaders"] == ["neoforge"] and row["gameVersions"] == ["1.20.4"]]
        if len(candidates) != 1:
            raise ValueError("Exactly one dedicated NeoForge 1.20.4 payload is required; supply --dedicated-neoforge-1.20.4")
        dedicated_row = candidates[0]
        rows.remove(dedicated_row)
    else:
        existing = [row for row in rows if Path(row["file"]).resolve() == dedicated.resolve()]
        dedicated_row = existing[0] if existing else read_payload(dedicated, targets, version)
        if existing:
            rows.remove(dedicated_row)
    if dedicated_row["loaders"] != ["neoforge"] or dedicated_row["gameVersions"] != ["1.20.4"]:
        raise ValueError("Dedicated input must exclusively cover NeoForge 1.20.4")
    if dedicated is not None:
        # An explicitly selected implementation replaces a collected singleton.
        rows = [row for row in rows if row["loaders"] != ["neoforge"] or row["gameVersions"] != ["1.20.4"]]
    for row in rows:
        if row["loaders"] == ["neoforge"] and "1.20.4" in row["gameVersions"] and len(row["gameVersions"]) > 1:
            row["gameVersions"].remove("1.20.4")
    manifest = {"version": version, "payloads": rows + [dedicated_row], "targets": targets}
    validate_manifest(manifest, Path.cwd())
    return manifest


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--cohort-dir", type=Path, required=True)
    parser.add_argument("--dedicated-neoforge-1.20.4", dest="dedicated", type=Path,
                        help="Exact NeoForge 1.20.4 JAR; otherwise discover its singleton cohort input")
    parser.add_argument("--settings", type=Path, required=True)
    parser.add_argument("--version", required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    try:
        manifest = discover(args.cohort_dir, args.dedicated, args.settings, args.version)
        args.output.parent.mkdir(parents=True, exist_ok=True)
        args.output.write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")
    except (ValueError, OSError, KeyError) as error:
        parser.exit(1, f"Manifest discovery failed: {error}\n")
    print(f"Discovered {len(manifest['payloads'])} payloads for {len(manifest['targets'])} targets")


if __name__ == "__main__":
    main()
