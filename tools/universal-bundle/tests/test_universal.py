"""Focused standard-library packager regressions; fixtures never require Minecraft."""
import copy
import io
import json
from pathlib import Path
import random
import re
import string
import struct
import subprocess
import sys
import tempfile
import tomllib
import unittest
import warnings
import zipfile
import zlib

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

import build as packager
from discover import discover, sha, validate_manifest
from metadata import declared_targets, fabric_matches, native_matches, payload_metadata, read_jar, version_key
from storage import PREFIX, canonical, index_bytes, make_model, metadata_stub, parse_index, restore_all, zip_write


REPOSITORY = Path(__file__).resolve().parents[3]


def release_descriptors():
    """Yield the descriptor files of every release jar from the checked-in build inputs, without Gradle."""
    def listed(source, pattern):
        return re.findall(r'"([\d.]+)"', re.search(pattern + r"\((.*?)\)", source, re.S)[1])

    release = (REPOSITORY / "stonecutter.gradle.kts").read_text(encoding="utf-8")
    cohort_source = (REPOSITORY / "gradle/compatibility-cohorts.gradle.kts").read_text(encoding="utf-8")
    cohorts = [re.findall(r'"([\d.]+)"', members)
               for members in re.findall(r'MinecraftCompatibilityCohort\("[^"]+", "[^"]+", listOf\(([^)]*)\)', cohort_source)]
    properties = (REPOSITORY / "stonecutter.properties.toml").read_text(encoding="utf-8")
    version = re.search(r'^mod\.version\s*=\s*"([^"]+)"', properties, re.M)[1]
    fabric = listed(release, "val fabricReleaseAnchors = listOf")
    neoforge = ["1.20.1"] + [game for anchor in fabric if anchor != "1.20"
                             for game in ([anchor, "1.20.4"] if anchor == "1.20.3" else [anchor])]

    def expanded(name, minecraft):
        class Values(dict):
            def __missing__(self, key):
                return "logoFile" if key == "mod_icon_key" else "1"
        template = (REPOSITORY / "src/main/resources" / name).read_text(encoding="utf-8")
        return string.Template(template).substitute(Values(version=version, minecraft_version=minecraft))

    # The shared descriptor's Fabric Loader minimum, newest Minecraft first, as the Fabric build expands it.
    build_script = (REPOSITORY / "build.fabric.gradle.kts").read_text(encoding="utf-8")
    loader_block = re.search(r'"fabric_loader_version" to when \{(.*?)\n        \}', build_script, re.S)[1]
    loader_minimums = re.findall(r'>= "([\d.]+)" -> "([\d.]+)"', loader_block)
    default_loader = re.search(r'^deps\.fabric_loader\s*=\s*"([^"]+)"', properties, re.M)[1]

    def fabric_loader(anchor):
        return next((minimum for game, minimum in loader_minimums if version_key(anchor) >= version_key(game)), default_loader)

    def members(anchor):
        return next(cohort for cohort in cohorts if cohort[0] == anchor)

    for anchor in fabric:
        games = members(anchor)
        descriptor = expanded("fabric.mod.json", anchor if len(games) == 1 else f">={games[0]} <={games[-1]}")
        minecraft = json.loads(descriptor)["depends"]["minecraft"]
        yield version, {"fabric.mod.json": descriptor.encode(), "quilt.mod.json": json.dumps({"quilt_loader": {
            "id": "wwaypoints", "version": version, "depends": [
                {"id": "fabricloader", "versions": ">=" + fabric_loader(anchor)},
                {"id": "minecraft", "versions": minecraft}]}}).encode()}
    for anchor in neoforge:
        if anchor == "1.20.1":
            yield version, {"META-INF/mods.toml": expanded("META-INF/mods.toml", anchor).encode(),
                            "META-INF/MANIFEST.MF": b"Manifest-Version: 1.0\r\nWWaypoints-Loader: neoforge\r\n\r\n"}
            continue
        games = [anchor] if anchor in ("1.20.3", "1.20.4") else members(anchor)
        yield version, {"META-INF/neoforge.mods.toml": expanded("META-INF/neoforge.mods.toml",
                        anchor if len(games) == 1 else f"{games[0]},{games[-1]}").encode()}
    for game in listed(release, "val forgeVersions = listOf"):
        # Forge before 26.1 ships one jar per version.
        games = members(game) if game == "26.1" else [game]
        yield version, {"META-INF/mods.toml": expanded("META-INF/mods.toml",
                        game if len(games) == 1 else f"{games[0]},{games[-1]}").encode()}


def jar(files, reverse=False, timestamp=(2026, 1, 1, 0, 0, 0)):
    output = io.BytesIO()
    with zipfile.ZipFile(output, "w", zipfile.ZIP_DEFLATED) as archive:
        items = list(files.items())
        for name, data in reversed(items) if reverse else items:
            entry = zipfile.ZipInfo(name, timestamp)
            entry.compress_type = zipfile.ZIP_DEFLATED
            archive.writestr(entry, data)
    return output.getvalue()


def files(loader, game, version="9.8.7", maximum=None, content=b"class bytes"):
    result = {"META-INF/MANIFEST.MF": b"Manifest-Version: 1.0\r\n\r\n",
              "assets/wwaypoints/release-version.txt": version.encode(),
              "com/wwaypoints/Example.class": content, "assets/example.txt": b"same resource"}
    if loader == "fabric":
        predicate = f">={game} <={maximum}" if maximum else game
        result["fabric.mod.json"] = json.dumps({"id": "wwaypoints", "version": version,
                                                "depends": {"minecraft": predicate}}).encode()
        result["quilt.mod.json"] = json.dumps({"quilt_loader": {"id": "wwaypoints", "version": version,
            "depends": [{"id": "minecraft", "versions": predicate}]}}).encode()
    else:
        predicate = f"[{game},{maximum}]" if maximum else f"[{game}]"
        descriptor = (f'[[mods]]\nmodId="wwaypoints"\nversion="{version}"\n'
                      f'[[dependencies.wwaypoints]]\nmodId="{loader}"\nversionRange="[1,)"\n'
                      f'[[dependencies.wwaypoints]]\nmodId="minecraft"\nversionRange="{predicate}"\n')
        name = "META-INF/neoforge.mods.toml" if loader == "neoforge" else "META-INF/mods.toml"
        result[name] = descriptor.encode()
    return result


class PackagerTest(unittest.TestCase):
    def setUp(self):
        self.temporary = tempfile.TemporaryDirectory()
        self.addCleanup(self.temporary.cleanup)
        self.root = Path(self.temporary.name)
        self.targets = ["1.20-fabric", "1.20-quilt", "1.21.11-neoforge"]
        self.manifest = {"version": "9.8.7", "targets": self.targets, "payloads": []}
        for loader, game in (("fabric", "1.20"), ("neoforge", "1.21.11")):
            path = self.root / (loader + ".jar")
            raw = jar(files(loader, game))
            path.write_bytes(raw)
            self.manifest["payloads"].append({"file": path.name, "loaders": ["fabric", "quilt"] if loader == "fabric" else [loader],
                                                "gameVersions": [game], "sha256": sha(raw)})

    def validated(self, manifest=None):
        return validate_manifest(manifest or self.manifest, self.root)

    def fixture_classes(self):
        classes = self.root / "classes"
        for name in packager.BOOTSTRAP:
            path = classes / packager.PACKAGE / (name + ".class")
            path.parent.mkdir(parents=True, exist_ok=True)
            # Packager fixtures only; the Java regression compiles actual decoder classes.
            path.write_bytes(b"\xca\xfe\xba\xbe" + struct.pack(">HH", 0, 61))
        return classes

    def test_canonical_preserves_every_file_and_ignores_original_zip_order(self):
        source = {"z.bin": b"\x00\xff", "emoji/\U0001f600.txt": b"unicode", "META-INF/MANIFEST.MF": b"manifest", "empty": b""}
        first = canonical(read_jar(jar(source)))
        second = canonical(read_jar(jar(source, reverse=True, timestamp=(2020, 2, 3, 4, 5, 6))))
        self.assertEqual(first, second)
        self.assertEqual(source, read_jar(first))
        with zipfile.ZipFile(io.BytesIO(first)) as archive:
            self.assertEqual(archive.namelist()[0], "META-INF/MANIFEST.MF")
            self.assertTrue(all(entry.compress_type == zipfile.ZIP_STORED and entry.date_time == (1980, 1, 1, 0, 0, 0)
                                for entry in archive.infolist()))

    def test_modified_utf_index_roundtrips_supplementary_names(self):
        name = "emoji/\U0001f600.class"
        packed = index_bytes({"a": {"parent": ""}}, {"test.jar": [(name, "a")]})
        pieces, index = parse_index(packed)
        self.assertEqual(pieces, {"a": ""})
        self.assertEqual(index["test.jar"], [(name, "a")])

    def test_graph_dictionary_compression_restores_serialized_input_bytes(self):
        generator = random.Random(42)
        base_data = generator.randbytes(24000)
        variants = [base_data, base_data[:12000] + b"changed" + base_data[12007:],
                    base_data[:12000] + b"changed" + base_data[12007:-16] + b"further mutation"]
        payloads = [{"entry": f"p{i}.jar", "raw": jar({"same.class": value}),
                     "files": {"same.class": value}, "originalSha256": sha(jar({"same.class": value}))}
                    for i, value in enumerate(variants)]
        base, pieces, index, identities = make_model(payloads, {"1.21.11-neoforge": payloads[0]})
        self.assertTrue(any(piece["parent"] for piece in pieces.values()))
        self.assertLess(sum(len(piece["packed"]) for piece in pieces.values()), sum(len(zlib.compress(value, 9)) for value in variants[1:]) // 10)
        output = io.BytesIO()
        with zipfile.ZipFile(output, "w") as archive:
            zip_write(archive, PREFIX + "base.bin", base["raw"])
            zip_write(archive, PREFIX + "index.bin.z", index_bytes(pieces, index))
            for digest, piece in pieces.items():
                zip_write(archive, PREFIX + "pieces/" + digest, piece["packed"])
        with zipfile.ZipFile(io.BytesIO(output.getvalue())) as archive:
            restored = restore_all(archive)
        for payload in payloads:
            self.assertEqual(payload["files"], restored[payload["entry"]])
            self.assertEqual(identities[payload["entry"]]["canonicalSha256"], sha(canonical(restored[payload["entry"]])))

    def test_missing_and_duplicate_target_mapping_are_rejected(self):
        missing = copy.deepcopy(self.manifest)
        missing["payloads"].pop()
        with self.assertRaisesRegex(ValueError, "Missing target"):
            self.validated(missing)
        duplicate = copy.deepcopy(self.manifest)
        duplicate_path = self.root / "another.jar"
        duplicate_path.write_bytes((self.root / "fabric.jar").read_bytes())
        duplicate["payloads"].append(dict(duplicate["payloads"][0], file=duplicate_path.name))
        with self.assertRaisesRegex(ValueError, "Duplicate target"):
            self.validated(duplicate)

    def test_original_hash_and_version_identity_are_checked(self):
        invalid = copy.deepcopy(self.manifest)
        invalid["payloads"][0]["sha256"] = "0" * 64
        with self.assertRaisesRegex(ValueError, "SHA-256 mismatch"):
            self.validated(invalid)
        invalid = copy.deepcopy(self.manifest)
        invalid["version"] = "9.8.8"
        with self.assertRaisesRegex(ValueError, "Mod version mismatch"):
            self.validated(invalid)

    def test_release_resource_and_paired_metadata_cannot_disagree(self):
        for change, message in (("resource", "Release-version"), ("quilt", "Fabric and Quilt")):
            with self.subTest(change=change):
                source = files("fabric", "1.20")
                if change == "resource":
                    source["assets/wwaypoints/release-version.txt"] = b"9.8.8"
                else:
                    quilt = json.loads(source["quilt.mod.json"])
                    quilt["quilt_loader"]["version"] = "9.8.8"
                    source["quilt.mod.json"] = json.dumps(quilt).encode()
                raw = jar(source)
                (self.root / "fabric.jar").write_bytes(raw)
                self.manifest["payloads"][0]["sha256"] = sha(raw)
                with self.assertRaisesRegex(ValueError, message):
                    self.validated()

    def test_legacy_neoforge_identification_uses_dependency_not_descriptor_filename(self):
        source = files("neoforge", "1.20.3", maximum="1.20.4")
        source["META-INF/mods.toml"] = source.pop("META-INF/neoforge.mods.toml")
        loaders, version, games = payload_metadata(source, ["1.20.3-neoforge", "1.20.4-neoforge", "1.20.4-forge"])
        self.assertEqual((loaders, version, games), (["neoforge"], "9.8.7", ["1.20.3", "1.20.4"]))

    def test_legacy_neoforge_1201_requires_explicit_manifest_discriminator(self):
        source = files("forge", "1.20.1")
        targets = ["1.20.1-forge", "1.20.1-neoforge"]
        self.assertEqual(payload_metadata(source, targets)[0], ["forge"])
        source["META-INF/MANIFEST.MF"] = b"Manifest-Version: 1.0\r\nWWaypoints-Loader: neoforge\r\n\r\n"
        self.assertEqual(payload_metadata(source, targets), (["neoforge"], "9.8.7", ["1.20.1"]))
        raw = jar(source)
        path = self.root / "legacy-neoforge.jar"
        path.write_bytes(raw)
        manifest = {"version": "9.8.7", "targets": ["1.20.1-neoforge"], "payloads": [
            {"file": path.name, "loaders": ["neoforge"], "gameVersions": ["1.20.1"], "sha256": sha(raw)}]}
        _, _, payloads, mapping = validate_manifest(manifest, self.root)
        self.assertEqual(mapping["1.20.1-neoforge"]["files"], source)
        self.assertEqual(payloads[0]["loaders"], ["neoforge"])
        native = tomllib.loads(packager.root_metadata("9.8.7", manifest["targets"], [])["META-INF/neoforge.mods.toml"].decode())
        self.assertEqual(native["dependencies"][packager.WRAPPER_ID][0]["versionRange"], "[1.20.1]")

    def test_legacy_loader_marker_rejects_mismatched_versions_and_descriptors(self):
        for loader, game, maximum, marker in (("forge", "1.20.2", None, "neoforge"),
                                             ("forge", "1.20.1", "1.20.2", "neoforge"),
                                             ("neoforge", "1.20.1", None, "neoforge"),
                                             ("fabric", "1.20.1", None, "neoforge"),
                                             ("forge", "1.20.1", None, "forge")):
            with self.subTest(loader=loader, game=game, maximum=maximum, marker=marker):
                source = files(loader, game, maximum=maximum)
                source["META-INF/MANIFEST.MF"] = f"Manifest-Version: 1.0\nWWaypoints-Loader: {marker}\n\n".encode()
                with self.assertRaisesRegex(ValueError, "WWaypoints-Loader"):
                    payload_metadata(source, ["1.20.1-forge", "1.20.1-neoforge", "1.20.2-neoforge"])
        source = files("forge", "1.20.1")
        source["META-INF/MANIFEST.MF"] = b"WWaypoints-Loader: neoforge\nWWaypoints-Loader: neoforge\n\n"
        with self.assertRaisesRegex(ValueError, "WWaypoints-Loader"):
            payload_metadata(source, ["1.20.1-neoforge"])

    def test_manifest_cannot_fabricate_loader_or_metadata_coverage(self):
        invalid = copy.deepcopy(self.manifest)
        invalid["payloads"][0]["loaders"] = ["forge"]
        with self.assertRaisesRegex(ValueError, "loaders disagree"):
            self.validated(invalid)
        invalid = copy.deepcopy(self.manifest)
        invalid["payloads"][0]["gameVersions"] = ["1.20.1"]
        with self.assertRaisesRegex(ValueError, "coverage disagrees"):
            self.validated(invalid)

    def test_unsafe_duplicate_and_nonempty_directory_zip_entries_rejected(self):
        for name in ("../class", "/absolute", "dir\\class", "C:/class", "dir/./class", "line\nclass"):
            with self.subTest(name=name), self.assertRaisesRegex(ValueError, "Unsafe ZIP path"):
                # ZipInfo normalizes Windows backslashes when constructing the fixture.
                encoded = jar({name.replace("\\", "/"): b"bad"})
                if "\\" in name:
                    encoded = encoded.replace(name.replace("\\", "/").encode(), name.encode())
                read_jar(encoded)
        output = io.BytesIO()
        with warnings.catch_warnings():
            warnings.simplefilter("ignore", UserWarning)
            with zipfile.ZipFile(output, "w") as archive:
                archive.writestr("same", b"one")
                archive.writestr("same", b"two")
        with self.assertRaisesRegex(ValueError, "Duplicate ZIP"):
            read_jar(output.getvalue())
        with self.assertRaisesRegex(ValueError, "Nonempty directory"):
            read_jar(jar({"dir/": b"bad", "file": b"good"}))

    def test_declared_matrix_and_expanded_metadata_discovery_with_dedicated_override(self):
        settings = self.root / "settings.gradle.kts"
        settings.write_text('// forge("99.9")\nneoForge("1.20.3")\nneoForge("1.20.4")\n', encoding="utf-8")
        cohort = self.root / "cohort"
        cohort.mkdir()
        shared = cohort / "shared.jar"
        shared.write_bytes(jar(files("neoforge", "1.20.3", maximum="1.20.4")))
        dedicated = self.root / "dedicated.jar"
        dedicated.write_bytes(jar(files("neoforge", "1.20.4")))
        discovered = discover(cohort, dedicated, settings, "9.8.7")
        self.assertEqual(discovered["targets"], ["1.20.3-neoforge", "1.20.4-neoforge"])
        self.assertEqual(discovered["payloads"][0]["gameVersions"], ["1.20.3"])
        _, _, _, mapping = validate_manifest(discovered, self.root)
        self.assertTrue(mapping["1.20.4-neoforge"]["entry"].endswith("dedicated.jar"))
        discovered["payloads"].pop()
        with self.assertRaisesRegex(ValueError, "Missing target"):
            validate_manifest(discovered, self.root)
        self.assertEqual(declared_targets(settings), ["1.20.3-neoforge", "1.20.4-neoforge"])

    def test_checked_in_release_jars_cover_the_whole_target_matrix(self):
        cohort = self.root / "release"
        cohort.mkdir()
        for index, (version, descriptors) in enumerate(release_descriptors()):
            contents = {"META-INF/MANIFEST.MF": b"Manifest-Version: 1.0\r\n\r\n",
                        "assets/wwaypoints/release-version.txt": version.encode(), **descriptors}
            (cohort / f"{index:03}.jar").write_bytes(jar(contents))
        settings = REPOSITORY / "settings.gradle.kts"
        # discover() rejects missing, duplicate and undeclared targets.
        manifest = discover(cohort, None, settings, version)
        self.assertEqual(set(declared_targets(settings)) - set(manifest["targets"]), {"26.4-quilt", "26.4.1-quilt"})
        coverage = {game: row["loaders"] for row in manifest["payloads"] if "fabric" in row["loaders"]
                    for game in row["gameVersions"]}
        self.assertEqual(coverage["26.3"], ["fabric", "quilt"])
        self.assertEqual(coverage["26.4"], ["fabric"])
        self.assertEqual(coverage["26.4.1"], ["fabric"])

    def loader_bound_files(self, game, fabric_loader):
        contents = files("fabric", game, content=game.encode())
        quilt = json.loads(contents["quilt.mod.json"])
        quilt["quilt_loader"]["depends"].append({"id": "fabricloader", "versions": ">=" + fabric_loader})
        contents["quilt.mod.json"] = json.dumps(quilt).encode()
        return contents

    def test_quilt_coverage_follows_the_fabric_loader_quilt_provides(self):
        targets = ["26.3-fabric", "26.3-quilt"]
        for minimum, loaders in (("0.18.2", ["fabric", "quilt"]), ("0.19.5", ["fabric", "quilt"]),
                                 ("0.19.6", ["fabric"]), ("0.20.0", ["fabric"])):
            with self.subTest(minimum=minimum):
                self.assertEqual(payload_metadata(self.loader_bound_files("26.3", minimum), targets),
                                 (loaders, "9.8.7", ["26.3"]))
        with self.assertRaisesRegex(ValueError, "Fabric Loader predicate"):
            payload_metadata(self.loader_bound_files("26.3", "0.20.x"), targets)
        with self.assertRaisesRegex(ValueError, "coverage disagrees"):
            payload_metadata(self.loader_bound_files("26.3", "0.19.5"), ["26.3-fabric"])

    def test_bundle_does_not_offer_quilt_versions_that_cannot_start(self):
        settings = self.root / "settings.gradle.kts"
        settings.write_text('fabric("26.3")\nquilt("26.3")\nfabric("26.4")\nquilt("26.4")\nneoForge("1.20.4")\n', encoding="utf-8")
        cohort = self.root / "cohort"
        cohort.mkdir()
        (cohort / "shared-263.jar").write_bytes(jar(self.loader_bound_files("26.3", "0.19.2")))
        (cohort / "shared-264.jar").write_bytes(jar(self.loader_bound_files("26.4", "0.20.0")))
        (cohort / "neo-1204.jar").write_bytes(jar(files("neoforge", "1.20.4")))
        manifest = discover(cohort, None, settings, "9.8.7")
        self.assertEqual(manifest["targets"], ["1.20.4-neoforge", "26.3-fabric", "26.3-quilt", "26.4-fabric"])
        manifest_path = self.root / "manifest.json"
        manifest_path.write_text(json.dumps(manifest), encoding="utf-8")
        output = self.root / "fabric-quilt.jar"
        packager.build(manifest_path, self.fixture_classes(), output, self.root / "reports", "fabric-quilt")
        old, new = ("META-INF/wwaypoints-bundle/fabric/shared-" + game + ".jar" for game in ("263", "264"))
        with zipfile.ZipFile(output) as archive:
            fabric = json.loads(archive.read("fabric.mod.json"))
            quilt = json.loads(archive.read("quilt.mod.json"))["quilt_loader"]
            self.assertEqual(fabric["depends"]["minecraft"], ["=26.3.0", "=26.4.0"])
            self.assertEqual(quilt["depends"][0]["versions"], ["=26.3.0"])
            self.assertEqual([row["file"] for row in fabric["jars"]], [old, new])
            self.assertEqual(quilt["jars"], [old])
            supported = json.loads(archive.read("META-INF/wwaypoints-supported-targets.json"))
            self.assertEqual(supported["loaders"], {"fabric": ["26.3", "26.4"], "quilt": ["26.3"]})
            self.assertNotIn(b"quilt.26.4", archive.read("META-INF/wwaypoints-bundle.properties"))
            self.assertEqual(set(restore_all(archive)), {old, new})
        manifest["targets"].append("26.4-quilt")
        with self.assertRaisesRegex(ValueError, "Missing target mappings: 26.4-quilt"):
            validate_manifest(manifest, self.root)

    def test_a_missing_quilt_target_that_could_start_is_still_rejected(self):
        settings = self.root / "settings.gradle.kts"
        settings.write_text('fabric("26.2")\nquilt("26.2")\nquilt("26.3")\nneoForge("1.20.4")\n', encoding="utf-8")
        cohort = self.root / "cohort"
        cohort.mkdir()
        (cohort / "shared-262.jar").write_bytes(jar(self.loader_bound_files("26.2", "0.19.2")))
        (cohort / "neo-1204.jar").write_bytes(jar(files("neoforge", "1.20.4")))
        with self.assertRaisesRegex(ValueError, "Missing target mappings: 26.3-quilt"):
            discover(cohort, None, settings, "9.8.7")

    def test_dedicated_neoforge_already_in_cohort_directory_is_included_once(self):
        settings = self.root / "settings.gradle.kts"
        settings.write_text('neoForge("1.20.3")\nneoForge("1.20.4")\n', encoding="utf-8")
        cohort = self.root / "cohort"
        cohort.mkdir()
        (cohort / "neo-1203.jar").write_bytes(jar(files("neoforge", "1.20.3")))
        dedicated = cohort / "neo-1204.jar"
        dedicated.write_bytes(jar(files("neoforge", "1.20.4")))
        explicit = discover(cohort, dedicated, settings, "9.8.7")
        automatic = discover(cohort, None, settings, "9.8.7")
        self.assertEqual(explicit, automatic)
        self.assertEqual(len(explicit["payloads"]), 2)
        self.assertEqual(sum(row["file"] == str(dedicated.resolve()) for row in explicit["payloads"]), 1)

    def test_shared_neoforge_cohort_cannot_replace_missing_dedicated_input(self):
        settings = self.root / "settings.gradle.kts"
        settings.write_text('neoForge("1.20.3")\nneoForge("1.20.4")\n', encoding="utf-8")
        cohort = self.root / "cohort"
        cohort.mkdir()
        shared = cohort / "neo-1203-4.jar"
        shared.write_bytes(jar(files("neoforge", "1.20.3", maximum="1.20.4")))
        with self.assertRaisesRegex(ValueError, "dedicated NeoForge 1.20.4 payload is required"):
            discover(cohort, None, settings, "9.8.7")
        with self.assertRaisesRegex(ValueError, "exclusively cover NeoForge 1.20.4"):
            discover(cohort, shared, settings, "9.8.7")

    def test_explicit_external_dedicated_input_replaces_collected_singleton_only(self):
        settings = self.root / "settings.gradle.kts"
        settings.write_text('neoForge("1.20.3")\nneoForge("1.20.4")\n', encoding="utf-8")
        cohort = self.root / "cohort"
        cohort.mkdir()
        unchanged = cohort / "neo-1203.jar"
        unchanged.write_bytes(jar(files("neoforge", "1.20.3")))
        collected = cohort / "neo-1204.jar"
        collected.write_bytes(jar(files("neoforge", "1.20.4", content=b"collected implementation")))
        replacement = self.root / "replacement-1204.jar"
        replacement.write_bytes(jar(files("neoforge", "1.20.4", content=b"replacement implementation")))
        automatic = discover(cohort, None, settings, "9.8.7")
        explicit = discover(cohort, replacement, settings, "9.8.7")
        auto_rows = {tuple(row["gameVersions"]): row for row in automatic["payloads"]}
        explicit_rows = {tuple(row["gameVersions"]): row for row in explicit["payloads"]}
        self.assertEqual(len(explicit["payloads"]), 2)
        self.assertEqual(explicit_rows[("1.20.3",)], auto_rows[("1.20.3",)])
        self.assertEqual(auto_rows[("1.20.4",)]["file"], str(collected.resolve()))
        self.assertEqual(auto_rows[("1.20.4",)]["sha256"], sha(collected.read_bytes()))
        self.assertEqual(explicit_rows[("1.20.4",)]["file"], str(replacement.resolve()))
        self.assertEqual(explicit_rows[("1.20.4",)]["sha256"], sha(replacement.read_bytes()))
        self.assertNotEqual(explicit_rows[("1.20.4",)]["sha256"], auto_rows[("1.20.4",)]["sha256"])

    def test_predicates_include_numeric_boundaries_and_exact_singletons(self):
        self.assertTrue(fabric_matches(">=1.20 <=1.20.1", "1.20"))
        self.assertFalse(fabric_matches("1.20", "1.20.1"))
        self.assertTrue(fabric_matches({"all": [">=1.21.9", "<=1.21.11"]}, "1.21.10"))
        self.assertFalse(native_matches("[1.20],[1.21.9,1.21.11]", "1.20.1"))
        self.assertTrue(native_matches("[1.20],[1.21.9,1.21.11]", "1.21.10"))
        self.assertFalse(native_matches("(1.20,1.20.4)", "1.20.4"))
        with self.assertRaises(ValueError):
            fabric_matches("1.20.x", "1.20.1")

    def test_wrapper_metadata_uses_dynamic_mod_version_and_exact_games(self):
        targets = [game + "-" + loader for game in ("1.20", "1.20.1", "26.2")
                   for loader in ("fabric", "quilt", "forge", "neoforge")]
        output = packager.root_metadata("9.8.7", targets, ["stub.jar"])
        fabric = json.loads(output["fabric.mod.json"])
        self.assertEqual(fabric["version"], "9.8.7")
        self.assertEqual(fabric["depends"]["minecraft"], ["=1.20.0", "=1.20.1", "=26.2.0"])
        quilt = json.loads(output["quilt.mod.json"])["quilt_loader"]
        self.assertEqual(quilt["depends"][0]["versions"], fabric["depends"]["minecraft"])
        for name in ("META-INF/mods.toml", "META-INF/neoforge.mods.toml"):
            native = tomllib.loads(output[name].decode())
            self.assertEqual(native["mods"][0]["version"], "9.8.7")
            self.assertEqual(native["dependencies"][packager.WRAPPER_ID][0]["versionRange"], "[1.20.0],[1.20.1],[26.2.0]")

    def test_complete_build_is_deterministic_and_stubs_have_no_classes(self):
        manifest_path = self.root / "manifest.json"
        manifest_path.write_text(json.dumps(self.manifest), encoding="utf-8")
        classes = self.fixture_classes()
        first, second = self.root / "first.jar", self.root / "second.jar"
        audit = packager.build(manifest_path, classes, first, self.root / "reports")
        self.manifest["payloads"].reverse()
        self.manifest["targets"].reverse()
        manifest_path.write_text(json.dumps(self.manifest), encoding="utf-8")
        packager.build(manifest_path, classes, second, self.root / "reports")
        self.assertEqual(first.read_bytes(), second.read_bytes())
        self.assertTrue(audit["allSerializedPayloadsRestored"])
        self.assertFalse(audit["runtimeTested"])
        with zipfile.ZipFile(first) as archive:
            stub = read_jar(archive.read("META-INF/wwaypoints-bundle/fabric/fabric.jar"))
            self.assertFalse(any(name.endswith(".class") for name in stub))
            self.assertIn("fabric.mod.json", stub)

    def test_quilt_stubs_use_exact_validated_coverage_without_changing_payloads(self):
        for game_versions in (["1.21.5"], ["1.20", "1.20.1"], ["26.2"]):
            with self.subTest(game_versions=game_versions):
                original = files("fabric", game_versions[0], maximum=game_versions[-1]
                                 if len(game_versions) > 1 else None)
                quilt = json.loads(original["quilt.mod.json"])
                quilt["quilt_loader"]["depends"].append({"id": "quilt_loader", "versions": ">=0.30.0"})
                quilt["mixin"] = "wwaypoints.client.mixins.json"
                original["quilt.mod.json"] = json.dumps(quilt).encode()
                before = copy.deepcopy(original)
                stub = read_jar(metadata_stub(original, game_versions))
                actual = json.loads(stub["quilt.mod.json"])
                minecraft = actual["quilt_loader"]["depends"][0]
                expected = ["=" + (game + ".0" if game.count(".") == 1 else game) for game in game_versions]
                self.assertEqual(minecraft["versions"], expected)
                self.assertFalse(fabric_matches(minecraft["versions"], "1.21.11"))
                minecraft["versions"] = quilt["quilt_loader"]["depends"][0]["versions"]
                self.assertEqual(actual, quilt)
                self.assertEqual(original, before)
                self.assertEqual({name: data for name, data in stub.items() if name != "quilt.mod.json"},
                                 {name: data for name, data in original.items()
                                  if not name.endswith(".class") and name != "quilt.mod.json"})

    def test_serialized_payload_keeps_original_quilt_metadata_while_stub_is_exact(self):
        manifest_path = self.root / "manifest.json"
        manifest_path.write_text(json.dumps(self.manifest), encoding="utf-8")
        output = self.root / "fabric-quilt.jar"
        packager.build(manifest_path, self.fixture_classes(), output, self.root / "reports", "fabric-quilt")
        entry = "META-INF/wwaypoints-bundle/fabric/fabric.jar"
        original = read_jar((self.root / "fabric.jar").read_bytes())
        with zipfile.ZipFile(output) as archive:
            self.assertEqual(restore_all(archive)[entry], original)
            stub = read_jar(archive.read(entry))
            depends = json.loads(stub["quilt.mod.json"])["quilt_loader"]["depends"]
            self.assertEqual(depends[0]["versions"], ["=1.20.0"])
            self.assertEqual(json.loads(original["quilt.mod.json"])["quilt_loader"]["depends"][0]["versions"], "1.20")

    def test_loader_groups_preserve_selected_bytes_and_expose_only_matching_metadata(self):
        for loader in ("forge", "neoforge"):
            contents = files("forge", "1.20.1", content=(loader + " implementation").encode())
            if loader == "neoforge":
                contents["META-INF/MANIFEST.MF"] = b"Manifest-Version: 1.0\r\nWWaypoints-Loader: neoforge\r\n\r\n"
            path = self.root / (loader + "-1201.jar")
            raw = jar(contents)
            path.write_bytes(raw)
            self.manifest["targets"].append("1.20.1-" + loader)
            self.manifest["payloads"].append({"file": path.name, "loaders": [loader],
                                                "gameVersions": ["1.20.1"], "sha256": sha(raw)})
        manifest_path = self.root / "manifest.json"
        manifest_path.write_text(json.dumps(self.manifest), encoding="utf-8")
        classes = self.fixture_classes()
        descriptors = {"fabric.mod.json", "quilt.mod.json", "META-INF/mods.toml", "META-INF/neoforge.mods.toml"}
        expected_descriptors = {"fabric-quilt": {"fabric.mod.json", "quilt.mod.json"},
                                "forge": {"META-INF/mods.toml"}, "neoforge": {"META-INF/neoforge.mods.toml"}}
        forge_spi = "META-INF/services/net.minecraftforge.forgespi.locating.IDependencyLocator"
        neo_spi = "META-INF/services/net.neoforged.neoforgespi.locating.IDependencyLocator"
        expected_services = {"fabric-quilt": set(), "forge": {forge_spi}, "neoforge": {forge_spi, neo_spi}}
        for group, loaders in packager.LOADER_GROUPS.items():
            with self.subTest(group=group):
                output = self.root / (group + "-compact.jar")
                audit = packager.build(manifest_path, classes, output, self.root / "reports", group)
                report_dir = self.root / "reports" / group
                selection = json.loads((report_dir / "selection-map.json").read_text())
                identities = json.loads((report_dir / "payload-identity.json").read_text())
                expected_targets = {target for target in self.manifest["targets"] if target.rsplit("-", 1)[1] in loaders}
                self.assertEqual(set(selection), expected_targets)
                self.assertEqual(audit["loaderGroup"], group)
                self.assertEqual(audit["mappedTargets"], len(expected_targets))
                self.assertEqual(json.loads((report_dir / "bundle-audit.json").read_text()), audit)
                with zipfile.ZipFile(output) as archive:
                    names = set(archive.namelist())
                    self.assertEqual(names & descriptors, expected_descriptors[group])
                    self.assertEqual({name for name in names if name.startswith("META-INF/services/")}, expected_services[group])
                    supported = json.loads(archive.read("META-INF/wwaypoints-supported-targets.json"))
                    self.assertEqual(set(supported["loaders"]), set(loaders))
                    self.assertEqual(set(supported["supportedTargets"]), expected_targets)
                    properties = archive.read("META-INF/wwaypoints-bundle.properties").decode()
                    property_targets = {line.split(".path=", 1)[0] for line in properties.splitlines() if ".path=" in line}
                    self.assertEqual(property_targets, {target.rsplit("-", 1)[1] + "." + target.rsplit("-", 1)[0] for target in expected_targets})
                    self.assertEqual(b"FMLModType: LIBRARY" in archive.read("META-INF/MANIFEST.MF"), group != "fabric-quilt")
                    restored = restore_all(archive)
                    self.assertEqual(set(restored), set(identities))
                    for entry, contents in restored.items():
                        original = read_jar((self.root / Path(entry).name).read_bytes())
                        self.assertEqual(contents, original)
                        self.assertEqual(identities[entry]["canonicalSha256"], sha(canonical(contents)))
                        self.assertEqual(identities[entry]["originalSha256"], sha((self.root / Path(entry).name).read_bytes()))
                    if group == "fabric-quilt":
                        fabric = json.loads(archive.read("fabric.mod.json"))
                        quilt = json.loads(archive.read("quilt.mod.json"))["quilt_loader"]
                        self.assertEqual(fabric["depends"]["minecraft"], ["=1.20.0"])
                        self.assertEqual(quilt["depends"][0]["versions"], ["=1.20.0"])
                        self.assertEqual({row["file"] for row in fabric["jars"]}, set(restored))
                        self.assertEqual(set(quilt["jars"]), set(restored))
                    else:
                        self.assertFalse(any(name.endswith(".jar") for name in names))
                    if group == "neoforge":
                        legacy = selection["1.20.1-neoforge"]["entry"]
                        self.assertIn(b"WWaypoints-Loader: neoforge", restored[legacy]["META-INF/MANIFEST.MF"])
                        descriptor = tomllib.loads(archive.read("META-INF/neoforge.mods.toml").decode())
                        self.assertEqual(descriptor["dependencies"][packager.WRAPPER_ID][0]["versionRange"], "[1.20.1],[1.21.11]")

    def test_loader_group_filter_does_not_hide_invalid_unselected_input(self):
        invalid = copy.deepcopy(self.manifest)
        invalid["payloads"][1]["sha256"] = "0" * 64
        manifest_path = self.root / "manifest.json"
        manifest_path.write_text(json.dumps(invalid), encoding="utf-8")
        with self.assertRaisesRegex(ValueError, "Original SHA-256 mismatch"):
            packager.build(manifest_path, self.fixture_classes(), self.root / "fabric-quilt.jar",
                           self.root / "reports", "fabric-quilt")

    def test_cli_requires_explicit_loader_group(self):
        result = subprocess.run([sys.executable, "-B", packager.__file__, "--manifest", "inputs.json",
                                 "--bootstrap-classes", "classes", "--output", "bundle.jar", "--report-dir", "reports"],
                                capture_output=True, text=True)
        self.assertEqual(result.returncode, 2)
        self.assertIn("--loader-group", result.stderr)

    def test_corrupt_serialized_block_is_rejected(self):
        _, _, payloads, mapping = self.validated()
        base, pieces, index, _ = make_model(payloads, mapping)
        output = io.BytesIO()
        with zipfile.ZipFile(output, "w") as archive:
            zip_write(archive, PREFIX + "base.bin", base["raw"])
            zip_write(archive, PREFIX + "index.bin.z", index_bytes(pieces, index))
            for digest in pieces:
                zip_write(archive, PREFIX + "pieces/" + digest, zlib.compress(b"tampered"))
        with zipfile.ZipFile(io.BytesIO(output.getvalue())) as archive:
            with self.assertRaisesRegex(ValueError, "Corrupt compact block"):
                restore_all(archive)


if __name__ == "__main__":
    unittest.main()
