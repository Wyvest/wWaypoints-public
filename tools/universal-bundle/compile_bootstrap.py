"""Compile narrow loader SPI adapters using explicit, resolved API classpaths."""
import argparse
import json
import os
from pathlib import Path
import subprocess


GROUPS = [
    ("1.20-forge", ["CanonicalJar", "CompactPayloads", "BundleSupport", "ForgeLocator", "LegacyForgeLocator"]),
    ("1.21.11-forge", ["ModernForgeLocator"]),
    ("1.20.2-neoforge", ["LegacyNeoLocator"]),
    ("26.2-neoforge", ["NeoLocator"]),
    ("1.21.11-fabric", ["CompactFabricAdapter"]),
    ("1.21.11-quilt", ["CompactQuiltAdapter"]),
]


def compile_bootstrap(classpath_dir, output, javac):
    output.mkdir(parents=True, exist_ok=True)
    if any(output.rglob("*.class")):
        raise ValueError("Use a fresh bootstrap output directory to prevent stale classes")
    source = Path(__file__).parent / "bootstrap/src/com/wwaypoints/bundleprototype"
    for target, names in GROUPS:
        files = json.loads((classpath_dir / (target + ".json")).read_text(encoding="utf-8-sig"))
        if not files or not all(Path(file).is_file() for file in files):
            raise ValueError("Missing compiler input for " + target)
        classpath = os.pathsep.join([str(output.resolve()), *files])
        subprocess.run([str(javac), "--release", "17", "-cp", classpath, "-d", str(output),
                        *[str(source / (name + ".java")) for name in names]], check=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--classpath-dir", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--javac", type=Path, default=Path("javac"))
    args = parser.parse_args()
    compile_bootstrap(args.classpath_dir, args.output, args.javac)
