"""Deterministic canonical JARs and the prototype's content-addressed zlib graph."""
import io
import json
import struct
import zipfile
import zlib

from discover import sha
from metadata import read_jar, safe_path

PREFIX = "META-INF/wwaypoints-compact/"
MAGIC = 0x57574331


def ordered_files(files):
    return sorted(files, key=lambda name: (name != "META-INF/MANIFEST.MF", name))


def canonical(files):
    """Mirror CanonicalJar.java byte for byte: UTF-8, STORED, fixed DOS date, no extras."""
    output = io.BytesIO()
    directory = io.BytesIO()
    for name in ordered_files(files):
        safe_path(name)
        encoded = name.encode("utf-8")
        if len(encoded) > 65535:
            raise ValueError("ZIP entry name exceeds the canonical JAR limit")
        data = files[name]
        crc = zlib.crc32(data)
        offset = output.tell()
        output.write(struct.pack("<IHHHHHIIIHH", 0x04034B50, 20, 0x800, 0, 0, 33,
                                 crc, len(data), len(data), len(encoded), 0))
        output.write(encoded)
        output.write(data)
        directory.write(struct.pack("<IHHHHHHIIIHHHHHII", 0x02014B50, 20, 20, 0x800, 0,
                                    0, 33, crc, len(data), len(data), len(encoded), 0,
                                    0, 0, 0, 0, offset))
        directory.write(encoded)
    offset = output.tell()
    output.write(directory.getvalue())
    output.write(struct.pack("<IHHHHIIH", 0x06054B50, 0, 0, len(files), len(files),
                             directory.tell(), offset, 0))
    return output.getvalue()


def write_utf(output, text):
    # DataInputStream.readUTF uses modified UTF-8 over UTF-16 code units.
    units = text.encode("utf-16-be", errors="surrogatepass")
    encoded = bytearray()
    for offset in range(0, len(units), 2):
        value = int.from_bytes(units[offset:offset + 2], "big")
        if 0 < value < 128:
            encoded.append(value)
        elif value < 2048:
            encoded.extend((0xC0 | (value >> 6), 0x80 | (value & 63)))
        else:
            encoded.extend((0xE0 | (value >> 12), 0x80 | ((value >> 6) & 63), 0x80 | (value & 63)))
    if len(encoded) > 65535:
        raise ValueError("Compact index string exceeds Java readUTF limit")
    output.write(struct.pack(">H", len(encoded)))
    output.write(encoded)


def read_utf(stream):
    size = struct.unpack(">H", exact_read(stream, 2))[0]
    text = exact_read(stream, size).replace(b"\xc0\x80", b"\x00").decode("utf-8", errors="surrogatepass")
    return text.encode("utf-16-be", errors="surrogatepass").decode("utf-16-be")


def exact_read(stream, count):
    data = stream.read(count)
    if len(data) != count:
        raise ValueError("Truncated compact index")
    return data


def index_bytes(pieces, payload_index):
    output = io.BytesIO()
    output.write(struct.pack(">ii", MAGIC, len(pieces)))
    for digest, piece in pieces.items():
        write_utf(output, digest)
        write_utf(output, piece["parent"])
    output.write(struct.pack(">i", len(payload_index)))
    for entry, files in payload_index.items():
        write_utf(output, entry)
        output.write(struct.pack(">i", len(files)))
        for name, digest in files:
            write_utf(output, name)
            write_utf(output, digest)
    return zlib.compress(output.getvalue(), 9)


def parse_index(data):
    stream = io.BytesIO(zlib.decompress(data))
    def integer():
        return struct.unpack(">i", exact_read(stream, 4))[0]
    if integer() != MAGIC:
        raise ValueError("Invalid compact index magic")
    count = integer()
    if count < 0 or count > 20000:
        raise ValueError("Invalid compact node count")
    pieces = {}
    for _ in range(count):
        digest, parent = read_utf(stream), read_utf(stream)
        if digest in pieces:
            raise ValueError("Duplicate compact node")
        pieces[digest] = parent
    count = integer()
    if count < 1 or count > 100:
        raise ValueError("Invalid compact payload count")
    index = {}
    for _ in range(count):
        entry, size = read_utf(stream), integer()
        if entry in index or size < 1 or size > 10000:
            raise ValueError("Invalid compact payload entry")
        files = [(read_utf(stream), read_utf(stream)) for _ in range(size)]
        if len({name for name, _ in files}) != len(files):
            raise ValueError("Duplicate compact file entry")
        for name, _ in files:
            safe_path(name)
        index[entry] = files
    if stream.read(1):
        raise ValueError("Trailing compact index bytes")
    return pieces, index


def make_model(payloads, mapping):
    preferred = mapping.get("1.21.11-neoforge")
    base = preferred if preferred is not None else payloads[0]
    decoded = {sha(data): data for data in base["files"].values()}
    depths = dict.fromkeys(decoded, 0)
    previous = {}
    pieces = {}
    index = {}
    identities = {}
    for payload in payloads:
        files = payload["files"]
        entries = []
        canonical_bytes = canonical(files)
        # Confirm canonicalization itself preserves all uncompressed file bytes.
        if read_jar(canonical_bytes) != files:
            raise ValueError("Canonical JAR changed original file bytes")
        identities[payload["entry"]] = {"originalSha256": payload["originalSha256"],
                                        "canonicalSha256": sha(canonical_bytes),
                                        "entries": len(files),
                                        "classEntries": sum(name.endswith(".class") for name in files)}
        for name in ordered_files(files):
            data = files[name]
            digest = sha(data)
            entries.append((name, digest))
            if digest not in decoded:
                packed, parent = zlib.compress(data, 9), ""
                for candidate in (base["files"].get(name), previous.get(name)):
                    if not candidate:
                        continue
                    candidate_hash = sha(candidate)
                    # The runtime decoder refuses dependency chains beyond 128 nodes.
                    if depths[candidate_hash] >= 127:
                        continue
                    compressor = zlib.compressobj(9, zdict=candidate[-32768:])
                    trial = compressor.compress(data) + compressor.flush()
                    if len(trial) < len(packed):
                        packed, parent = trial, candidate_hash
                pieces[digest] = {"parent": parent, "packed": packed}
                depths[digest] = depths[parent] + 1 if parent else 0
                decoded[digest] = data
            previous[name] = data
        index[payload["entry"]] = entries
    if len(pieces) > 20000:
        raise ValueError("Compact graph exceeds bootstrap node limit")
    return base, pieces, index, identities


def restore_all(archive):
    """Reconstruct from serialized resources only, including every dependency's hash."""
    pieces, index = parse_index(archive.read(PREFIX + "index.bin.z"))
    base = read_jar(archive.read(PREFIX + "base.bin"))
    decoded = {sha(data): data for data in base.values()}
    visiting = set()

    def decode(digest):
        if digest in decoded:
            return decoded[digest]
        if digest in visiting or len(visiting) >= 128:
            raise ValueError("Invalid compact dependency graph")
        if digest not in pieces:
            raise ValueError(f"Missing compact node: {digest}")
        visiting.add(digest)
        parent = pieces[digest]
        packed = archive.read(PREFIX + "pieces/" + digest)
        decoder = zlib.decompressobj(zdict=decode(parent)[-32768:]) if parent else zlib.decompressobj()
        data = decoder.decompress(packed, 16 * 1024 * 1024 + 1)
        if len(data) > 16 * 1024 * 1024 or decoder.unconsumed_tail:
            raise ValueError("Oversized compact block")
        data += decoder.flush()
        if not decoder.eof or decoder.unused_data or sha(data) != digest:
            raise ValueError(f"Corrupt compact block: {digest}")
        visiting.remove(digest)
        decoded[digest] = data
        return data

    # Validate unreferenced blocks too; there should be no hidden corrupt input.
    for digest in pieces:
        decode(digest)
    return {entry: {name: decode(digest) for name, digest in files} for entry, files in index.items()}


def zip_write(archive, name, data, compression=zipfile.ZIP_STORED):
    safe_path(name)
    entry = zipfile.ZipInfo(name, date_time=(1980, 1, 1, 0, 0, 0))
    entry.create_system = 0
    entry.compress_type = compression
    archive.writestr(entry, data, compresslevel=9 if compression == zipfile.ZIP_DEFLATED else None)


def metadata_stub_resources(files, game_versions):
    resources = {name: data for name, data in files.items() if not name.endswith(".class")}
    quilt = json.loads(resources["quilt.mod.json"])
    dependencies = [dependency for dependency in quilt["quilt_loader"]["depends"]
                    if dependency["id"] == "minecraft"]
    if len(dependencies) != 1 or not game_versions:
        raise ValueError("Metadata stub needs one Minecraft dependency and validated coverage")
    # Quilt interprets a bare semantic version as a compatible-major range. Nested
    # variants share one mod ID, so only the validated implementation may qualify.
    dependencies[0]["versions"] = ["=" + (game + ".0" if game.count(".") == 1 else game)
                                   for game in game_versions]
    resources["quilt.mod.json"] = (json.dumps(quilt, indent=2) + "\n").encode("utf-8")
    return resources


def metadata_stub(files, game_versions):
    output = io.BytesIO()
    with zipfile.ZipFile(output, "w") as archive:
        resources = metadata_stub_resources(files, game_versions)
        for name in ordered_files(resources):
            zip_write(archive, name, resources[name], zipfile.ZIP_DEFLATED)
    return output.getvalue()
