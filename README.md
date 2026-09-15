# wWaypoints

In-world waypoints with clumps, groups, and a clean editor.

Sharing automatically verifies the signed-in Minecraft account and works on the
free plan without Patreon. Optional paid Patreon membership unlocks durable
shared folders, Party Folder hosting, and the full one-time sharing matrix.

Each durable shared folder supports 100 items, including its root folder,
subfolders and groups (a simple folder can contain 99 ordinary waypoints).
Clumps count as one item and remain subject to the payload size limit.
Existing larger shared folders keep all their contents and can shrink in steps;
updates still above 100 must reduce the item count. Oversized local edits are
kept locally with a sync warning. One-time sends and Party Folders use their
existing separate limits.

Native client integrations are built for Fabric/Quilt, NeoForge, and Forge across
the supported Minecraft compatibility cohorts. Use `./gradlew buildCohorts` to
produce the complete distribution matrix.

Minecraft 26.3 uses the shared Fabric/Quilt artifact and Java 25. Quilt requires
Loader 0.30.1 or newer. Forge and NeoForge 26.3 targets are pending published
loader builds; their existing Minecraft targets remain supported.

Servers running wUtilities can advertise a connection-scoped
`wwaypoints:policy` bitmask. Clients honor controls for the entire mod,
container toggle-sneak behavior, and sign-editor popup suppression. Death
waypoints, chat coordinate capture, and Hoplite automation have no separate block.
The policy resets on disconnect and does not change the player's saved preferences.

## Development

On Windows, `runClient.bat` starts the default Minecraft 1.21.11 Fabric client.
Pass a profile name, such as `runClient.bat test-a`, to keep game and DevAuth
data isolated. The first run or a run after source/build changes refreshes a
local launch cache; repeated runs skip Gradle and start Java directly. Use
`runClient.bat test-a -Refresh` to force regeneration. Machine-specific
classpath data, mods, settings, worlds, and account credentials remain in the
ignored `build/` and `run/` directories.

See [Developer tooling](dev/README.md) for local-only diagnostics and party timing.

## License

All Rights Reserved. See `LICENSE`.
