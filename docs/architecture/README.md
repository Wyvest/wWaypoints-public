# wWaypoints codebase guide

This is the compact, durable orientation document for contributors working in this repository. It describes the checked-in code, not a product wish list. Read `CONTRIBUTING.md` first for branch and verification rules, then read only the sections here relevant to the task. Update this file when a change makes it inaccurate.

Last code review: 2026-08-31. Checkout: multi-version Fabric/Quilt, NeoForge, and Forge, mod `0.8.0-alpha`, Java 17/21/25 by Minecraft target.

## What the mod owns

wWaypoints is a client-only Fabric/Quilt, NeoForge, and Forge mod. It owns:

- persistent waypoint data separated by world/server/realm and dimension;
- four tree item types: normal waypoints, connected block clumps, logical groups, and folders;
- in-world block highlights plus screen-space label composition/rendering;
- the waypoint list/editor, global settings, label stylist, preset library, template editor, and import/export UI;
- quick creation, chat-coordinate capture, death waypoints, Hoplite helpers, hide cycles, folder keybinds, and toggle-sneak improvements;
- Minecraft-authenticated one-time sharing, durable shared folders, and ephemeral Party Sync folders, with Patreon as an optional paid entitlement;
- a narrow UI/integration surface used by the sibling wWorld Map mod.

The authoritative runtime facade is `WaypointsClient`. Most feature logic has been split into responsibility-focused services and screen helpers; do not rebuild those responsibilities in a root screen.

## Startup and runtime flow

`src/main/java/com/wwaypoints/WaypointsMod.java` is only the common Fabric entrypoint and logger. `src/client/java/com/wwaypoints/WaypointsClient.java` is the real composition root.

No loader artifact requires Architectury API at runtime. `fabric/WaypointsFabricClientEvents` adapts native Fabric API tick, player, shutdown, interaction, and HUD events for both Fabric and Quilt; the focused command, chat, and keybinding owners use Fabric API directly. `neoforge/WaypointsNeoForgeClientEvents` owns the equivalent NeoForge events. `forge/WaypointsForge*` owns the native Forge entrypoint, key, lifecycle, command, chat, HUD, interaction, and world-render events. Minecraft 26.2 Forge lacks a public submit-node render event, so `ForgeLevelRendererSubmitMixin` is the narrow Forge-only bridge for that target. `client/compat/LoaderPlatform` isolates paths and optional-mod detection. Keep loader APIs inside these adapter boundaries.

At client initialization it:

1. runs old-data backup/migration and loads `ModConfig`, templates, label presets, and custom icons;
2. registers all key mappings through `ModKeybindings`;
3. registers `/wwaypoints` client commands and chat-coordinate/Hoplite hooks;
4. registers `WaypointWorldRenderer` for world passes and `WaypointOverlayLabelRenderer` for the HUD label pass;
5. registers tick, block-use, join, disconnect, and client-stopping callbacks.

Each end-client tick dispatches focused services: quick/preset creation, menu/settings keys, hide-cycle state, folder navigation keys, clear-unlocked, toggle sneak, death waypoint creation/cleanup, and Hoplite cleanup. `WaypointsClient` also owns the active `WaypointManager`, current world/dimension identity, optional menu dimension override, and projected cross-dimension render manager.

On join, `WorldContextResolver` distinguishes singleplayer saves, normal servers, and Realms; `WaypointStorage` becomes scoped to that location and loads the current dimension. On disconnect/stop, pending data is saved and the single-threaded `WaypointSaveQueue` is flushed. Server-transfer detection can switch the active server waypoint set without a full client restart.

## Domain model and ownership

`Waypoint` is the persisted item model. Every item has a stable string ID, position, name, HSV/RGB color, icon ID, `Type`, display mode, label mode, hidden/locked state, optional per-item render overrides, label preset/composition snapshots, and special-feature metadata. Render-only text/position caches are transient.

The item types are:

- `NORMAL`: one ordinary coordinate.
- `CLUMP`: a visible aggregate waypoint backed by `ClumpData`, whose members are block positions with member-specific names/colors/icons/model shapes. Open clumps expose members; closed clumps render as one aggregate at the average position.
- `GROUP`: a logical parent backed by ordered member IDs in `GroupData`. Groups can collapse members by distance and supply inherited hidden/locked behavior.
- `FOLDER`: a non-world organizational parent backed by ordered member IDs in `FolderData`; folders can have local navigation keybinds.

`WaypointManager` is the in-memory authority for the item list and the three backing maps. It creates/removes items, maintains membership and ordering, converts selections into clumps/groups/folders, combines/unclumps, resolves occupancy, computes clump averages, applies proximity/manual sort, and answers inherited hidden/locked state. Mutating callers are responsible for invoking `WaypointsClient.saveWaypoints()`.

Do not bypass manager operations when membership is involved: removing or moving an item may require edits in more than one backing map. `WaypointManager.replaceAll(...)` is the load/import boundary.

## Persistence and compatibility

All current data lives under the Minecraft game directory:

```text
wwaypoints/
  config/
    wwaypoints.json
    wwaypoints_label_presets.json
    ...templates/pinned/config-owned files...
    Custom Icons/
  Worlds/
    Singleplayer/<save-folder>/<namespace_dimension>.json
    Servers/<sanitized-address>/<namespace_dimension>.json
    Realms/<sanitized-name>/<namespace_dimension>.json
```

`ModPaths` owns these names and sanitization. The lowercase `wwaypoints/worlds` tree and flat/per-world layouts are legacy read/migration locations and must remain supported unless an approved format migration removes them.

`WaypointStorage` owns dimension files. Current files use schema marker `wwaypoints.dimension`, format 10, an `items` array, container membership, and UI folded/navigation state. Loading accepts older object/array formats, repairs missing IDs and built-in preset references, normalizes legacy fields, and falls back to `.bak` or timestamped backups. Writes build an immutable JSON snapshot on the client thread, enqueue it on `WaypointSaveQueue`, and atomically rotate backups. Never perform ad-hoc JSON writes beside it.

`ConfigStorage` owns `wwaypoints/config/wwaypoints.json`, normalization, legacy field migration, defaults, and `.bak` recovery. `ModConfig` contains both current settings and explicit legacy/migration flags. A null/negative/NaN field is often a deliberate “inherit global default” sentinel.

`SaveMigration` performs the one-time safety copy to `wwaypoints_old` before large legacy migrations. `AtomicJsonFile` is the shared atomic-file primitive. Do not bump waypoint/config/preset/template format versions without approval.

Global client data is intentionally not world-scoped:

- `WaypointTemplates` + `WaypointTemplatesStorage`: reusable relative group/clump structures, rotated from a stored anchor/facing when applied.
- `LabelPresetStore`: format-1 “My Presets” registry with stable UUID IDs, built-in origin/reset metadata, visibility, color/block properties, scale curves, and targeted built-in migrations.
- pinned built-in/custom icons and UI preferences in `ModConfig`.

## Waypoint sharing

`SharingAuthService` automatically proves the active Minecraft account through
Mojang's session server and stores only the opaque session returned by the
backend. The Minecraft access token is submitted directly to Mojang and never
to wBackend. Patreon linking is optional and upgrades that same session with a
paid entitlement; unlinking returns it to free access. `SharingApiClient` is the
narrow HTTPS client for presence, one-time delivery,
durable shared folders, and Party Sync. `SharingContextResolver` combines the
proxy/server identity, wWaypoints world and dimension, a client-level instance
key, and the current tab/player list. The backend uses mutual player-list
visibility as the client-only same-lobby signal on proxy networks. Presence also
marks validated local in-world names as `self:` aliases so server nicknames can
be matched without replacing the authenticated Minecraft identity. Recent
presence requests and player results are briefly reused per world to keep the
picker from adding redundant sequential network round trips.

`WaypointSharingService` polls pending invitations and revisioned shared folders.
The waypoint-list header exposes an invitation button only when the active world
and dimension have pending one-time shares, shared-folder invitations, or Party
invitations. Its modal summarizes sender and contents; Accept imports or joins,
while Decline leaves local waypoint state untouched. `SharingStateStore` persists
only durable shared-folder linkage; accepted one-time deliveries become
independent local copies after acknowledgment.

The Create menu opens a second in-place choice view from its single shared-folder
card, offering a blue normal action and a purple Party action with Back returning
to the main menu. The normal flow is intentionally a visual-only preview: a
Patreon-connected account can create a local folder marked by the
reserved `wwaypoints:shared_folder_draft` icon ID. That marker drives the
strong blue-to-selected-color folder gradient and editor title, but it is not registered with the
backend, returned by `WaypointSharingService.sharedFolderFor(...)`, or exposed to
sharing actions. The normal waypoint schema already persists the icon ID, so this
preview does not introduce a new format version. Party opens the existing Party
Sync picker. Draft, durable, and active Party folders use the shared-folder visual
treatment, and their Locked control is display-only because ownership controls
editing access.

`PartySyncService` permits one active roster per account. The paid host is the
only editor and may place any waypoint tree under the transient Party Sync
folder; invited members receive a locked local mirror. Members see that tree
only while they are in the host's current world. A host context change advances
the backend epoch and discards the old lobby payload while preserving the
roster. A disconnected host has a 30-minute return window before the backend
disbands the party.

Party trees must never reach `WaypointStorage`. `TransientWaypointFilter`
removes the active party folder, descendants, backing maps, and persistent
container references from every save snapshot. Clearing, changing worlds,
leaving, or disbanding removes the in-memory mirror. Both the waypoint share
screen and Sharing settings page link to `PartySyncScreen`. wWorld Map consumes
the same live `WaypointManager`, so active Party Sync waypoints appear there
without a separate integration or server plugin.

## Label system

The modern label type is `STYLIST`. `TEXT`, `ICON`, and `INITIAL` remain serialized legacy values for compatibility.

`label/compose` is the data model:

- `LabelComposition` owns ordered `icon`, `text`, `distance`, and `shape` layers plus group offset.
- each element owns visibility, transform, appearance, and angle rules through its element type and `ElementStyle`.
- `LabelGlobals` owns composition-wide render behavior and scale-curve settings.

`LabelPresetStore` is the preset authority. Applying a preset stores its ID plus copied composition/globals on the waypoint as required by the current behavior. Per-waypoint edits live on the waypoint; later preset-store changes do not automatically rewrite every copied property. `WaypointLabelPresetService`, `LabelPresetColorService`, `PresetDeletionService`, and preset import/export helpers centralize these transitions.

`LabelCompositionRenderer` renders a resolved composition. `WaypointOverlayLabelRenderer` projects visible world positions into HUD coordinates, resolves scale/fade/occlusion, caches sprites, and performs hit/hover behavior. `LabelProjection`, `LabelScaleMath`, `TextInkMetrics`, `FirstLetterIconMath`, and `ShapeMaskRenderer` are pure-ish math/render helpers with focused tests.

The primary Label Stylist is the global settings page. A secondary/detached stylist edits one waypoint. Keep both paths consistent, especially preset updates, preview color, reset, block properties, and undo.

## World rendering

`WaypointWorldRenderer` owns 3D block highlights and connections. It runs from native Fabric, NeoForge, or Forge world-render adapters, separates ordinary depth-tested geometry from through-wall/transparent-host work, and has a post-Iris composite path invoked by `GameRendererPostCompositeFillMixin` so filled highlights survive shader-pack composition.

Geometry comes from:

- `BlockModelHighlightGeometry` / `BlockModelShape` for cached voxel/model outlines;
- `ClumpCubeHighlightGeometry` for clump members;
- `WorldBlockIconService` and related lookup helpers for block/icon resolution;
- `WaypointSettingsResolver` for global defaults plus per-waypoint overrides.

Labels are not world geometry; they render later through the HUD callback. This split is intentional. When changing visibility, fade, through-walls, projected dimensions, or group collapse, check both the 3D block pass and the HUD label pass.

## Screens and UI structure

The large root screens are orchestrators:

- `WaypointListScreen`: list/editor lifecycle and dispatch. `WaypointList*` helpers own tree modeling, layout cache, scrolling, selection, drag/drop, context menus, field edits, details controls, color picker, rendering, and undo snapshots.
- `SettingsScreen`: navigation/page lifecycle and dispatch. `Settings*Page`, `SettingsComposer*`, search, navigation, row-control, render, scroll, and undo helpers own the actual behavior.
- `PresetLibraryScreen`, `ImportExportScreen`, `WaypointStylistScreen`, and `TemplateEditorScreen`: high-level modal flows with adjacent helpers/services.
- `WaypointShareScreen`: one-time share selection/search/scroll orchestration plus shared-folder management; `SharePlayerRowButton` owns player-row rendering and selection feedback.
- `Ui*` classes: the shared theme, controls, popup host, dropdowns, sliders, list viewport, and texture buttons. wWorld Map consumes a small subset, so avoid casual visibility/signature changes.

`SettingsExtensions` is the deliberate external settings-page registry used by wWorld Map. Besides page registration and basic rows, its public contract includes `createScreen(...)` for opening a specific extension directly and `PageContext.toggleWithButton(...)` for compound rows. `ScreenPopupHost` and `WaypointMapListPanel` are also integration surfaces. `WaypointWorldRenderer.renderDefault(...)` is deliberately named to leave the wWorld Map mixin target unambiguous. wWaypoints must still run without wWorld Map.

## Creation and secondary features

- `QuickWaypointController` turns a key press/hold into one waypoint or clump painting, applies defaults/presets, respects current menu-navigation scope, and saves through its injected context.
- `WaypointDefaultsService` and `WaypointSettingsResolver` are the sources of truth for new-item defaults and effective render values.
- `WaypointTemplateService` captures/applies relative structures; `WaypointTemplates` performs facing rotation and unique naming.
- `ChatCoordinateService` parses coordinates; `ChatWaypointIntegration` decorates chat and opens a prefilled create flow.
- `DeathWaypointRuntime` + `DeathWaypointService` create, limit, hide, and delete-on-arrival death markers.
- `HopliteSupplyDropService`, `HopliteAutoPickService`, and `HopliteWaypointStyle` own temporary Hoplite markers and their appearance/cleanup.
- `WaypointDimensionProjectionService` supports projected Nether/Overworld views while the editor is inspecting another dimension.
- `importers/xaero` parses Xaero files and provides its import screen. The general import/export screens also handle wWaypoints schemas, clipboard batches, merge/replace decisions, presets, and templates.
- toggle-sneak behavior is spread across `ToggleSneakService`, configuration UI, and several narrow Minecraft mixins. Treat it as a separate feature subsystem.

## Multiplayer server feature policy

`ServerFeaturePolicy` owns the connection-scoped `wwaypoints:policy` state. The
version-1 payload is a one-byte version followed by a Minecraft unsigned VarInt
disabled-feature mask. `WaypointsFeature` defines the stable bits for the entire mod, container
toggle-sneak modifications, automatic death waypoints, chat coordinate capture,
and Hoplite helpers. Malformed or unsupported payloads are rejected without replacing the last valid policy;
disconnect and world-join lifecycle hooks reset to the local default.

Native Fabric/Quilt, NeoForge, and Forge adapters register the optional server
payload through their loader-specific networking APIs. Enforcement belongs at
the feature boundary rather than only in settings UI: whole-mod policy gates
ticks, commands, screens, and rendering; the narrower bits gate their services
and controls. `WaypointsClient.acceptServerPolicy(...)` also shuts down active
state immediately, and listeners let optional consumers such as wWorld Map
remove integration without polling. This is cooperative client enforcement, so
a modified client can ignore it; servers needing authoritative guarantees still
need server-side validation or an allow-list.

## Mixins

Mixins are intentionally narrow. They expose render/font/key internals, decorate chat coordinates, intercept sign opening, support toggle sneak, retain hidden potion icons, adjust item alpha/atlas behavior, and provide the post-composite fill hook. The required list is in `src/client/resources/wwaypoints.client.mixins.json`; an incompatible required injection should fail loudly.

## Where to start for common changes

| Change | Start here | Also inspect |
| --- | --- | --- |
| Saved waypoint fields or hierarchy | `Waypoint`, `WaypointManager`, `WaypointStorage` | import/export, templates, migration tests |
| Defaults/effective settings | `ModConfig`, `ConfigStorage`, `WaypointDefaultsService`, `WaypointSettingsResolver` | settings UI, presets, special waypoint styles |
| Label appearance/composition | `label/compose`, `LabelPresetStore`, `LabelCompositionRenderer` | both stylist modes, overlay renderer, import/export |
| World highlight behavior | `WaypointWorldRenderer` | geometry helpers, shader/composite mixin, visibility resolver |
| Waypoint list behavior | `WaypointListScreen` and the matching `WaypointList*` helper | undo, live hash, storage/navigation state |
| Settings behavior | `SettingsScreen`, page/router/composer helpers | config normalization, search index, reset |
| New quick-create path | `QuickWaypointController` | keybindings, defaults, presets, save call |
| wWorld Map compatibility | `SettingsExtensions`, `WaypointMapListPanel`, public UI controls | sibling `wWorld Map/integration/WwWaypointCompat` |

## Build and verification

Fabric and Quilt share one intermediary-mapped distribution artifact per tested compatibility cohort. The artifact contains `fabric.mod.json` only: Quilt Loader consumes that Fabric metadata and executes the same Fabric initializers. Do not re-add `quilt.mod.json` without native Quilt initializer adapters; doing so makes Quilt select the wrong entrypoint contract. NeoForge and Forge remain separate artifacts because their Minecraft classes and native loader entrypoints are remapped differently.

`gradle/compatibility-cohorts.gradle.kts` owns the current Fabric/Quilt and NeoForge groups: `1.20-1.20.1`, `1.20.2`, `1.20.3-4`, `1.20.5-6`, `1.21-1.21.1`, `1.21.2-4`, `1.21.5`, `1.21.6-8`, `1.21.9-10`, `1.21.11`, `26.1.2`, and `26.2`. Only the oldest node in each compatibility group emits a public JAR. Forge publishes the explicitly tested `1.20.1`, `1.21.1`, `1.21.11`, `26.1.2`, and `26.2` targets. Public names follow `wWaypoints <mod-version> Fabric <game-range>.jar` (Fabric + Quilt), `wWaypoints <mod-version> NeoForge <game-range>.jar`, and `wWaypoints <mod-version> Forge <game-version>.jar`.

Architectury Loom remains build tooling, but Architectury API is not a runtime dependency of any artifact. Fabric/Quilt metadata must require Fabric API only; NeoForge and Forge metadata must not declare Architectury. Native loader adapters own all runtime integration.

The default Stonecutter development target is `1.21.11-fabric`. Useful commands:

```powershell
.\gradlew.bat test
.\gradlew.bat build
.\gradlew.bat cleanCohorts buildCohorts
```

`runClient.bat <profile>` is the default fast 1.21.11 Fabric development launch.
It compiles through the isolated Gradle target only when source/build inputs are
newer than the local launch cache, then starts Java directly on repeated runs.
Use `runClient.bat <profile> -Refresh` to regenerate that cache explicitly. The
generated machine-specific classpath stays ignored under `build/`; game data and
profile-local DevAuth credentials stay ignored under `run/`. DevAuth is enabled
only for authenticated development runs and is never bundled into release jars.
Use distinct profile names when testing two accounts concurrently.

`cleanVersionBuilds` removes only generated `versions/*/build` output while preserving collected cohort JARs.

Tests cover persistence/migration, manager hierarchy rules, creation services, label/preset behavior, UI math/state models, import/export helpers, and render contracts. Runtime checks must use an isolated CLI/Gradle instance, never a personal launcher installation.

Before finishing a behavior change, verify all relevant surfaces: runtime, settings/defaults, storage/migration, presets/templates, import/export, primary and detached editors, keybindings, and the active supported version branches when the task spans them.
