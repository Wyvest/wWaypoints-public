# Contributing to wWaypoints

Bug reports and support questions go to [Discord](https://discord.gg/xpWYbftpgk). For a larger
change, ask there first so we can agree on the approach before you build it.

## Build and test

You need JDK 25 to run every target. Gradle downloads the rest. The project builds many Minecraft
versions from one source tree with [Stonecutter](https://stonecutter.kikugie.dev/), so name the
target you want. For the default one:

```sh
./gradlew -Pwwaypoints.targets=1.21.11-fabric :1.21.11-fabric:check :1.21.11-fabric:build
./gradlew -Pwwaypoints.targets=1.21.11-fabric :1.21.11-fabric:runClient
```

Use `gradlew.bat` on Windows. [settings.gradle.kts](settings.gradle.kts) lists every target.

- Check each target your change affects, especially for loader adapters and Stonecutter conditions.
- Try input, UI and rendering changes in game on the affected version and loader.
- Test sharing changes with two different accounts, from both sides.

## Compatibility

- Keep the `wwaypoints` ID, package names, save locations, JSON properties, keybind IDs and preset
  IDs stable. Discuss format changes before raising a version, and cover migration in tests.
- Every backend request, including authentication and the WebSocket handshake, must send
  `X-WWaypoints-Version` from `ClientReleaseVersion.current()`. `BackendRequestVersionHeaderTest`
  enforces this.
- When you change a shared option, check defaults, presets, per-waypoint overrides, detached screens
  and settings import/export.

## Code and UI

- Keep domain rules shared and loader-specific adapters narrow. Screens handle lifecycle and
  navigation; put layout, input and actions in focused helpers. Source files stay under 1,000 lines.
- The global Label Stylist edits the active preset. The detached one edits a single waypoint. Check
  both when changing shared controls.
- Match the existing dark, outlined buttons. Draw pixel art at its native size and use nearest
  sampling when scaling.
- Keep vanilla tooltips, and check their position near screen edges at a non-default UI scale.

The [architecture guide](docs/architecture/README.md) explains how the code is organized. Update the
matching guide when your change affects it.

## Pull requests

Keep each pull request to one change. Say what it does, how you tested it and what you could not
test. Use [Conventional Commits](https://www.conventionalcommits.org/) for commit subjects, for
example `fix(ui): keep the selection after closing a popup`.

By contributing, you confirm that you have the right to submit your work and agree to license it
under the terms in [LICENSE](LICENSE), including the additional permission in [NOTICE.md](NOTICE.md).
