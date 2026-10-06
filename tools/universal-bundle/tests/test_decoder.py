"""Exercise the actual Java decoder with a Python-authored storage fixture."""
import json
import os
from pathlib import Path
import shutil
import struct
import subprocess
import tempfile
import unittest

from test_universal import files, jar, packager, read_jar, sha


class JavaDecoderTest(unittest.TestCase):
    @unittest.skipUnless(shutil.which("javac") and shutil.which("java"), "Java compiler/runtime unavailable")
    def test_java_restores_python_graph_and_checks_cache_and_failures(self):
        with tempfile.TemporaryDirectory() as temporary:
            root = Path(temporary)
            classes = root / "classes"
            source = Path(__file__).resolve().parents[1] / "bootstrap/src/com/wwaypoints/bundleprototype"
            subprocess.run(["javac", "--release", "17", "-d", str(classes),
                            str(source / "CanonicalJar.java"), str(source / "CompactPayloads.java"),
                            str(Path(__file__).with_name("DecoderRegression.java"))], check=True, capture_output=True)
            # Other adapters are never loaded by this offline fixture. Native startup
            # checks compile and load their real classes against the matching APIs.
            for name in packager.BOOTSTRAP:
                path = classes / packager.PACKAGE / (name + ".class")
                if not path.exists():
                    path.write_bytes(b"\xca\xfe\xba\xbe" + struct.pack(">HH", 0, 61))
            manifest = {"version": "9.8.7", "targets": [], "payloads": []}
            for loader, game in (("fabric", "1.20"), ("neoforge", "1.21.11")):
                contents = files(loader, game, content=b"shared class prefix" * 1000 + loader.encode())
                contents["emoji/\U0001f600.txt"] = b"supplementary Unicode entry"
                input_jar = root / (loader + ".jar")
                input_jar.write_bytes(jar(contents))
                loaders = ["fabric", "quilt"] if loader == "fabric" else [loader]
                manifest["targets"].extend(game + "-" + item for item in loaders)
                manifest["payloads"].append({"file": str(input_jar), "sha256": sha(input_jar.read_bytes()),
                                             "loaders": loaders, "gameVersions": [game]})
            manifest_path = root / "inputs.json"
            manifest_path.write_text(json.dumps(manifest), encoding="utf-8")
            # The fixture's runner is not part of the mod archive.
            runner = classes / "DecoderRegression.class"
            runner_dir = root / "runner"
            runner_dir.mkdir()
            shutil.move(str(runner), runner_dir / runner.name)
            bundle = root / "universal.jar"
            packager.build(manifest_path, classes, bundle, root / "reports")
            paths = root / "restored.tsv"
            subprocess.run(["java", "-Djava.io.tmpdir=" + str(root / "cache"), "-cp",
                            os.pathsep.join([str(runner_dir), str(bundle)]), "DecoderRegression", str(paths)],
                           check=True, capture_output=True, text=True)
            restored = paths.read_text(encoding="utf-8").splitlines()
            self.assertEqual(len(restored), 2)
            for line in restored:
                entry, expected, path = line.split("\t")
                self.assertEqual(sha(Path(path).read_bytes()), expected)
                original = root / Path(entry).name
                self.assertEqual(read_jar(Path(path).read_bytes()), read_jar(original.read_bytes()))


if __name__ == "__main__":
    unittest.main()
