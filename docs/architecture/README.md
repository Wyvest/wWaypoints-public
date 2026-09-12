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
- Minecraft-authenticated one-time sharing, durable shared folders, and ephemeral Party Folders, with Patreon as an optional paid entitlement;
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
- `FOLDER`: a non-world organizational parent backed by ordered member IDs in `FolderData`; folders can contain other folders and have local navigation keybinds.

`WaypointManager` is the in-memory authority for the item list and the three backing maps. It creates/removes items, maintains membership and ordering, converts selections into clumps/groups/folders, combines/unclumps, resolves occupancy, computes clump averages, applies proximity/manual sort, and answers inherited hidden/locked state. `WaypointFolderHierarchy` owns single-parent folder paths, cycle checks, and the two-level limit: top-level folders may contain subfolders, but subfolders cannot contain folders. System, shared, Party, and shared-draft roots remain top-level. Mutating callers are responsible for invoking `WaypointsClient.saveWaypoints()`.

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

`WaypointStorage` owns dimension files. Current files use schema marker `wwaypoints.dimension`, format 10, an `items` array, recursive container membership, and UI folded/navigation state. Nested folders use the existing member-ID representation and do not require a schema bump. Loading accepts older object/array formats, repairs missing IDs and built-in preset references, normalizes legacy fields, and falls back to `.bak` or timestamped backups. Writes build an immutable JSON snapshot on the client thread, enqueue it on `WaypointSaveQueue`, and atomically rotate backups. Never perform ad-hoc JSON writes beside it.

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
durable shared folders, and Party Folders. Its collection decoder accepts missing,
null, and empty arrays: Go serializes nil slices as null, including the guest list
of a host-only party. Creation and polling must retain that party's identity even
before anyone accepts an invitation. `SharingContextResolver` combines the
proxy/server identity, wWaypoints world and dimension, a client-level instance
key, and the current tab/player list. Tab-list churn updates discovery data without
invalidating the stable presence context key. Normal player discovery uses mutual
player-list visibility, while Party Folders use authenticated membership anywhere
on the same server network. Presence also
marks validated local in-world names as `self:` aliases so server nicknames can
be matched without replacing the authenticated Minecraft identity. Recent
presence requests and player results are briefly reused per world to keep the
picker from adding redundant sequential network round trips. Presence is sent at
most every 30 seconds and dependent reads wait for its successful acknowledgement.

Party ownership responses distinguish the logical Hoplite host from the authenticated
backend coordinator. The client also verifies that an `owned` response names the
authenticated player before exposing leader-only controls; absent capability fields fail closed.
`can_coordinate` permits hidden roster maintenance without granting host UI. Transfers and member removals act directly, Transfer is available
for confirmed Hoplite-only members, and `owner_wwaypoints_user` prevents a vanilla host
from being presented as a connected mod user. Any connected wWaypoints participant keeps
the folder alive, and a paid host or any accepted paid member sponsors editing for everyone.

`SharingLiveConnection` maintains an account-scoped WebSocket to the existing
backend `/api/v1/sharing/events` endpoint while in a world. It carries only
authenticated refresh hints, never waypoint payloads or client-supplied writes.
`party` and `folders` hints refresh only that resource; general hints and the
initial `ready` event refresh invitations, folders, party state, and notifications.
The game thread coalesces hints and local saves. Authoritative REST calls retain
all context, permission, and revision checks. Connected clients use a five-minute
safety refresh; disconnected party/folder polling is 30 seconds and notification
polling is 60 seconds.
Heartbeat timeout and bounded exponential reconnect backoff handle failed or
unsupported upgrades. World disconnect/account changes close the socket and
invalidate old callbacks. The transport uses Java's built-in WebSocket API across
the source matrix, without an additional mod dependency or persisted format.

The backend optionally uses private Redis Pub/Sub for immediate cross-instance
hints (`SHARING_REDIS_URL`); clients use the same WebSocket/REST protocol either
way. Without configured/connected Redis, backend event polling remains 500 ms.
See the backend's `docs/sharing-redis.md` for activation and recovery details.

`SharingHttpTransport` owns the shared Java HTTP connection pool, standard gzip
encoding, and a bounded account-scoped conditional-response cache. JSON uploads
use fast gzip only above 1 KiB when it saves at least 64 bytes; decoding has size
and time limits. GET validators include the full response and request path, so
permission, world, and time-derived party status changes still reach the client.
Only a server-validated 304 reuses cached data. Large responses remain supported
without entering the small cache. No sharing rules are implemented in transport.

`SharingUploadSchedule` coalesces local edits for up to 350 ms without indefinitely
delaying continuous editing. Party and durable-folder services publish against
their last acknowledged revision without a preflight GET. Newer remote revisions
take precedence on conflict; uploads do not borrow a newly fetched revision to
overwrite someone else's edit. Live hints, failures, and periodic safety reads
reconcile state; a successful upload does not force a separate confirmation GET.
Party edits retain priority over scope-only refresh hints. During continuous
editing, an overdue read overlaps the upload instead of adding another round
trip to its queue. `PartyRefreshCoordinator` defers applying that read until the
upload completes; stale folder revisions cannot roll back acknowledged edits.
Failed uploads invalidate older reads and require fresh reconciliation, with
a two-second retry after a failed recovery read. Durable-folder refreshes still
wait for upload completion. Session and context
changes invalidate in-flight operations, and missing party trees are restored
through normal reconciliation rather than uploaded as empty snapshots.

Targeted hold/paint mutations notify sharing after each completed change through
`QuickWaypointController.Context`, independently of release-time disk saving.
The existing upload scheduler coalesces these notifications; no-op or locked
targets do not queue updates. Timing therefore includes the queue from each
pending paint batch rather than starting only after key release.

`PartyTimingDiagnostics` is enabled with `-Dwwaypoints.partyTiming=true` from
`dev/client.properties`. `gradle/development-tools.gradle.kts` applies these flags
only to local `runClient` tasks across loaders; the fast launcher inherits them
through its cache and invalidates that cache when developer tooling changes.
They are not packaged into release resources. See `dev/README.md`.
`scripts/run-lan-debugger.ps1` compiles the separate `dev/lan-test` Fabric test mod,
launches the authenticated A+B profiles in a copied LAN world, and drives the
real sharing services through bounded local command/status files. Its suite
asserts bidirectional edits, burst convergence and permissions; ignored reports
separate sender queue blockers from network and recipient application time.
Tests also cover competing revisions and permission revocation during a burst.
Normal-edit measurements exclude those deliberate recovery scenarios; excessive
refresh blocking fails the debugger's regression check without treating Internet
round-trip variation as a fixed latency guarantee.
The test mod is outside production source sets and loaded only through the
fast launcher's explicit `-LanTestDirectory` option.
Party updates print server acknowledgement
round trips and pre-upload queue time in sender chat, and clock-based change-to-apply estimates in recipient
chat (separate computers need synchronized clocks). Queue time starts at the first
pending change notification and includes upload debounce and waits for prior requests;
UI input-to-save delay is excluded. Optional metadata rides the existing transient party
snapshot, is stripped during API parsing before hashing/import, and adds no requests.
Self echoes, repeated application and snapshots over 60 seconds old are suppressed.
Ordinary launches neither attach timestamps nor print diagnostics.

`WaypointSharingService` refreshes pending invitations and revisioned shared folders.
The waypoint-list header exposes an invitation button when the active dimension
has a pending one-time share, the active world has a shared-folder invitation, or the network has a Party
invitations. Its modal summarizes sender and contents; Accept imports or joins,
while Decline leaves local waypoint state untouched. `SharingStateStore` persists
durable shared-folder linkage per authenticated Minecraft account; legacy unscoped links
are claimed only after that account receives the matching remote ID authoritatively. Accepted one-time deliveries become
independent local copies after acknowledgment.

The Create menu's shared-folder card creates a normal durable folder directly.
Party Folders have no manual creation path; Hoplite Party Management generates them
from a confirmed server party. Normal creation starts a local draft marked by the existing `wwaypoints:shared_folder_draft` icon
ID. The editor's Invitations section activates that draft through the real shared
folder service, with zero or more recipients. The marker can remain on an active
folder, so backend linkage and Party state take precedence when determining its
lifecycle. No waypoint format change is needed.

`WaypointSharedFolderEditor` owns shared-folder membership management in both list and
map editors. Durable shared folders have one sharing lifecycle and no mode selector.
Party Folders are created and managed only through Hoplite Party Management; they cannot
be converted to or from durable shared folders. Their editor omits the Advanced section
because shared keybind and lock state are unsupported. Draft, durable, and Party folders
share the existing folder visuals. Shared and Party folder roots cannot be locked; Viewer
access remains read-only permission state rather than being stored or presented as a lock.

`ShareRecipientPicker` and `ShareRecipientSelection` centralize manual username
entry, selection, and searchable backend-verified wWaypoints users for normal and Party invitations. Tab-list names alone never qualify as suggestions, including when discovery fails.
The invitation screen sends a valid exact username directly through its paper-plane
`Send Invite` action; its magnifier remains visible while text is entered.
Discovery has separate loading state; empty normal-folder creation and manual
sending never wait for its results. Party invitations resolve an exact authenticated
username on the same server/network, without enumerating other lobbies. Party
invitations remain visible across dimensions. One-time shares stay dimension scoped;
durable shared-folder invitations stay tied to their world across dimensions.
Self recipients are filtered locally and rejected authoritatively by the backend.

Hoplite friend discovery uses the server's paged `/friend list [page]` chat output.
Activity labels count as online state, decorated Previous/Next page footers are parsed,
and a user-requested friend refresh takes priority over a background party check.
Party state follows Hoplite chat, one-shot `/party list [page]` verification, and
party menus the player opens deliberately. Automatic integration never opens an
inventory screen or suppresses an ordinary Minecraft container.

`PartySyncService` permits one active roster per account. Every confirmed Hoplite member
gets an immediate local Party Folder shell, including first startup and parties whose leader
does not run wWaypoints. Free-only shells never poll Party endpoints or allocate backend Party
state. Patreon availability gates only wWaypoints Party storage and synchronization: Hoplite's
native invite, all-invite, transfer, remove, leave, and disband controls continue to follow the
confirmed Hoplite roster and roles, and skip backend mutations while Party access is paused.
After a verified folder invitation is accepted, a free member gets at most three short
recovery lookups to materialize the sponsored folder. Any paid participant can establish the backend party while the UI still follows Hoplite's
logical leader. The backend reports host and member entitlements: a paid host or any accepted
paid member sponsors editing, while payload reads/writes still require the requester to be active
on the party network. Confirmed coordinators retry folder
creation with a bounded backoff until delayed account authentication and backend
membership reconciliation finish; the first roster observation is not a deadline.
`PartySyncScreen` uses the same People presentation primitives as durable shared folders:
the inline invite card, expandable local suggestions, scrollable roster cards, stable modal bounds
and footer layout. Party-specific actions remain Disband/Leave,
and ownership Transfer, which promotes the selected Hoplite member before transferring
the same backend folder and roster. `PartySyncService` retains its network-wide scope
and expiry behavior. `PartyPeopleLayout`
owns responsive row sizing while `SharingPeopleRow` and `AvailablePlayerInviteList`
provide the shared presentation. Owners manage the roster. On managed Hoplite parties,
members can also invite when the server confirms `/p allinvite enabled`; they send the
Hoplite invite first, then the owner's roster reconciliation adds the joined player to
the Party Folder.
`PartyPeopleRoster` merges the full Hoplite roster with accepted backend members
and outgoing, unexpired invitations. Rows distinguish connected wWaypoints members
from Hoplite-only members, deduplicate accepted users over pending invitations,
and expose Transfer only for accepted backend members. Live invitation updates remove
cancelled or expired requests. Party roles are gold for Patreon hosts and members and gray for free accounts,
and transfer confirmation previews the selected member's authoritative entitlement.
Sharing rows resolve public Minecraft profile IDs by username when Hoplite-only members
have no backend identity or current-tab entry, so their real skins can still load.
Party rows reserve inline status for Hoplite's five-minute `Offline [m ss]` removal
countdown. Hovering the exact player face reports current wWaypoints connectivity and,
for connected clients, `Free User` or `Patreon Active` from backend presence metadata.
All online members can modify the transient Party Folder tree anywhere on its creation network while a paid host or accepted paid member sponsors access,
and a newer server revision takes precedence over conflicting local edits. The roster and
folder identity survive lobby, dimension and client-instance changes, while waypoint trees
are cached separately by dimension for the life of the party. Dimension-list switches put
the destination dimension's cached tree, or a new empty folder shell, into the replacement
manager immediately while server reconciliation continues in the background. Physical dimension and internal-lobby
context changes do not reset Party state while the server-network key remains the same. The host
has a five-minute return window after leaving that network, including game restarts;
the client keeps its local tree during that window, and presence on another network
does not renew the party.

Durable shared folders retain their specific world and materialize the same remote tree
in every local dimension. A dimension transition imports the authoritative snapshot
before local change detection, so a stale dimension copy cannot overwrite newer edits.
The folders refresh request includes world identity, and missing-folder reconciliation only
removes bindings in that requested world. Data > Cloud opens `CloudFoldersScreen`
to list account-owned metadata across worlds through `folders/owned`; stopping a
folder uses the existing owner-authorized stop endpoint and keeps local copies.
The backend enforces the global ten-folder ownership limit. Cloud listing is
on demand rather than another background poll. Shared and party People screens
reuse `SharingPeopleRow`. Backend-verified discovery/owner/member UUIDs feed a shared asynchronous
skin cache across lobbies and dimensions; owner rows use the crown icon. Shared folders now carry per-member Viewer/Editor access:
existing members retain Editor access, new invitations become Editor on acceptance, and
only the owner changes access. `SharedFolderPermissions` holds session-only
grants, restores canonical viewer snapshots and locks, and blocks guest uploads
until permissions arrive. The backend atomically enforces permissions with each
revisioned update. No permission grant is trusted from saved local bindings.
`FolderPeoplePreview` and `FolderMemberControls` merge accepted members and pending invitations into
the folder editor's scrollable Members section for both durable folders and parties. Shared-folder owners
change Viewer/Editor access with eye/pencil dropdowns, remove accepted members, and cancel pending invites
in place; party members share one fixed collaborative role. Role choices update optimistically while the
authoritative backend request completes. The footer Invite action opens the invitation-only
`FolderInviteScreen`, whose discovery list excludes everyone already represented in Members. The roster
uses existing sync snapshots and adds no network polling. Accepted non-owners use Leave in the footer and
context menu; leaving a durable folder removes remote access while retaining the current local copy.
Editors can publish revisions while the owner is offline because access is checked against durable
membership rather than presence. The owner receives the latest revision through normal reconciliation
after returning to that world.
`SharePlayerFace` retains skins already observed online so roster faces remain stable
when a member disconnects from the Minecraft server. Shared-folder list rows show
the current user's access in the row's right-side marker slot: the supplied crown texture for
owners, the existing pencil for Editors, and the existing eye for Viewers. All three use
the folder color and render at their native integer texture size to preserve pixel edges.
`SharingEditAttribution` adds last-editor metadata only to synchronized payload items and
classifies common changes such as creation, renaming, recoloring, movement, visibility and
appearance. Imported attribution is held in session memory because the local waypoint file
format remains unchanged. The details name row reserves space for `SharePlayerFace` on attributed
items inside an active shared or Party folder, and hovering only that face shows the editor and action.

`WaypointListMutationPolicy` is the shared authorization gate for list mutations.
It validates every selected source and the destination for drag/drop, context-menu,
clipboard, creation, visibility, locking, grouping, and deletion flows. Folder move
previews use `WaypointManager.canAddMemberToFolder`, the same structural policy as
the commit, so special/system-folder feedback cannot disagree with release. Shared
invalid-drop feedback paints the target red and shows the rejection reason.
From a nested folder/group view, an untargeted release in empty list space or
outside the list moves the dragged selection directly to root. Dropping on Back
continues to move it only one navigation level upward.

List undo snapshots carry the current external waypoint revision. Shared/Party
payload replacement advances that revision, causing older whole-list undo history
to be discarded rather than overwriting a newer synchronized state. The list live
hash includes lock state and ordered group/folder membership so those changes refresh
an open screen without waiting for another field to change.

`WaypointPartyFolderActions` routes the party folder's footer, context-menu, and
keyboard deletion through Disband for hosts or Leave for members, with confirmation
and the supplied disband icon. Other local waypoints retain ordinary deletion.
`PartyPersonalFolderService` recognizes direct personal subfolders only when their
names match the authoritative Party owner/member roster. Automatic Party placement
may move a group into the local player's personal folder only when that group is
already inside the Party tree; creating inside an unrelated local group never moves
the existing group or its members.
`PartyNotificationService` refreshes account-scoped explicit host-disband events on
general live hints (or polls every 10 seconds when disconnected), shows a member
toast, and acknowledges delivery.
It suppresses repeat toasts while retrying acknowledgments; missing party state,
removal, and expiry alone never produce a host-disband notification. Backend events
remain available for seven days, so reconnecting members can receive them.

Party trees must never reach `WaypointStorage`. `TransientWaypointFilter`
removes the active party folder, descendants, backing maps, and persistent
container references from every save snapshot. Clearing, changing worlds,
leaving, or disbanding removes the in-memory mirror. Existing generated parties can
still open `PartySyncScreen` for management, while no screen can start one manually. Sharing account
settings live in General below UI, alongside Received label appearance; settings
do not start parties. wWorld Map consumes
the same live `WaypointManager`, so active Party Folder waypoints appear there
without a separate integration or server plugin.

New shares always materialize sender label appearance and effective block
properties. The codec still reads the legacy `recipient_defaults` policy.
`ReceivedLabelAppearanceService` applies the receiver's EXACT (default) or BEST_FIT
preference at label resolution, including received one-time copies, shared-folder
descendants, and Party mirrors. `ReceivedLabelPresetMatcher` selects visible local
presets by label structure, then source/type and bounded style differences; no
meaningful match retains the sender style. This interpretation changes labels only,
preserves waypoint-bound content, and uses a short rendering cache. Explicit local
preset choices on independent copies take precedence. `LabelPresetResolver.stored*`
remains canonical for persistence and transport, preventing local interpretation
from being written back to other members. No backend or persisted-format change is
required for this preference.

`UiTextInputFocus` clears text entry on outside clicks in common screen dispatch,
scaled settings/list input, and the sharing picker before scrollbar handling.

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
- `WaypointListMutationPolicy` is the shared Party/durable-folder permission gate for list previews, menus, and mutation boundaries; folder-drop previews use the manager's non-mutating `canAddMemberToFolder` check, which is also enforced by the final add operation.
- `SettingsScreen`: navigation/page lifecycle and dispatch. `Settings*Page`, `SettingsComposer*`, search, navigation, row-control, render, scroll, and undo helpers own the actual behavior. Its 28-pixel top chrome and 18-pixel controls intentionally match wWorld Map.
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
disabled-feature mask. `WaypointsFeature` defines the stable bits for the entire mod
(`0x01`), container toggle-sneak modifications (`0x02`), and sign-editor popup
suppression (`0x20`). Retired death/chat/Hoplite bits (`0x04`, `0x08`, `0x10`) are
ignored; those features honor only the entire-mod restriction. Sign suppression
is independent of sneak policy and does not overwrite the saved popup preference. Malformed or unsupported payloads are rejected without replacing the last valid policy;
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

Mixins are intentionally narrow. They expose render/font/key internals, decorate chat coordinates, intercept sign opening, support toggle sneak, retain hidden potion icons, adjust item alpha/atlas behavior, and provide the post-composite fill hook. The authoritative runtime list is generated by `build.mixin-resources.gradle.kts` into main resources. Keep `src/client/resources/wwaypoints.client.mixins.json` aligned, but changing that source JSON alone does not register a runtime mixin. An incompatible required injection should fail loudly.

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
The default runtime verification combo is `runClient.bat sharing-client-a` plus
`runClient.bat sharing-client-b`, launched in separate processes with distinct
authenticated accounts. These match the Run Client (a)/(b) actions. Let the first
client finish any compilation/cache refresh before launching the second. The
launcher also serializes shared cache refreshes and holds a per-profile mutex for
the client's lifetime to reject duplicate processes that would lock Fabric's
processed-mod cache. Preserve
both profiles' game data and credentials when rerunning; inspect each profile's
`logs/latest.log`. Use Prism only when explicitly requested for the current task.

`cleanVersionBuilds` removes only generated `versions/*/build` output while preserving collected cohort JARs.

Tests cover persistence/migration, manager hierarchy rules, creation services, label/preset behavior, UI math/state models, import/export helpers, and render contracts. Runtime checks must use an isolated CLI/Gradle instance, never a personal launcher installation.

Before finishing a behavior change, verify all relevant surfaces: runtime, settings/defaults, storage/migration, presets/templates, import/export, primary and detached editors, keybindings, and the active supported version branches when the task spans them.


### Hoplite discovery tooling

`diagnostics/HopliteCapture` is opt-in through development launch property
`wwaypoints.hopliteCapture`. Client ticks capture changed menus (slot names/lore)
and tab lists on Hoplite only; chat decoration hooks and
`HopliteCaptureCommandsMixin` record incoming messages and outgoing commands.
A bounded background queue writes local JSONL under each profile's logs folder.
`ModConfig.hoplitePartyManagement` is default-on in Integrations > Hoplite > Party.
`HoplitePartyIntegration` coordinates confirmed system-message/menu membership
with an automatically created Party Folder. Backend IDs are saved per authenticated
Minecraft account in `hopliteLinkedPartyIds`; the old scalar remains a compatibility
input and is adopted only after authoritative relinking. Manual Party Folder creation is unavailable. Members
accept only invitations from their confirmed Hoplite leader. Ownership transfer sends
`/p promote <name>`, waits for Hoplite's promotion message, then atomically transfers
the existing backend Party Folder, waypoints, roster, and pending invitations; the old
owner remains a member. The
new owner's Patreon entitlement immediately determines whether the folder is editable.
Explicit departures remove members;
incomplete roster observations never imply removals. Folder removal requests
require the confirmed cached Hoplite leader, send the kick command directly,
and wait for a server-confirmed kick before changing folder membership. They do
not open the server party menu. A non-leader can send party invites only after the client
observes Hoplite's all-invite enabled confirmation message; typing the command or seeing
an `Invite Player` party-menu control does not grant permission optimistically. Open Party
screens rebuild immediately when the confirmation changes.

Join and invite system messages establish a newly formed local party immediately, so the
leader creates and links its Party Folder without opening `/party`. Recent invite targets
remain provisional roster entries until confirmed or expired. Managed Party Folders also
reconcile against suppressed, paged `/party list` chat rosters:
missing wWaypoints members receive a folder-only invitation, stale folder members are
removed, and accepted Hoplite invitations authorize the matching hidden folder invite
before a later list response establishes leadership. A recent Hoplite invitation keeps a
newly forming Party Folder alive while `/party list` reports no active party. Disbanding
from either Hoplite or the Party Folder tears down both sides after Hoplite confirms it;
because a successful Hoplite disband has no chat acknowledgement, a suppressed party-list
response verifies the empty roster before the linked folder is deleted.
Hoplite display-name changes are reconciled to the authenticated folder leader and cannot
trigger a leadership transfer. An explicit promotion message transfers leadership immediately;
a recent authoritative party-list roster also repairs a linked folder whose stored leader is
still the previous account, but only when Hoplite's leader is already an accepted folder member.
An unlinked or previously failed coordinator recovery may claim stale logical leadership only
when every existing backend participant is present in the fresh authoritative Hoplite roster;
missing Hoplite members are invited after the leadership repair.

`HopliteChatListScan` uses Hoplite's plain-chat `/party list [page]` and
`/friend list [page]` responses. It suppresses only correlated list headers, entries, and
page footers. Party reconciliation reads every required page and rejects a truncated final
page; timeouts retry at 1.5, 5, and 15 seconds before yielding. Friend discovery stops once
the header's online count has been collected, treating any activity other than explicit
Offline as online. Party roster parsing retains Hoplite's Online/Offline marker for
Hoplite-only members, while fresh authenticated backend presence takes precedence over a
privacy-forced Offline marker for wWaypoints clients. An explicit server disconnect notice
starts the five-minute removal countdown immediately; Hoplite's friend-online notification
clears it when no separate network-reconnect message is emitted. Hoplite can omit every
status marker from an online member's own row, so a bare username inside a confirmed party-list
response is also a member entry. Party-list checks are one-shot and event-driven:
initial Hoplite connection, a replaced client level such as a lobby transfer, or a roster-changing
command whose outcome needs verification. A newly received managed folder invitation also gets
one verification if the recipient's earlier party state is insufficient to accept it automatically.
There is no interval roster poll. `HopliteMenuScan`
remains a passive parser for menus the player explicitly opens. Party tracking otherwise relies on chat/command observations;
manually opened and late-response inventories remain visible and use vanilla
movement blocking. It closes only a hidden container it owns.
Any membership-changing chat event invalidates an earlier complete party-list
snapshot before destructive folder reconciliation, so a pre-party empty scan
cannot remove a member whose later join message was missed by one client.
The picker displays the scan state. Unrelated screens and player chat do not
become party evidence. A managed Disband action sends the Hoplite command and
tears down the linked folder without opening the party inventory for confirmation.
`HoplitePartyState` is the
pure tested protocol parser. Hoplite invite pickers use explicit network-scoped
verified discovery (up to 200 fresh authenticated users); All/Friends/This lobby
filters intersect that list. Inviting through a linked folder sends both the backend
Party Folder request and Hoplite's party invite. Managed recipients keep the backend
request hidden and pending; after Hoplite confirms that they joined the sender's party,
the client accepts it automatically. Default non-Hoplite mutual-visibility discovery is
unchanged. See `dev/README.md` for the recording workflow.
The default-on **Add New Waypoints to Party** setting creates/reuses a direct username
subfolder in the current editable Party Folder and places ordinary waypoints and clumps
created from the waypoint menu or creation keybinds there. Each client remembers its own
username-folder color in global config and reuses it when creating that folder in a later
party. Username folder names are fixed, and only the matching authenticated account can
change that folder's color or move/delete the folder itself; all party editors can still
manage its contents. Automatic death, supply-drop, and Auto Pick waypoints remain outside it.
