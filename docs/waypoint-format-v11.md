# Waypoint format 11

Format 11 compresses saved clump geometry without changing IDs, world paths, item properties,
container membership, or the expanded runtime model. It does not raise creation or rendering limits.

## Local migration

Loading an existing clump records its original JSON and the normalized saved fields. An unrelated
save reuses that original item. Changes to the clump's own saved fields or members produce a compact
item; new clumps also use compact items. Undo copies retain the baseline. Existing explicit clumps
outside the compact decoder's limits remain explicit, even when edited, rather than losing data.

The dimension root retains `items` for legacy clumps and all other items. Compressed clumps live in
`v11Clumps`; `itemOrder` lists the combined item IDs in their original order. Only a root containing
compact clumps has `format: 11`. No conversion runs merely because a player joins a world.

The first compact save copies the previous dimension to `<dimension>.json.pre-v11.bak`, outside
rotating backup retention. Backup failure prevents that replacement. Existing rotating backups
continue normally. Old mods are unsupported with v11 files: their reader accepts `format >= 10`
but only traverses `items`, so compact clumps are absent and an old-mod save loses that section.
Restore the pre-upgrade backup to recover pre-upgrade data; later edits are not in that backup.

## Geometry

Each compact clump has `blocks` for explicit fallback members and `cuboids`:

```json
{"a":[0,64,0],"b":[9,73,9],"properties":{"name":"Stone","color":8421504,"icon":"minecraft:stone"}}
```

Both endpoints are inclusive. Every member's complete saved property object must match before
merging. Full-unit-cube `blockModelShape` metadata can merge and remains in `properties`; other
models remain explicit. The deterministic greedy X/Y/Z partition is lossless, not a minimum-box
search. Names, colors, icons and shape metadata are never blended across incompatible blocks.

Before expansion, integer coordinates must fit packed BlockPos ranges (X/Z −33554432..33554431,
Y −2048..2047), bounds must increase, and represented volume must not exceed 10,000 blocks/clump.
Volume arithmetic is bounded before multiplication. Estimated expanded member JSON is capped at
16 MiB (property bytes plus 64 bytes/position). Overlaps are rejected. Existing legacy explicit
local data keeps its older permissive loading behavior.

## Sharing and other formats

Wire snapshots put compact clumps inline in `items`, with `format: 11`; there is no duplicated
expanded wire copy. This projection never changes a clump's local migration baseline. Backends
store the compact snapshot. The client advertises `X-WWaypoints-Format: 11` on sharing requests.
Old peers receive an upgrade-required rejection before compact data is exposed or overwritten.
V10 inputs and already-frozen v10 credit retry payloads remain valid. Each logical clump costs one
waypoint credit, regardless of cuboid count.

Network validation retains the 1 MiB encoded snapshot cap and custom-model complexity caps,
adds the bounded compact expansion checks, and caps estimated expanded member bytes at 16 MiB
per snapshot. Existing v10 network count ceilings remain unchanged. These checks are separate
from the local 10,000-block creation limit. Compression is not evidence that a million-block
clump can be created or rendered safely.

Import/export dimension conversion uses the same bounded decoder and item conversion as storage.
Templates and clipboard data still use their existing expanded schemas and consume expanded
runtime members. Party conflict resolution expands bounded geometry, merges by member position,
then recompresses its output.

## Size example

The regression fixture containing 10,000 uniform blocks (20 × 10 × 50) uses 688,501 bytes
as a minified explicit block array and 121 bytes as one cuboid plus its empty fallback array:
99.982% less geometry JSON. This excludes the unchanged waypoint envelope and HTTP encoding;
irregular selections and differing member properties compress less.
