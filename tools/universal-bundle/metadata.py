"""Expanded loader metadata and explicit Stonecutter target discovery (Python 3.11+)."""
import io
import json
import re
import tomllib
import zipfile

LOADERS = ("fabric", "quilt", "forge", "neoforge")
MOD_ID = "wwaypoints"
# Fabric Loader version that Quilt Loader 0.30.2 provides. Raise it once Quilt catches up.
QUILT_FABRIC_LOADER = (0, 19, 5)


def version_key(value):
    if not isinstance(value, str) or not re.fullmatch(r"\d+\.\d+(?:\.\d+)?", value):
        raise ValueError(f"Unsupported Minecraft version: {value!r}")
    parts = tuple(map(int, value.split(".")))
    return parts + (0,) * (3 - len(parts))


def target_key(target):
    try:
        version, loader = target.rsplit("-", 1)
    except (AttributeError, ValueError) as error:
        raise ValueError(f"Invalid target: {target!r}") from error
    if loader not in LOADERS:
        raise ValueError(f"Invalid target loader: {target!r}")
    return version_key(version), LOADERS.index(loader)


def declared_targets(settings):
    # Read only explicit declarations; never expand hardcoded compatibility cohorts.
    source = settings.read_text(encoding="utf-8-sig")
    source = re.sub(r"/\*.*?\*/", "", source, flags=re.S)
    source = re.sub(r"//[^\n]*", "", source)
    calls = re.findall(r'^\s*(fabric|quilt|forge|neoForge)\("([\d.]+)"\)\s*$', source, re.M)
    targets = [version + "-" + loader.lower() for loader, version in calls]
    if not targets or len(targets) != len(set(targets)):
        raise ValueError("Settings must declare a nonempty, unique target matrix")
    return sorted(targets, key=target_key)


def safe_path(name, directory=False):
    if not isinstance(name, str) or not name or "\\" in name or ":" in name:
        raise ValueError(f"Unsafe ZIP path: {name!r}")
    if any(ord(char) < 32 or ord(char) == 127 for char in name):
        raise ValueError(f"Unsafe ZIP path: {name!r}")
    clean = name[:-1] if directory and name.endswith("/") else name
    if any(part in ("", ".", "..") for part in clean.split("/")):
        raise ValueError(f"Unsafe ZIP path: {name!r}")
    return name


def read_jar(raw):
    """Read each entry independently, reject ambiguous names, and validate CRCs."""
    files = {}
    seen = set()
    with zipfile.ZipFile(io.BytesIO(raw)) as archive:
        for entry in archive.infolist():
            # ZipInfo may truncate NULs or normalize backslashes on Windows.
            safe_path(entry.orig_filename, entry.is_dir())
            safe_path(entry.filename, entry.is_dir())
            normalized = entry.filename.rstrip("/")
            if normalized in seen:
                raise ValueError(f"Duplicate ZIP entry: {entry.filename}")
            seen.add(normalized)
            data = archive.read(entry)
            if entry.is_dir():
                if data:
                    raise ValueError(f"Nonempty directory ZIP entry: {entry.filename}")
            else:
                if len(data) > 16 * 1024 * 1024:
                    raise ValueError(f"Entry exceeds bootstrap limit: {entry.filename}")
                files[entry.filename] = data
    if not files or len(files) > 10000:
        raise ValueError("Payload file count exceeds bootstrap limits")
    return files


def fabric_matches(specification, version):
    """Evaluate the expanded numeric predicates used by this repository."""
    if isinstance(specification, list):
        return any(fabric_matches(item, version) for item in specification)
    if isinstance(specification, dict):
        if set(specification) == {"all"}:
            return all(fabric_matches(item, version) for item in specification["all"])
        if set(specification) == {"any"}:
            return any(fabric_matches(item, version) for item in specification["any"])
        raise ValueError(f"Unsupported Minecraft predicate: {specification!r}")
    if not isinstance(specification, str) or not specification.strip():
        raise ValueError("Missing Minecraft predicate")
    result = True
    actual = version_key(version)
    for token in specification.split():
        match = re.fullmatch(r"(>=|<=|>|<|=)?(\d+\.\d+(?:\.\d+)?)", token)
        if not match:
            raise ValueError(f"Unsupported Minecraft predicate: {token!r}")
        operator, boundary = match.groups()
        expected = version_key(boundary)
        comparisons = {None: actual == expected, "=": actual == expected,
                       ">=": actual >= expected, "<=": actual <= expected,
                       ">": actual > expected, "<": actual < expected}
        result = result and comparisons[operator]
    return result


def native_matches(specification, version):
    if not isinstance(specification, str) or not specification:
        raise ValueError("Missing native Minecraft range")
    actual = version_key(version)
    clauses = re.findall(r"[\[(][^\[\]()]*[\])]", specification)
    if not clauses or ",".join(clauses) != specification:
        raise ValueError(f"Unsupported native Minecraft range: {specification!r}")
    result = False
    for clause in clauses:
        bounds = clause[1:-1].split(",")
        if len(bounds) == 1:
            if clause[0] != "[" or clause[-1] != "]":
                raise ValueError(f"Invalid singleton range: {clause}")
            matches = actual == version_key(bounds[0])
        elif len(bounds) == 2:
            lower, upper = bounds
            matches = (not lower or (actual >= version_key(lower) if clause[0] == "["
                                     else actual > version_key(lower)))
            matches = matches and (not upper or (actual <= version_key(upper) if clause[-1] == "]"
                                                else actual < version_key(upper)))
        else:
            raise ValueError(f"Invalid native range: {clause}")
        result = result or matches
    return result


def loader_marker(files):
    """Read the optional legacy loader discriminator from JAR main attributes."""
    manifest = files.get("META-INF/MANIFEST.MF", b"").decode("utf-8")
    attributes = []
    for line in manifest.splitlines():
        if not line:
            break
        if line.startswith(" ") and attributes:
            attributes[-1] += line[1:]
        else:
            attributes.append(line)
    values = [line.split(":", 1)[1].strip() for line in attributes
              if ":" in line and line.split(":", 1)[0].lower() == "wwaypoints-loader"]
    if len(values) > 1 or (values and values[0] != "neoforge"):
        raise ValueError("Invalid WWaypoints-Loader manifest marker")
    return values[0] if values else None


def quilt_can_start(quilt):
    """Whether Quilt provides the Fabric Loader version that the Quilt descriptor asks for."""
    ranges = [dep["versions"] for dep in quilt["depends"] if dep["id"] == "fabricloader"]
    for minimum in ranges:
        match = re.fullmatch(r">=(\d+)\.(\d+)\.(\d+)", minimum) if isinstance(minimum, str) else None
        if not match:
            raise ValueError(f"Unsupported Fabric Loader predicate: {minimum!r}")
        if tuple(map(int, match.groups())) > QUILT_FABRIC_LOADER:
            return False
    return True


def payload_metadata(files, targets):
    """Return loaders, mod version, and coverage from the actual expanded descriptors."""
    by_loader = {loader: [target.rsplit("-", 1)[0] for target in targets
                          if target.endswith("-" + loader)] for loader in LOADERS}
    marker = loader_marker(files)
    if "fabric.mod.json" in files:
        if marker:
            raise ValueError("WWaypoints-Loader marker is only valid for legacy NeoForge 1.20.1")
        fabric = json.loads(files["fabric.mod.json"])
        quilt = json.loads(files["quilt.mod.json"])["quilt_loader"]
        if fabric["id"] != MOD_ID or quilt["id"] != MOD_ID:
            raise ValueError("Payload mod ID must be wwaypoints")
        if fabric["version"] != quilt["version"]:
            raise ValueError("Fabric and Quilt versions disagree")
        quilt_mc = [dep["versions"] for dep in quilt["depends"] if dep["id"] == "minecraft"]
        if len(quilt_mc) != 1:
            raise ValueError("Quilt must have exactly one Minecraft dependency")
        fabric_games = [v for v in by_loader["fabric"] if fabric_matches(fabric["depends"]["minecraft"], v)]
        if not quilt_can_start(quilt):
            return ["fabric"], str(fabric["version"]), fabric_games
        quilt_games = [v for v in by_loader["quilt"] if fabric_matches(quilt_mc[0], v)]
        if fabric_games != quilt_games:
            raise ValueError("Fabric/Quilt target coverage disagrees")
        return ["fabric", "quilt"], str(fabric["version"]), fabric_games
    descriptors = [name for name in ("META-INF/mods.toml", "META-INF/neoforge.mods.toml") if name in files]
    if len(descriptors) != 1:
        raise ValueError("Expected one native descriptor or paired Fabric/Quilt metadata")
    native = tomllib.loads(files[descriptors[0]].decode("utf-8"))
    mods = [mod for mod in native["mods"] if mod["modId"] == MOD_ID]
    dependencies = native["dependencies"][MOD_ID]
    loaders = [dep["modId"] for dep in dependencies if dep["modId"] in ("forge", "neoforge")]
    mc = [dep["versionRange"] for dep in dependencies if dep["modId"] == "minecraft"]
    if len(mods) != 1 or len(loaders) != 1 or len(mc) != 1:
        raise ValueError("Native metadata has ambiguous mod, loader, or Minecraft dependency")
    loader = loaders[0]
    if marker:
        # Official NeoForge 1.20.1 retained Forge's metadata/runtime namespaces.
        # Only this explicit discriminator separates the two implementations.
        if loader != "forge" or descriptors[0] != "META-INF/mods.toml" or mc[0] != "[1.20.1]":
            raise ValueError("WWaypoints-Loader marker is only valid for legacy NeoForge 1.20.1")
        loader = marker
    games = [v for v in by_loader[loader] if native_matches(mc[0], v)]
    return [loader], str(mods[0]["version"]), games
