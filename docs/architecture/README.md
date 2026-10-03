# wWaypoints codebase guide

This is the compact, durable orientation document for contributors working in this repository. It describes the checked-in code, not a product wish list. Read `CONTRIBUTING.md` first for branch and verification rules, then read only the sections here relevant to the task. Update this file when a change makes it inaccurate.

Last code review: 2026-08-31. Checkout: multi-version Fabric/Quilt, NeoForge, and Forge, mod `0.8.1`, Java 17/21/25 by Minecraft target.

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

No loader artifact requires Architectury API at runtime. `fabric/WaypointsFabricClientEvents` adapts native Fabric API tick, player, shutdown, interaction, and HUD events for both Fabric and Quilt; the focused command, chat, and keybinding owners use Fabric API directly. `neoforge/WaypointsNeoForgeClientEvents` owns the equivalent NeoForge events. `forge/WaypointsForge*` owns the native Forge entrypoint, key, lifecycle, command, chat, HUD, interaction, and world-render events. `WaypointsNeoForgeConfigScreen` and `WaypointsForgeConfigScreen` register the existing `SettingsScreen` with each loader's native Mods list while preserving that list as the parent screen. Forge 1.21.11 and 26.1.2 frame passes declare reads/writes of the main render target so the frame graph retains their geometry. Minecraft 26.2 Forge lacks a public submit-node render event, so `ForgeLevelRendererSubmitMixin` is the narrow Forge-only bridge for that target; the generated mixin descriptor must register it. Forge 26.x HUD extraction returns after its own layered renderer, so its label mixin hooks every return rather than the unreachable vanilla tail. `client/compat/LoaderPlatform` isolates paths and optional-mod detection. Keep loader APIs inside these adapter boundaries.

At client initialization it:

1. runs old-data backup/migration and loads `ModConfig`, templates, label presets, and custom icons;
2. registers all key mappings through `ModKeybindings`;
3. registers `/wwaypoints` client commands and chat-coordinate/Hoplite hooks;
4. registers `WaypointWorldRenderer` for world passes and `WaypointOverlayLabelRenderer` for the HUD label pass;
5. registers tick, block-use, join, disconnect, and client-stopping callbacks.

Each end-client tick dispatches focused services: quick/preset creation, menu/settings keys, hide-cycle state, folder navigation keys, clear-unlocked, toggle sneak, death waypoint creation/cleanup, and Hoplite cleanup. `WaypointsClient` also owns the active `WaypointManager`, current world/dimension identity, optional menu dimension override, and projected cross-dimension render manager.

On join, `WorldContextResolver` distinguishes singleplayer saves, normal servers, and Realms; `WaypointStorage` becomes scoped to that location and loads the current dimension. On disconnect/stop, pending data is saved and the single-threaded `WaypointSaveQueue` is flushed. Server-transfer detection can switch the active server waypoint set without a full client restart.

For Realms, `RealmsMainScreenMixin` captures the selected name and owner on 26.2+; `RealmConnectionContext` keeps that identity stable when the Realm connection address changes. `WorldContextResolver` uses Minecraft's `ServerData.isRealm()` on supported versions. A join copies a current address-based server save into an empty Realm location without removing the source, and transfer detection leaves Realm storage pinned for the session.

## Domain model and ownership

`Waypoint` is the persisted item model. Every item has a stable string ID, position, name, HSV/RGB color, icon ID, `Type`, display mode, label mode, hidden/locked state, optional per-item render overrides, label preset/composition snapshots, and special-feature metadata. Render-only text/position caches are transient.

The item types are:

- `NORMAL`: one ordinary coordinate.
- `CLUMP`: a visible aggregate waypoint backed by `ClumpData`, whose members are block positions with member-specific names/colors/icons/model shapes. Open clumps expose members; closed clumps render as one aggregate at the average position.
- `GROUP`: a logical parent backed by ordered member IDs in `GroupData`. Groups can collapse members by distance and supply inherited hidden/locked behavior.
- `FOLDER`: a non-world organizational parent backed by ordered member IDs in `FolderData`; folders can contain other folders and have local navigation keybinds.

`WaypointManager` is the in-memory authority for the item list and the three backing maps. It creates/removes items, maintains membership and ordering, converts selections into clumps/groups/folders, combines/unclumps, resolves occupancy, computes clump averages, applies proximity/manual sort, and answers inherited hidden/locked state. `WaypointFolderHierarchy` owns single-parent folder paths, cycle checks, and the two-level limit: top-level folders may contain subfolders, but subfolders cannot contain folders. System, shared, Party, and shared-draft roots remain top-level. Mutating callers are responsible for invoking `WaypointsClient.saveWaypoints()`.

Do not bypass manager operations when membership is involved: removing or moving an item may require edits in more than one backing map. `WaypointManager.replaceAll(...)` is the load/import boundary. It prunes invalid group-member references while preserving valid empty groups and clumps, including their parent-folder membership; UI-created empty containers must survive sharing and reload.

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

LAN guests use `LanWorldSession` to pin a connection's save profile before the join load.
`LanWorldIdentity` combines the advertised host with the client biome seed fingerprint
(`BiomeManagerAccessor`); vanilla LAN browser descriptions come from `ServerData.name`,
with MOTD support for saved local entries. This survives changed ports, addresses and
world display names. Without a host description, LAN entries use host address plus
fingerprint; unrecognized private direct connections retain address-based storage until
explicitly selected. Copies sharing the same host/seed need manual profile selection.
`LanWorldProfileStore` atomically stores aliases in `config/lan-world-profiles.json` and
uses `Worlds/Servers/lan_<UUID>` directories with optional `lan-profile.meta` display names.
Settings → Data → Manage Saves exposes LAN profile selection and separate new profiles.
Old address saves are copied with all dimension backups through staging; originals remain available.
Switching uses the normal save/flush/disconnect/join lifecycle; stale selectors cannot switch a later connection.
Dimension loading checks backups even when the primary file is absent.

`WaypointSaveCatalog` supplies Import From Another World, Manage Saves, and all-world exports
from recognized modern and legacy waypoint data, including backup-only saves, independently
of Minecraft's world/server lists. Groups are Singleplayer, Servers, and Realms. `WaypointSaveLabels`
stores display-only labels in `config/world-save-labels.json`; lookup paths and IDs do not change.
`WaypointSaveManagement` rejects deletion of the active save and moves confirmed deletions with
their backups into `Deleted Saves`, outside discovery, for recovery. It never deletes Minecraft worlds.

`WaypointStorage` owns dimension files. Schema `wwaypoints.dimension` uses format 10 until a new/changed clump is written in format 11. `items` retains normal items and untouched explicit clumps; `v11Clumps` holds compressed clumps, and `itemOrder` restores their combined ordering. `ClumpData` retains the original loaded item and a normalized comparison snapshot (including through undo copies), so joining or editing another item does not migrate untouched clumps. `ClumpCuboidCodec` greedily partitions identical saved member properties into inclusive `a`/`b` cuboids; special models and isolated blocks remain explicit. Full-unit-cube model metadata is preserved and can merge. Decode rejects overlap, invalid coordinates, volumes above 10,000 members/clump, and property amplification above 16 MiB. Existing oversized explicit local data remains explicit. Runtime geometry still expands into member positions; this does not enable million-block rendering or change creation limits. See `docs/waypoint-format-v11.md`.

Loading accepts older object/array formats, repairs missing IDs and built-in preset references, normalizes legacy fields, and falls back to `.bak` or timestamped backups. Writes build immutable snapshots on the client thread, enqueue on `WaypointSaveQueue`, and atomically rotate backups. The first compact save preserves a nonrotating `.pre-v11.bak` before replacement. V11 requires the new mod; downgrade is unsupported. Import normalization shares the storage item converter and bounded expansion; template and clipboard formats remain expanded. Never perform ad-hoc JSON writes beside the storage writer.

Sharing uses format 11 with compact clumps inline in `items`, keeping logical item counting and IDs stable. `WaypointSharingCodec.compactSnapshot` is a wire projection independent of local migration state. `WaypointSharingSafety` checks encoded bytes, logical counts, model complexity, and decoded byte amplification before import; `PartyEditRebase` expands for per-position conflict resolution and recompresses the result. The transport advertises `X-WWaypoints-Format: 11`; backend gates prevent old peers reading or overwriting compact snapshots. Legacy v10 inputs and frozen request retries remain supported. Credit cost is per logical waypoint/clump, never per cuboid.

`ConfigStorage` owns `wwaypoints/config/wwaypoints.json`, normalization, legacy field migration, defaults, and `.bak` recovery. `ModConfig` contains both current settings and explicit legacy/migration flags. A null/negative/NaN field is often a deliberate “inherit global default” sentinel.

`SaveMigration` performs the one-time safety copy to `wwaypoints_old` before large legacy migrations. `AtomicJsonFile` is the shared atomic-file primitive. Do not bump waypoint/config/preset/template format versions without approval.

Global client data is intentionally not world-scoped:

- `WaypointTemplates` + `WaypointTemplatesStorage`: reusable relative group/clump structures, rotated from a stored anchor/facing when applied.
- `LabelPresetStore`: format-1 “My Presets” registry with stable UUID IDs, built-in origin/reset metadata, visibility, color/block properties, scale curves, and targeted built-in migrations.
- pinned built-in/custom icons and UI preferences in `ModConfig`.

## Waypoint sharing

Sharing settings expose an account-wide Whitelist / Blacklist popup beneath received
label appearance. `SharingReceivePolicyScreen` edits a draft, searches exact Minecraft
usernames, and saves through `SharingReceivePolicyService` to the authenticated backend
`receive-policy` API. UUID-bound entries and the selected mode live on the backend;
they are not visual config, presets, or import/export data. The default empty blacklist
allows existing sharing behavior; an empty whitelist accepts nobody. The backend
enforces these rules for one-time sends, durable folder invitations, and recipient
discovery, including manual usernames and pending requests. Existing accepted folders
are not removed. Hoplite party management remains separate; roster reads explicitly
identify their purpose and may reveal existing authenticated party members only.

`SharingAuthService` automatically proves the active Minecraft account through
Mojang's session server and stores only the opaque session returned by the
backend. The Minecraft access token is submitted directly to Mojang and never
to wBackend. Patreon linking is optional and upgrades that same session with a
paid entitlement; unlinking returns it to free access. `SharingApiClient` is the
narrow HTTPS client for presence, one-time delivery,
durable shared folders, and Party Folders. Its collection decoder accepts missing,
null, and empty arrays: Go serializes nil slices as null, including the guest list
of a host-only party. Creation and refreshes must retain that party's identity even
before anyone accepts an invitation. `SharingContextResolver` combines the
proxy/server identity, wWaypoints world and dimension, a client-level instance
key, and the current tab/player list. It reuses a resolved context for 50 ms within
the same client level, clears that memo on reset/level changes, and uses one compiled
username pattern. `EssentialSharingContextResolver` caches the optional Essential
class lookup, including absence, for the process lifetime. Tab-list churn updates discovery data without
invalidating the stable presence context key. Normal player discovery uses mutual
player-list visibility, while Party Folders use authenticated membership anywhere
on the same server network. Presence also
marks validated local in-world names as `self:` aliases so server nicknames can
be matched without replacing the authenticated Minecraft identity.
An unpublished vanilla singleplayer world has no sharing server identity. Its sharing
tick closes the event socket and returns before presence, discovery, inbox, folder,
or Party requests. Opening the world to LAN or starting an Essential-hosted session
provides a sharing identity on the next client tick; normal sharing resumes without
a backend poll to discover guests. Empty multiplayer or published hosting sessions
remain eligible because another player can join. Initial account validation and the
one-time runtime activity registration are separate from sharing scans.
`SharingPresenceCache` reuses acknowledged presence when location and visible
players match; manual picker refresh does not discard a valid acknowledgement or
pause other sharing work. `SharingPlayerDiscovery` coalesces concurrent picker
requests per world and scope. The first presence acknowledgement warms world
discovery; pickers can show verified rows up to 30 seconds old while revalidating,
with a three-second fresh cache. Account, world and visibility changes clear that
preview. `SharingPresenceSchedule` publishes on actual location/visibility
changes and once after socket establishment; failed publication is bounded to
five attempts with backend backpressure. Socket ownership supplies liveness, so
there is no idle HTTP heartbeat or disconnected heartbeat fallback. Actual player
visibility changes publish once because mutual discovery depends on that evidence. Presence
acknowledgements remain valid until account/location/socket lifecycle invalidation;
dependent reads wait for acknowledgement. User discovery can publish changed visibility.
`ShareRecipientRefresh` reloads active pickers only when the facade's discovery
revision changes (backend `presence` signal or local account/context/tab-list change),
or the user refreshes. It captures the revision at request start so an event during
a pending read survives completion. Identical results preserve widgets, focus,
search, and selection. Discovery still requires backend-verified mutual visibility;
the local tab list never proves that another player has the mod.
`ShareRecipientDiscovery` discards completions superseded by a newer discovery revision;
the existing revision schedule reloads them without presenting an obsolete read as an
outage. `ShareRecipientRefresh` owns discovery warnings and clears them after recovery,
separately from invitation action notices.
`SharingPresenceHints` consumes optional network/world socket fingerprints while
retaining the legacy combined presence revision. Proven world-only TAB changes
invalidate discovery without rereading a confirmed Party roster. Pending acceptance,
local/native recovery and exhausted departure cleanup retain their existing refresh
opportunities; missing, partial or invalid scope fields use the legacy path.

Party ownership responses distinguish the logical Hoplite host from the authenticated
backend coordinator. The client also verifies that an `owned` response names the
authenticated player before exposing leader-only controls; absent capability fields fail closed.
`can_coordinate` permits hidden roster maintenance without granting host UI. Transfers and member removals act directly, Transfer is available
for confirmed Hoplite-only members, and `owner_wwaypoints_user` prevents a vanilla host
from being presented as a connected mod user. Any connected wWaypoints participant keeps
the folder alive, and a paid host or any accepted paid member sponsors editing for everyone.

`HopliteTransferRequest` confirms a requested leadership change once native leadership
and the authoritative cloud owner agree for the original Party, account and connection
generation, with a server context epoch newer than the request's baseline. Another
participant completing the transfer resolves the pending callback
before its deadline; an `owner_required` reconciliation race requests one fresh Party read
without weakening backend permissions or repeating the native promotion.

When a tracked cloud party disappears or its explicit disband notification arrives,
Hoplite integration requests a fresh native roster and pauses folder recreation until
that response arrives. Cloud removal alone does not clear native membership; scan
failures retry, and stale notification IDs cannot suspend a newer cloud party.

`SharingLiveConnection` maintains an account-scoped WebSocket to the backend
`/api/v2/sharing/events` endpoint while in a world. It carries only authenticated
refresh signals, never waypoint payloads or client-supplied writes. Each signal
names a `kind` (`all`, `party`, `folders`, `client`, `presence`) and the `rev` it refers to;
the `ready` frame carries every channel's baseline at once. A signal for a
revision the client already holds produces no refresh, so a client's own write
coming back and a reconnect that missed nothing both perform zero reads. This is
the difference from v1, which announced only that something changed and caused a
full re-read every time. Revisions are account-scoped and are discarded with the
session token.

The `client` channel is not a sharing resource: it reports entitlement changes
and waiting operator messages, and is routed to `SharingAuthService`
and `ClientMessageService` rather than into the resource refresh mask. It is what
replaces recurring session re-checks with initial, explicitly requested, and
event-driven validation. The game thread coalesces signals and local saves.
Authoritative REST calls retain all context, permission, and revision checks.
There is no connected safety refresh or disconnected REST polling fallback.
`PushRefreshSchedule` coalesces real invalidations and bounds failed reads to three
attempts; a successful read schedules nothing. `PartySyncService` likewise leaves
no next read after success. Reconnect baselines repair changed revisions.
The `presence` channel uses an opaque semantic hash: compare equality, never ordering.
It invalidates discovery and scoped Party roster metadata without refreshing folders or inboxes.
`PartyPresenceRefresh` also preserves pending native cleanup and one-shot full recovery for
local shells, native parties without a cloud snapshot, and pending invitation acceptance.
Established cloud Party state uses `party`/`all` signals and existing context/native changes
for full reads. This depends on the backend Party fingerprint covering host/member identity,
membership, entitlement, connection state, context, payload and Warp policy; roster discovery
continues to update native aliases, connectivity observations and account display names.
`SharingWireJson` compares serialized numeric values exactly with decimal arithmetic for
Party edit rebasing and last-editor attribution. Local float widening must neither manufacture
recipient edits nor turn an unchanged remote color into a competing edit; genuine remote
same-field changes still win. Opaque strings, array order and large integers remain exact.
The backend renews presence and Party leases from socket ownership and maintains
activity timestamps after the client's one-time runtime registration. Its semantic
state observer detects expiry, roster and policy changes and emits only changed
state. Server Ping frames run every 60 seconds; Java's WebSocket implementation
automatically returns Pong, so the listener must not send an additional Pong.
The stream retries failed connections with backoff up to ten attempts per account
session, then stops until the account changes or the game restarts. It posts
connection, reconnection, dropped-stream, and exhausted-retry notices through
`UiToast`. `UiToastRenderer` draws the current notice over both the HUD and open
screens through loader-specific HUD hooks and `ScreenToastOverlayMixin`; notices
never take input focus.

`SharingHttpTransport`, `SharingAuthService`, and the live WebSocket handshake
report the packaged release from `ClientReleaseVersion.current()` in
`X-WWaypoints-Version` on every backend request. The backend's operator-controlled legacy switch uses that header
to decide which clients to keep serving; an absent value reads as pre-0.8.1,
because 0.8.0 never sent one. `/api/v1/sharing/events` remains served for those
clients until an operator turns the switch off.

`SharingAccountStream` owns the socket and routes the `client` channel.
It is kept connected in menus as well as in a world, which is what lets the
backend reach a client on the title screen; holding one idle connection is
cheaper than any re-check. Sharing-resource signals that arrive in a menu are
carried forward for the next in-world sync rather than dropped.

`ClientMessageService` never requests a message. The backend pushes each one in
full as a `message` frame on the stream, with everything still unacknowledged
re-sent on every opening frame, so a dropped frame repairs itself on the next
reconnect without a client-side retry. The only request it makes is the
acknowledgement POST to `/api/v2/client/announcements/ack`, which is a write.
`/api/v2/client/session` still serves entitlement and waiting messages together
for callers that want them, but the client does not use it for messages. Its
`CLIENT_API` URI is declared before the singleton on purpose, because a static
initialiser built in the other order produces a transport with a null base and
every request then fails before reaching the network, silently; the transport
now rejects a null base at construction. Entitlement never gates delivery: a
player with no Patreon link, subscription or credits still connects and receives
messages, and only the sharing features themselves are gated.

`MessageMarkdown` renders the small Markdown subset a message body may use:
bold, italic, underline, strikethrough, inline code, and `#`/`##`/`###`
headings at the start of a line. Minecraft has no larger type, so heading levels
are distinguished by weight and colour against the muted body text. A heading
requires the space after its hashes, so `#1` and `#ff0000` keep their
characters. It carries no links, images, HTML or click/hover events, and
anything unrecognised is shown as the literal characters typed.

`ClientMessageScreen` scrolls its body, by wheel or by dragging the scrollbar,
reusing `UiListViewport`'s thumb arithmetic so it behaves like the other list
screens. `MessageBodyScroll` owns the line/pixel clamping so it is testable
without a running game. `ClientMessagePrompt`
shows `ClientMessageScreen` over the title screen only, which covers both launch
and returning to the menu from a world; acknowledgement is recorded locally
first so a failed request cannot trap a player behind a popup. An update message
carries no server-supplied text: that wording lives in the client.
Server Ping timeout and bounded exponential reconnect backoff handle failed or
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

`SharingRetryBackoff` shares account-scoped REST backpressure across API instances.
HTTP 429, deprecation status 426, and transient 500/502/503/504 responses fail before body decoding; transport
I/O failures and timeouts also pause subsequent work. Retry-After delta-seconds
and HTTP dates establish a monotonic cooldown, with a 2–60 second exponential floor
and at most one second of jitter (pathological server delays are capped at one day).
No request is queued or replayed by transport. Cooldowns pause presence and reads
without consuming pending edits or refresh hints. Other POST requests may proceed
during an existing cooldown; their responses still establish backpressure.
HTTP 426 carries `client_outdated` and posts an update-required toast.
Account/world changes
invalidate old completions; another account has its own cooldown, while reconnecting
the same account cannot bypass its existing server deadline.
Only a 429 admission rejection skips post-failure write reconciliation. Transient
server/transport failures may follow a committed mutation; pending edits remain
protected for rebase and require an authoritative read before another upload.
`SharingBackend` selects a launch-only backend origin in Fabric development runs;
installed clients retain production. HTTPS staging and HTTP loopback are supported,
with origin-separated bearer files. The LAN debugger's `-IsolatedProfiles` mode
copies full established A/B options and reuses their DevAuth directories while
keeping staging waypoint/shared IDs in separate game directories.

`ClientActivityReporter` observes an already verified `SharingAuthService` session
and its matching local account from the regular sharing tick. It sends an
authenticated JSON POST to `/api/v1/client/activity` with the actual runtime
`minecraft_version` and `loader` (Fabric, Quilt, NeoForge, or Forge), without
initiating authentication or changing presence. The game version comes from
`SharedConstants`, not the artifact's compatibility-cohort floor; `LoaderPlatform`
distinguishes Quilt from Fabric at runtime. Launcher identity is not collected.
Launches with `wwaypoints.devCommands`, `wwaypoints.partyTiming`, or
`wwaypoints.hopliteCapture` send `development:true` on that same activity registration
request. The backend marks the verified account as development and excludes it
from dashboard analytics without affecting sharing or authentication.
`ClientActivityCadence` sends once per verified account/process; a failed registration
waits for a new session token instead of scheduling retries. Account changes and
disconnects cancel pending requests; reconnects retain successful registrations.
Backend UUID deduplication covers separate launches. The release
header comes from `assets/wwaypoints/release-version.txt`, generated from
`mod.version` by the shared resource build script for every loader. Invalid release
values suppress reporting. This measures authenticated active clients, including
menu ticks after authentication; unauthenticated title-only launches and periods
where server policy suppresses client ticks are not counted.

`SharingUploadSchedule` coalesces local edits for up to 350 ms without indefinitely
delaying continuous editing. Durable folders share a two-request upload budget across
local saves and reconciliation; capacity deferral retains work and builds the latest
tree when a slot opens. `SharedFolderDirtyTracker` reuses immutable persistence items,
including compact clumps and nested membership, to avoid re-encoding unchanged trees
after unrelated saves. Config/preset changes invalidate inherited appearance; unsaved
notifications and lifecycle resets conservatively invalidate roots. Rejected writes
retain dirty work, and edits during a request remain pending for a subsequent upload.
Party and durable-folder services publish against
their last acknowledged revision without a preflight GET. Party conflict recovery compares the current local tree with its last acknowledged
snapshot, rebases independent item, property, membership, and clump-block edits
onto the remote revision, and retries through the normal revision check. Remote
values win competing edits to the same field; remote deletions are not resurrected.
Acknowledging an upload records that sent payload, so changes queued during the
request remain unacknowledged. Rebase baselines are scoped to the party/context
and cached separately per selected dimension, with lifecycle resets; revoked editing permissions do
not rebase local writes. Uploads never replace a fresh remote tree wholesale with
an older local snapshot. Live hints and bounded operation-failure recovery reads
reconcile state; a successful upload does not force a separate confirmation GET.
Party Folder requests use the actively viewed waypoint dimension, including menu
overrides. Dimension changes preserve that view's pending edits and acknowledged
baseline, invalidate in-flight callbacks, and require a fresh read before publishing
in the destination dimension. An unseen dimension starts with an empty folder
shell; its newly queued edits can rebase onto the first remote snapshot. Backend
reads return only the requested dimension's tree, using the same network-global
revision check, and responses naming another dimension are rejected.
Party edits retain priority over scope-only refresh hints. During continuous
editing, an overdue read overlaps the upload instead of adding another round
trip to its queue. `PartyRefreshCoordinator` defers applying that read until the
upload completes; stale folder revisions cannot roll back acknowledged edits.
Conflicting or uncertain uploads invalidate older reads and require fresh reconciliation, with
bounded retries after a failed recovery read. Durable-folder refreshes still
wait for upload completion. Session and context
changes invalidate in-flight operations, and missing party trees are restored
through normal reconciliation rather than uploaded as empty snapshots.
Throttled uploads remain queued and do not start conflict recovery reads. Party
recovery hints are retained when a read is throttled. `SharedFolderThrottledEdits`
keeps acknowledged durable snapshots so safe edits delayed by throttling, including
edits made in flight, can rebase onto a newer remote revision. Remote competing
fields/deletions and revoked permissions still win. If throttling happens before an
acknowledged snapshot is available after reconnect, a changed local tree is kept
and a one-time notice asks the user to export a copy before rejoining; a saved hash
alone cannot safely reconstruct the merge base. This state is process-local and
does not change saved formats.

Targeted hold/paint mutations notify sharing after each completed change through
`QuickWaypointController.Context`, independently of release-time disk saving.
The existing upload scheduler coalesces these notifications; no-op or locked
targets do not queue updates. Timing therefore includes the queue from each
pending paint batch rather than starting only after key release.

`PartyTimingDiagnostics` defaults to `-Dwwaypoints.partyTiming=true` from
`dev/client.properties`. `dev/DeveloperDiagnostics` supplies the session-only
**Show party timing** toggle on the hidden Dev page; existing diagnostics consult
it dynamically for timestamp attachment and local chat, including pending acknowledgements.
Dev reset restores the launch default; sync telemetry and Hoplite logging remain launch-controlled.
`gradle/development-tools.gradle.kts` applies these flags
only to local `runClient` tasks across loaders; the fast launcher inherits them
through its cache and invalidates that cache when developer tooling changes.
They are not packaged into release resources. See `dev/README.md`.
`scripts/run-lan-debugger.ps1` compiles the separate `dev/lan-test` Fabric test mod,
launches the authenticated A+B profiles in a copied LAN world, and drives the
real sharing services through bounded local command/status files. It stores
generated evidence outside repositories under `local-reports/wWaypoints/lan-debugger`;
`-ReportRoot` selects another directory beneath `../reports`,
and resumed runs must be existing external directories beneath that root. Its LAN suite
asserts bidirectional one-time payloads, completed-plan guards, Cloud round trips,
and durable-folder View/Edit/revoke behavior, retaining the established Editor
default. Managed Party acceptance is refused outside Hoplite. The existing Hoplite
scenario scripts exercise live Party bursts and hierarchy; `sharing-party-edge-smoke.ps1`
adds simultaneous-edit convergence. `sharing-protocol-smoke.ps1` reuses that run's
bounded command bridge for one-time/durable checks. Fixture cleanup checks ownership
and removes only prefixed trees after sharing stops. Ignored reports separate
functional assertions from queue and network timing; round-trip variation is not
a fixed latency guarantee.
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
`SharingCreditService` and `CreditSendConfirmScreen` own one-time-send quotes and
explicit credit consent for nonzero quotes. Recipient quotes share a two-request queue
that revalidates account/location and existing cooldown when each request starts.
Quote/send entry honors that cooldown before preparing or journalling a dispatch;
waiting locally does not consume a saved send's attempt budget or replace its consent.
Known Patreon senders or recipients
skip the quote request and send with a hard zero-credit cap; the server rechecks
entitlement and rejects a changed cost without charging. Free or unknown recipients
still receive an authoritative quote, and zero-cost quotes skip confirmation.
Signed-in Patreon senders see no credit receipt, expiry, or retry confirmation.
`SharingCreditPolicy` consumes session-scoped `credits_enabled` from session,
offers, quotes and receipts; disabled or unknown policy hides wallet copy and
consent without making free-to-free sends free. Existing credit confirmations
close when policy is disabled, and the backend rechecks every send.
Membership-blocked one-time quotes and sends open the full sending Patreon offer;
insufficient credit balances (including the combined recipient cost) and server
`insufficient_credits` rejections open that same offer while retaining unsent selections.
During an active credit window, a confirmed zero balance personalizes the sending
offer as “You've used all your credits.” Disabled/expired windows and nonzero or
unknown balances use the default copy; open offers refresh when policy or expiry changes.
The hidden Dev settings page previews the normal or exhausted-credits sending popup
without spending credits, changing membership, or opening checkout.
disabled credits do not leave the membership requirement as a small picker notice.
`SharingAuthService` revalidates on initial account use, explicit refresh and
backend account/entitlement events; browser link/unlink completion invalidates
the account through its socket. Paid access also requires the response to report
Patreon connected.
Transient background refresh failures preserve the verified Minecraft session and
existing folder lifecycle and drop cached paid access until another refresh demand;
an unchanged successful refresh does not request a screen rebuild.
Saved retry caps remain intact and membership-related rejections request a refresh.
The send picker labels discovered recipients as Patreon or free, and undiscovered
usernames as unknown. The list's Send button resolves the selected IDs independently of its primary
editor row, including Select All with no primary waypoint. Button state and action
use the same selection resolver.
The review separates cost and balance and
shows the last spendable date in Toronto. The backend returns exact cost/balance/expiry; the client
never computes or persists an authoritative balance. Every waypoint or clump costs
one per free recipient; folders/groups are free containers, and Patreon exemptions
remain zero-cost. Each attempt freezes a request UUID and maximum charge, from
either a server quote or the local zero-credit cap (which contains no wallet data).
`OneTimeSendAttempt` / `OneTimeSendJournal` retain uncertain sends across screen
reopening and restarts in `config/wwaypoints-pending-sends.json` (no token or balance).
Atomic journal writes precede requests; unreadable recovery data fails closed.
Retries retain payload/location/consent and refresh only transient presence fields.
Each recipient commits independently; receipt IDs prevent duplicate delivery/debit.
Throttling keeps frozen requests and spending caps in the journal, stops remaining
batch sends, and reports failure for unsent recipients without freezing them. Only
an explicit user retry can resubmit the saved request; transport never resends it.
Delivery is capped at `OneTimeSendAttempt.MAX_ATTEMPTS` (five) dispatches per saved
send. The journal persists `attemptCount` so restarting Minecraft cannot hand back
attempts; an entry written before this field counts as one attempt. An exhausted
send is neither dispatched nor offered, and its plan reports a blocked reason, but
its request UUID stays journalled so an already delivered send is never charged
again. A failed journal write does not consume an attempt because nothing was sent.

`ReceivedWaypointHighlights` tracks session-only feedback for imported items and
new shared-folder items. Main and map waypoint lists draw a white outline that
fades in, pulses, and fades out over four seconds. Hidden rows retain pending
feedback for up to five minutes until first shown; duplicate deliveries and
ordinary refreshes do not restart it. Selection and saved appearance stay separate.

`SharingOfferService` reads authenticated `/sharing/offers` on initial popup use,
explicit refresh and backend policy/account invalidation. Offer reads respect
server backpressure without scheduling a successful read again;
powering failures never automatically replay consent or trigger a recovery read.
An enabled, unexpired dated
party promotion adds explicit free-power consent to that popup. The create path
shares normal party lifecycle/recovery but calls `/party/power-free` only after
the click; an existing party requires accepted backend membership. The server
owns the grant independently of the clicking member. Genuine Patreon sponsorship
still activates automatically. Independent `patreon_trial_available` changes the
subscription action to "Try free trial" and opens the existing Patreon membership
link; it never grants entitlement. The launch-only Dev page's trial availability and
dated free-party preview affect presentation only. Both production flags default
off. Active party promotion requires a Toronto start-of-day expiry date.

`WaypointSharingSafety` validates outgoing API snapshot fields and incoming codec
imports before mutation. It preserves the existing byte cap and limits explicit
clump/aggregate blocks to 1,000,000, nesting to 64, coordinates to signed integers,
and custom shapes to 64 boxes/block and 2,048 non-full-cube boxes/snapshot. It does
not guarantee million-block rendering. Compact v11 snapshots use bounded cuboid
decoding and 16 MiB expanded-property protection; existing 10,000-block local
creation and per-clump compact decode limits remain independent of the 1 MiB wire cap.
The waypoint-list header exposes an invitation button when the active dimension
has a pending one-time share, the active world has a shared-folder invitation, or the network has a Party
invitations. Its modal summarizes sender and contents; Accept imports or joins,
while Decline leaves local waypoint state untouched. `SharingStateStore` persists
durable shared-folder linkage per authenticated Minecraft account and recovers from
the atomic `.bak` file if the primary binding file is unreadable. Legacy unscoped links
are claimed only after that account receives the matching remote ID authoritatively. Accepted one-time deliveries become
independent local copies after acknowledgment.

The Create menu's shared-folder card creates a normal durable folder directly.
Party Folders have no manual creation path; Hoplite Party Management generates them
from a confirmed server party. Normal creation starts a local draft marked by the existing `wwaypoints:shared_folder_draft` icon
ID. The editor's Invitations section activates that draft through the real shared
folder service, with zero or more recipients. The marker can remain on an active
folder, so backend linkage and Party state take precedence when determining its
lifecycle. No waypoint format change is needed.

`WaypointListSearchListModel` supplies the current Party folder identity to
`WaypointListTreeModel`. Root lists place that folder and its children first in every
sort mode; ordinary folder ordering, search, folding, scoped views, and persisted
waypoint order retain their existing behavior. A folder's name does not identify a Party.

`WaypointSharedFolderEditor` owns shared-folder membership management in both list and
map editors. Durable shared folders have one sharing lifecycle and no mode selector.
Party Folders are created and managed only through Hoplite Party Management; they cannot
be converted to or from durable shared folders. Their editor omits the Advanced section
because shared keybind and lock state are unsupported. Draft, durable, and Party folders
share the existing folder visuals. Shared and Party folder roots cannot be locked; Viewer
access remains read-only permission state rather than being stored or presented as a lock.

`ShareRecipientPicker` and `ShareRecipientSelection` centralize manual username
entry, selection, and searchable backend-verified wWaypoints users for normal and Party invitations. Tab-list names alone never qualify as suggestions, including when discovery fails.
`ShareRecipientDiscovery` requires an explicit operation scope: individual sends and durable-folder
invitations use world/mutual-visibility discovery, including on Hoplite; only Hoplite Party invitations
use network discovery. Initial loads and manual refreshes use the same scope.
ShareRecipientTabs uses the Settings tab-strip renderer and a persistent PillIndicator for the shared track, sliding selection, press/drag preview, and release-to-select behavior. Settings pill colors remain centralized in UiPillStyle. Only Party pickers opt into the compact All/Friends/This lobby pills on Hoplite; shared-folder and one-time sending pickers use one list. Sending a local folder presents Send-once and Share choices over the same recipient picker; Share converts that folder in place without changing its color. Draft folders retain their editor workflow but receive the shared blue-offset gradient only after synchronization begins. Folder invitation modals keep the selection count above the footer.
The invitation screen sends a valid exact username directly through its paper-plane
`Send Invite` action; its magnifier remains visible while text is entered.
Discovery has separate loading state; empty normal-folder creation and manual
sending never wait for its results. Party invitations resolve an exact authenticated
username on the same server/network, without enumerating other lobbies. Party
invitations remain visible across dimensions. One-time shares stay dimension scoped;
durable shared-folder invitations stay tied to their world across dimensions.
Self recipients are filtered locally and rejected authoritatively by the backend.

Hoplite friend discovery uses the server's paged `/fl [page]` chat output.
Activity labels count as online state, decorated Previous/Next page footers are parsed,
and a user-requested friend refresh takes priority over a background party check.
Party state follows Hoplite chat, one-shot `/pl [page]` verification, and
party menus the player opens deliberately. Automatic integration never opens an
inventory screen or suppresses an ordinary Minecraft container.

`HopliteNetwork` recognizes the main domain and valid Hoplite subdomains on the default
Minecraft port as one Party network, including the alternative-1 through alternative-5
addresses. Network comparisons do not rewrite stored server/world keys, ordinary folder
scope, presence cache identities, or connection-instance guards. Other domains and custom
ports retain exact identity. Backend Party authorization and network discovery apply the
same equivalence to existing raw keys, so existing parties require no migration.

`PartySyncService` permits one active roster per account. Every confirmed Hoplite member
gets an immediate local Party Folder shell, including first startup and parties whose leader
does not run wWaypoints. Free-only shells do not periodically poll or allocate backend Party
state. `PartyLocalPresence` separately reads authenticated network presence for native names plus
accepted account names in both local and cloud parties, independent of paid access. It refreshes on roster/context
changes and coalesced live presence hints, with bounded failed reads and no timer.
Positive presence remains until authoritative absence is pushed; the backend owns
lease expiry. Observations cannot cross account/network/roster resets. Both party UI surfaces
read this metadata through the local `Info` snapshot without granting cloud editing or changing membership.
`LocalPlayerIdentity` shares own-UUID nickname detection between Hoplite and presence publication.
Own nicknames become the authenticated account name at folder ownership boundaries. Party rows show
known real account names; native action targets stay unchanged. Filtered discovery may attach requested nickname aliases to canonical accounts.
`PartyLocalPresence` merges unique, non-colliding aliases into account rows, including pending invites;
native command targets remain the server names. Local names and accepted cloud account names are reserved
against conflicting alias claims. Roster maintenance waits for scoped discovery and uses aliases only to
retain already accepted members and avoid nickname reinvitations, never to grant membership or leadership.
Discovery hints do not change account lookup, cloud connectivity/entitlement, or authorization.
Startup, roster changes and live hints trigger a recovery read so an already accepted
free member can recover a sponsored party. Failed reads retry twice with a short delay, then
wait for another hint; successful empty reads stop immediately. Patreon availability gates only wWaypoints Party storage and synchronization: Hoplite's
native invite, all-invite, transfer, remove, leave, and disband controls continue to follow the
confirmed Hoplite roster and roles. Confirmed departures remove the local tree immediately;
membership cleanup is independent of editing entitlement and retries against the departed ID.
`NativePartyCleanup` holds restoration until pending creation/acceptance and cleanup finish,
and isolates that work by Minecraft account and server network. Late asynchronous responses
cannot restore departed folders or apply invitation results to another account/world.
After a verified folder invitation is accepted, a free member gets at most three short
recovery lookups to materialize the sponsored folder. Any paid participant can establish the backend party while the UI still follows Hoplite's
logical leader. The backend reports host and member entitlements: a paid host or any accepted
paid member sponsors editing, while payload reads/writes still require the requester to be active
on the party network. `HopliteBackendActions` limits each automatic backend action
to three attempts per meaningful roster/account/availability context; successful
actions remain settled until a relevant backend or native roster event changes them.
Restored-party adoption compares usernames without case sensitivity; replacing a stale saved
party link additionally requires a fresh authoritative Hoplite roster. Failed member
invitations use bounded backoff, then wait for a relevant event. Invitation expiry
and acceptance arrive through backend hints rather than a client renewal timer.
`HopliteOutgoingInvitations` waits for a membership read started after an outgoing
invitation disappears before permitting reinvitation; accepted members stay protected.
Action tickets reject callbacks from an older roster/account operation.
Cloud creation requires a known leader and confirmed local roster membership, so an empty
Hoplite roster cannot create a replacement party after leaving. Confirmed chat departures,
including the first line of Hoplite's split timeout-kick notice, remove that exact member
while a fresh list verifies the rest of the roster; old in-flight
list scans are cancelled on membership changes. Matching uses normalized names, while
roster displays, local shells, and leadership requests preserve Minecraft username casing.
Split promotion notices take effect on their first system-message line. Native roster
membership and leadership cannot be overwritten by stale cloud ownership. Managed
Party invitations in either direction stay out of the Sharing Requests inbox and its
notifications; incoming invitations remain available to automatic reconciliation.
`PartySyncScreen` uses the same People presentation primitives as durable shared folders:
the inline invite card, expandable local suggestions, scrollable roster cards, stable modal bounds
and footer layout. It opts into `ScaledModalScreen` minimum-layout fitting through
`ModalScaleFit`, reducing scale on small windows so the header and footer remain
visible; other modal scales retain their configured behavior. Party-specific actions remain Disband/Leave,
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
removes bindings in that requested world.
Folder and subfolder visibility inside durable shared folders and Party Folders is local
client state: sharing snapshots omit it and remote refreshes preserve each client's value.
Individual waypoint and clump visibility remains part of the synchronized tree.
The `SharedFolderPages` reader enumerates bounded keyset pages and applies the
list only after every page succeeds. A failed/malformed page, repeated cursor,
duplicate ID, or memory-budget overflow leaves existing bindings untouched.
Older-server responses at the ambiguous 200-folder cutoff are rejected;
upgraded backends return an explicit error to older clients when more than 200 folders exist.
Data > Cloud opens `CloudFoldersScreen`
to list account-owned metadata across worlds through `folders/owned`; stopping a
folder uses the existing owner-authorized stop endpoint and keeps local copies.
The backend enforces the global ten-folder ownership limit.
Durable shared folders have a 100-item upload limit, counting the root folder,
subfolders, groups and waypoint records; clump blocks remain inside one item and
the existing payload byte limit still applies. `SharedFolderItemLimits` checks
creation and uploads and keeps rejected changes locally with a notification.
Existing oversized remote folders remain readable and may shrink incrementally;
an update still above 100 must strictly reduce the stored item count. No local
or remote tree is truncated. Party and one-time limits are separate.
Cloud listing is on demand rather than another background poll. Shared and party People screens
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

`MembershipOfferScreen` presents a general Patreon benefits page plus contextual one-time-send,
durable live-folder and Hoplite sponsorship offers using `MembershipOffer` copy.
Free-user shared-folder creation opens the live-folder offer before creating a draft.
That offer reuses the general four-benefit grid, states the $3/month requirement,
and keeps the existing Patreon checkout and account-linking actions.
The shared membership offer's
Continue handler uses `MembershipCelebrationTrigger` to consume a newly paid or
relinked account celebration once, then starts `MembershipCelebrationOverlay` on
the resolved destination without replacing it or intercepting input. Root settings,
waypoint-list, modal, and popup-host render tails draw it only for the active destination.
The effect builds for 2.4 seconds and resolves by 3.6 seconds; the confirmation
docks at the top, holds until 6.7 seconds, and exits by 7.4 seconds. Focus loss
pauses its clock; changing screens dismisses it.
`MembershipCelebrationCopy` selects either thank-you headline with equal probability
once per playback and supplies the membership confirmation copy.
Settings, send, live-folder, and party offers all use this same handler;
background auth callbacks never start playback and sponsored free members do not trigger it.
Arc, Current, and Comets use independent motion choreography in
`MembershipPathCelebrationRenderer`. All six production effects frame the player head
and share the normalized two-valley W trajectory: Swirl winds helices
around it, Aurora uses it for curtain edges, and Constellation connects stars along it.
Settings expose one Patreon membership row: Explore benefits opens the general page;
eligible memberships show Waypoint sharing active and Unlink. Linked memberships without
sharing access show Upgrade plan, with Unlink in a separate connection row. Early Access
alone is ineligible; wWaypoint Sharing and Early Access + wWaypoint Sharing grant access
according to the backend's tier-ID allowlist. Browser linking/unlinking exposes Open browser
and a local countdown, waits for backend push for up to two minutes, preserves the Minecraft session and
invalidates late callbacks. Explicit refresh remains available through the membership offer.
`GeneralMembershipBenefits` and its renderer own the general page's measured two-column
benefit cards, price card and gray tier caveat immediately above the live-sharing CTA.
`EarlyAccessPerk` marks early-access perks with an asterisk across membership offers.
Its shared tooltip clarifies that early access is excluded from the $3 sharing tier;
hover uses logical modal coordinates, and vanilla tooltip queuing uses actual screen
mouse coordinates through the modal's unscaled overlay hook.
`MembershipOfferRenderer`
owns the heading and access rule. The sending offer uses `SendMembershipBenefits`
and its renderer for a $3/month price card, four measured title/description rows,
an explicit same-world send scope, blue CTA and a separate Patreon tier link.
The party offer uses `PartyMembershipBenefits`
and its renderer for the creator-confirmed $3/month price, three concise perks and tier caveat.
The live-folder offer keeps the single extra-benefit line. The party price row retains `PartyPowerPreview`
to connect the current player's skin to the existing folder texture. `PartyPowerPulse` supplies a slow illustrative
transfer, static in reduced/no-animation modes; it is not a sync status.
`PartyPowerActionVisuals` shares the native 16-pixel lightning texture, warm outlined
button and slow glow between the offer CTA and party-manager/list/map entry buttons.
`MembershipOfferLayout` measures copy before placing actions and fitting the modal.
`MembershipOfferButton` supplies contextual outlines and keyboard actions. The footer
keeps Back beside one Connect/Refresh action; account feedback replaces selection context
in a measured status slot for sending or a reserved slot for live folders. Party offers omit empty feedback space
and measure actual account notices only when present; their tier caveat is italicized.
Membership selection opens
Patreon; connecting uses the existing secure account-link flow. Explicit access refresh
reuses the verified Minecraft session; browser membership changes arrive on the account
stream. Offers are loaded once on demand and invalidated by account/policy signals,
with explicit refresh available and no timed retries. Returning never submits a send automatically.
`WaypointSendBatch` retains undelivered recipients and presents typed backend
rejections; credit quotes/consent now precede new one-time sends. Free-to-paid sends
remain available. `PartyMembershipPrompt` shares the unpowered-party banner between the
folder editors and party manager, excluding already-sponsored and other-network parties.
The Party membership offer reads `Info.powered()` (`canEdit`) independently of
the requesting account's presence status, avoiding a funding prompt for a funded party.
These offers add no persisted state or new entitlement rules.

`SharePlayerFace` retains skins already observed online so roster faces remain stable
when a member disconnects from the Minecraft server. Optional skin-provider failures
retain cached/default drawing, and `RemoteSkinRequests` attempts each UUID once per
client session rather than retrying from rendering. LAN default skins are checked against the listed offline UUID as
well as the verified account UUID; offline UUIDs never replace an online skin identity.
Shared-folder list rows show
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
On release, an otherwise-valid move into an unpowered Party Folder opens its
membership offer instead of the rejection toast/shake. Drag cleanup finishes before
the popup opens, and returning never retries the move automatically. Other permission,
structural, sorting and connection-related rejections retain their normal feedback.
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
general live hints and initial account recovery, shows a member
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

`TextInkMetrics` measures active bitmap glyph pixels for label placement and backgrounds. Before 1.20.5, `LegacyFontAccessor` obtains the active font set and `FontSetAccessor` reads its `providers` list; later targets use the font manager and `activeProviders`. Font advance and line height are fallback spacing, not visible glyph bounds.

`WaypointLabelGraphics` keeps item resolution and clipping in vanilla. From 1.21.6, `GuiItemAlphaCaptureMixin` records scoped opacity on vanilla's submitted item state and `GuiRendererItemAlphaMixin` applies it during atlas drawing. The capture hook selects the exact native item overload by descriptor. Older clients use `LegacyItemAlphaRenderer` and `LegacyItemAlphaComposite`: native items render into one reusable transparent target, then their finished pixels are composited with opacity. The target is replaced on resize and released at client shutdown. Both 26.x GUI facades preserve source-region dimensions separately from output dimensions when scaling textures; their player-face bridges always sample 8×8 skin regions at any display size.

The shared GUI item atlas allocates one slot of `16 * guiScale` texels per item model and blits it back over exactly `16 * guiScale` physical pixels, so a slot is pixel-for-pixel with its output. Never raise that base size: the atlas is global, the blit samples nearest, and minifying every item in the game destroys thin high-frequency detail, most visibly the scrolling enchantment glint. `ItemAtlasResolutionCompatibilityTest` guards this.

Labels are recomputed from the camera every frame and must not be baked into a multi-frame HUD cache. `WaypointOverlayLabelRenderer.render(...)` therefore scopes its drawing through `GnetumCompat`, a reflective, fail-closed shim that registers the wWaypoints HUD element with Gnetum and asks Gnetum's own `disableCachingForElement` to stop caching it. Without Gnetum every call is a no-op. Gnetum special-cases JourneyMap's waypoint decorations for the same reason.

The primary Label Stylist is the global settings page. A secondary/detached stylist edits one waypoint. Keep both paths consistent, especially preset updates, preview color, reset, block properties, and undo.

## World rendering

`WaypointWorldRenderer` owns 3D block highlights and connections. It runs from native Fabric, NeoForge, or Forge world-render adapters, separates ordinary depth-tested geometry from through-wall/transparent-host work, and has a post-Iris composite path invoked by `GameRendererPostCompositeFillMixin` so filled highlights survive shader-pack composition.

Forge 1.21.1's translucent-stage hook runs after vanilla applies the view matrix to `RenderSystem`; its adapter passes an identity pose for camera-relative vertices. Multiplying the event view matrix again rotates highlights twice and separates them from their blocks. Forge 1.20.1 retains its native pose-stack event contract.

Fabric/Quilt before 1.21.9 uses the legacy `WorldRenderEvents.LAST` callback with camera-transformed matrices and an immediate buffer. Minecraft 1.21.9 uses its renderer mixin; 1.21.10+ uses the newer Fabric world-event package. Registering the waypoint manager alone does not install a render callback.

`CompatVertex` finalizes every position/color and line vertex with `endVertex()` before Minecraft 1.21. Newer consumers finalize implicitly; omitting the legacy call produces empty geometry batches without throwing.

Minecraft before 1.21.11 reads line width from `RenderStateShard.LineStateShard`; 1.21.11+ reads it from each `POSITION_COLOR_NORMAL_LINE_WIDTH` vertex. `WaypointBlockRenderTypes` therefore caches legacy line render types by pass and resolved width, while modern targets keep one pipeline and pass width per vertex. Keep every depth, transparent-host, and through-wall outline path on this boundary so per-waypoint thickness overrides remain consistent.

`RenderPipelineBuilderCompat` selects the native visible-depth comparison and camera-directed polygon bias. Minecraft 26.2 uses reversed world depth (`GREATER_THAN_OR_EQUAL`, positive bias); earlier targets retain conventional depth. Both ordinary block pipelines and post-composite fills share this boundary; through-wall outlines bypass depth.

Geometry comes from:

- `BlockModelHighlightGeometry` / `BlockModelShape` for cached voxel/model outlines; `BlockModelClumpBoundary` subdivides model faces at neighboring shape bounds and classifies edges against their local union, preserving partial joins and inward corners. `ClumpModelOutline` merges actual model boxes and collinear edges, caching by model geometry. `ClumpInteriorSupports` omits only corner legs enclosed by matching legs in all three adjacent clump members; exposed legs, model contours, and the original fill remain intact. Both decisions are camera-independent;
- `ClumpCubeHighlightGeometry` for clump members;
- `WorldBlockIconService` and related lookup helpers for block/icon resolution;
- `WaypointSettingsResolver` for global defaults plus per-waypoint overrides.

Labels are not world geometry; they render later through the HUD callback. This split is intentional. When changing visibility, fade, through-walls, projected dimensions, or group collapse, check both the 3D block pass and the HUD label pass.

Minecraft 26.3 moves GPU APIs to RenderPearl; Stonecutter adapts both Java imports and mixin descriptors. SDL input is normalized at the screen boundary by `SdlInputCompat`, while native key names remain the persisted keybinding identity. `GLFW26` maps shared key constants and polling onto SDL; `NumericKeyInput` handles the non-contiguous SDL digit rows. `NativeFileDialogCompat` retains worker-based chooser flows and dispatches SDL dialogs on the client thread on 26.3, with TinyFD on older targets.

On 26.2+ Fabric/Quilt, waypoint geometry must enter `LevelRenderEvents.COLLECT_SUBMITS`, before feature preparation drains the submission queue. `AFTER_TRANSLUCENT_FEATURES` is already in frame execution: submissions there wait until the next frame, pairing old camera-relative vertices with the new view and depth buffer. On 26.2, `MultiBufferSource` captures highlight batches for `WaypointLateWorldRenderer`. `LevelRendererLateWaypointMixin` inserts its retained frame-graph pass after cloud/weather/transparency composition, before native always-on-top gizmos clear world depth. It preserves native pipelines and world transforms, pools staged GPU buffers with frame/reset/shutdown cleanup, and falls back to ordinary submission for non-native collectors. Other targets retain their existing draw routing.

`dev/bug-reports/WWP-BR116` supplies a separately compiled, opt-in 26.2 Fabric comparison fixture. It seeds only an isolated singleplayer world named `WWP-BR116`, captures floating markers against water/land and opaque occlusion, and arranges approved Before/After windows. It is outside production source sets; its README documents frozen-baseline launch requirements.

## Screens and UI structure

The large root screens are orchestrators:

- `WaypointListScreen`: list/editor lifecycle and dispatch. `WaypointList*` helpers own tree modeling, layout cache, scrolling, selection, drag/drop, context menus, field edits, details controls, color picker, rendering, and undo snapshots.
- `WaypointListHoverDistance` supplies hover-only bracketed distances for waypoint, clump, and group rows in both the list and map panel. It reuses details-editor representative positions, compact waypoint distance labels, and player-coordinate projection into the viewed dimension; unrelated dimensions and folders have no distance. Row text reserves space before lock/access markers and the map edit zone.
- `WaypointListMutationPolicy` is the shared Party/durable-folder permission gate for list previews, menus, and mutation boundaries; folder-drop previews use the manager's non-mutating `canAddMemberToFolder` check, which is also enforced by the final add operation.
- `SettingsScreen`: navigation/page lifecycle and dispatch. `Settings*Page`, `SettingsComposer*`, search, navigation, row-control, render, scroll, and undo helpers own the actual behavior. Its 28-pixel top chrome and 18-pixel controls intentionally match wWorld Map.
- `PresetLibraryScreen`, `ImportExportScreen`, `WaypointStylistScreen`, and `TemplateEditorScreen`: high-level modal flows with adjacent helpers/services.
- `WaypointShareScreen`: one-time send selection/search/scroll orchestration, local-folder Send/Share mode choice, and shared-folder management; `SharePlayerRowButton` owns player-row rendering and selection feedback.
- `Ui*` classes: the shared theme, controls, popup host, dropdowns, sliders, list viewport, and texture buttons. wWorld Map consumes a small subset, so avoid casual visibility/signature changes.

`SettingsExtensions` is the deliberate external settings-page registry used by wWorld Map. Besides page registration and basic rows, its public contract includes `createScreen(...)` for opening a specific extension directly and `PageContext.toggleWithButton(...)` for compound rows. `ScreenPopupHost` and `WaypointMapListPanel` are also integration surfaces. `WaypointWorldRenderer.renderDefault(...)` is deliberately named to leave the wWorld Map mixin target unambiguous. wWaypoints must still run without wWorld Map.

`ScreenPopupHost` initializes hosted screens through vanilla `Screen.init(...)`, including on first open; `resize(...)` alone does not initialize the Minecraft/font references on older targets. It forwards attach/detach lifecycle hooks while keeping a visual parent attached during nested popups. Hosted screens and independent factory-reset, preset, and import modals call `GuiCompat.beginOverlay` before their backdrop; it flushes parent batches and clears legacy GUI depth through 1.21.5.

`SettingsComposerPanelBuilder` collects static search entries before any mutable composition preparation: search indexing must never save generic elements into a preset. Factory reset deletes owned data before rebuilding shipping presets, including hidden Block Only, and synchronizes the fresh config's active composition and globals. Failed deletion reports an incomplete reset without reinitializing settings or writing defaults back. Normal startup retains its existing globals-only synchronization for legacy migration compatibility.

`GuiCompat.tooltip` takes screen-space mouse coordinates, independently of logical hover coordinates. Through 1.21.5, `LegacyGuiTooltip` queues the active screen's vanilla final tooltip pass with a screen-coordinate vanilla positioner; newer targets use the native GUI deferred queue. Do not draw tooltips inside a menu pose or replace vanilla tooltips to compensate for scaling.

Pre-1.21.2 raw texture blits do not enable blending. `LegacyGuiTextureBlit` scopes standard blending and ARGB tint around native blits, restoring prior blend/color state afterward; this is shared by shape masks and UI icons. Layer icons use the same enabled/disabled color as their row labels. Forge 1.20.1 and NeoForge 1.20.2–1.20.3 use `GuiGraphicsScissorRedirectMixin` to avoid loader module boundaries that cannot resolve Mixin's generated `Args` class; other pre-1.21.4 targets retain the original pose-aware scissor adapter.

Before 1.21.9, `CompatScreen` synthesizes vanilla's double-click flag from the last handled click, screen identity, button and 250 ms window. `InputCompat` preserves it through scalar screen/container/widget dispatch; row actions remain shared across versions.

## Creation and secondary features

- `WaypointTargetingService` shares creation targeting across menu and keybind flows. With block models enabled, grounded non-sneaking creation uses `StandingWaypointSupport` to select collision surfaces touching the player's footprint within the player's X/Z block column, preferring overlapping non-colliding floor controls and single snow layers. Adjacent support never pulls edge placement back from air or a side button. Foliage is excluded; unsupported positions, sneaking, and block-model-off creation retain the height fallback.
- `QuickWaypointController` turns a key press/hold into one waypoint or clump painting, applies defaults/presets, respects current menu-navigation scope, and saves through its injected context.
- Sneaking quick-create presses first check `FloatingWaypointRemoval` for visible, in-scope normal waypoints or open-clump members in air, within 16 blocks and before the world-block hit. These use their block cell as a removal target; that press cannot create, join a clump, or continue painting behind the removed waypoint. Locks remain enforced. Menu/preset creation still targets world blocks.
- `WaypointDefaultsService` and `WaypointSettingsResolver` are the sources of truth for new-item defaults and effective render values.
- `WaypointTemplateService` captures/applies relative structures; `WaypointTemplates` performs facing rotation and unique naming.
- `ChatCoordinateService` parses coordinates; `ChatWaypointIntegration` decorates chat and opens a prefilled create flow.
- `DeathWaypointRuntime` + `DeathWaypointService` create, limit, hide, and delete-on-arrival death markers. A change in the server's authoritative `getLastDeathLocation()` is proof of a death on its own; the client does not have to have observed the dying tick or the death screen, because an immediate respawn -- or one taken between two client ticks, which a grave data pack makes routine -- shows neither. `reset()` on world join adopts whatever the server already knew as the baseline so an older death never produces a waypoint. When the death block is already occupied, `nearestFreeCell` marks the closest free block instead of dropping the death, and the fallback marker is only recorded as created when one actually was.
- `HopliteSupplyDropService`, `HopliteAutoPickService`, and `HopliteWaypointStyle` own temporary Hoplite markers and their appearance/cleanup.
- `WaypointDimensionProjectionService` supports projected Nether/Overworld views while the editor is inspecting another dimension.
- `importers/xaero` parses Xaero files and provides its import screen. The general import/export screens also handle wWaypoints schemas, clipboard batches, merge/replace decisions, presets, and templates.
- toggle-sneak behavior is spread across `ToggleSneakService`, configuration UI, and several narrow Minecraft mixins. Treat it as a separate feature subsystem. Its keyboard tail hook changes only the sneak flag and preserves vanilla's directional movement calculation; input movement fields differ across supported versions.
  `KeybindModifierGuard` records each toggle-sneak click's eligibility at input time and ignores repeats until release. Toggle Sneak accepts held modifiers; other wWaypoints actions retain modifier-chord protection. Native `releaseAll` clears both click and modifier metadata. Rejected clicks are drained before later accepted presses; toggling resets the normal-sneak override baseline so the activating press cannot immediately cancel itself.

## Multiplayer server feature policy

`ServerFeaturePolicy` owns the connection-scoped `wwaypoints:policy` state. The
version-1 payload is a one-byte version followed by a Minecraft unsigned VarInt
disabled-feature mask. `WaypointsFeature` defines the stable bits for the entire mod
(`0x01`), container toggle-sneak modifications (`0x02`), and sign-editor popup
suppression (`0x04`). Bits 3 and above are unassigned and ignored. Death waypoints,
chat-coordinate capture, and Hoplite helpers honor only the entire-mod restriction. Sign suppression
is independent of sneak policy and does not overwrite the saved popup preference. Malformed or unsupported payloads are rejected without replacing the last valid policy;
disconnect and world-join lifecycle hooks reset to the local default.

Native Fabric/Quilt, NeoForge, and Forge adapters register the optional server
payload through their loader-specific networking APIs, including the transitional
NeoForge 1.20.4 registrar whose default is otherwise mandatory. Enforcement belongs at
the feature boundary rather than only in settings UI: whole-mod policy gates
ticks, commands, screens, and rendering; the narrower bits gate their services
and controls. `WaypointsClient.acceptServerPolicy(...)` also shuts down active
state immediately through `ServerPolicyEnforcement`, and listeners let optional consumers such as wWorld Map
remove integration without polling. This is cooperative client enforcement, so
a modified client can ignore it; servers needing authoritative guarantees still
need server-side validation or an allow-list.

The sneak bit restricts only non-vanilla extras: basic Toggle Sneak and its indicator
remain available outside GUIs. Container sneaking, improved interactions, and normal
sneak-key overrides resolve to off without changing saved configuration. The options
screen displays these effective values and keeps the keybind/indicator controls usable.
`ServerPolicyFeedback` posts changed restrictions through the existing top-right
`UiToast` renderer and reports blocked waypoint keys/commands in the action bar.
Whole-mod blocked input is consumed before the tick gate so presses cannot replay
when policy is lifted; folder navigation uses the same rejection boundary.

`WUtilityCommandRegistrar` keeps `/wutility` available even under the whole-mod
restriction; `WUtilityRestrictions` shares the three restriction names with the
Dev menu. Dev toggles add process-local restriction bits to the server mask and
exercise the same enforcement without overwriting player settings or lifting real
server restrictions. Reset Dev clears only the local bits; connection resets clear
both masks. Only the authorized Dev page stays open under whole-mod restriction
so its toggles can be undone.

## Mixins

Mixins are intentionally narrow. They expose render/font/key internals, decorate chat coordinates, intercept sign opening, support toggle sneak, retain hidden potion icons, adjust item alpha/atlas behavior, and provide the post-composite fill hook. The authoritative runtime list is generated by `build.mixin-resources.gradle.kts` into main resources. Keep `src/client/resources/wwaypoints.client.mixins.json` aligned, but changing that source JSON alone does not register a runtime mixin. An incompatible required injection should fail loudly.

The hidden-potion HUD setting uses `renderEffects` on legacy GUI renderers and `extractEffects` on 26.x, including the renamed 26.2 `Hud`; its mixin is registered on every target.

`MinecraftToggleSneakUseItemMixin` wraps the `MultiPlayerGameMode#useItemOn` and `#useItem` calls inside `Minecraft#startUseItem`. Other mods wrap the same operations -- Tweakeroo's flexible block placement and hand restock both run inside `useItemOn` -- and MixinExtras nests the wrappers, so every path through these handlers must call the operation **exactly once** and must never return a synthesized result in place of the chain. Calling it twice drives the other mod's placement pipeline twice for one click; returning without calling it cancels that mod entirely.

`KeyMappingClickModifierMixin` observes the modifier state at the moment of each in-game key press and never cancels. `KeybindModifierGuard` consumes it so a wWaypoints bind on, say, `B` no longer also fires for another mod's `Ctrl+B` or `Alt+B` chord; Tweakeroo's flexible-placement hotkeys default to Left Control and Left Alt. Toggle Sneak is the exception: it accepts modifiers while retaining fresh-press filtering. Shift is deliberately not a blocking modifier because sneak plus quick-create is existing behavior. Route every wWaypoints keybind through `KeybindModifierGuard.consumeClick`/`drainClicks`, and raw key polls such as the folder navigation binds through `blockingModifierDown`, rather than reading `KeyMapping` state directly.

`FlashbackInputCompat` optionally reads Flashback's active ImGui keyboard/text capture
through reflection, including its relocated ImGui package. Flashback does not open a
Minecraft screen for editor fields. The keybind guard drains typing presses and
blocks held creation/folder keys until release, including after text focus leaves;
Toggle Sneak's modifier exception must never bypass text capture. Normal gameplay
and installations without Flashback retain their existing input behavior.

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

Release 0.8.1 uses stable versions for Fabric/Quilt 1.21.11 and 26.x; earlier
Fabric/Quilt targets and every Forge/NeoForge target declare `0.8.1-beta`.
Target overrides in `stonecutter.properties.toml` control both metadata and
filenames. The two GitHub releases share one source commit; their artifact sets
are disjoint. Release notes live in `docs/releases/0.8.1.md` and `0.8.1-beta.md`.

The historical `0.8.0` release separately promotes NeoForge 1.21.11 to stable. Its rebuild uses the unchanged `0.8.0` source tag with one target version-property override; provenance, hashes, publication links, and verification are recorded in `docs/releases/0.8.0-upload-metadata.md`. This does not change the current 0.8.1 target defaults.

Fabric and Quilt share one intermediary-mapped distribution artifact per tested compatibility cohort. The artifact contains both `fabric.mod.json` and native `quilt.mod.json`. `gradle/shared-loader-metadata.gradle.kts` generates Quilt metadata from the expanded Fabric descriptor, preserving the Fabric `main`/`client` initializer interfaces that Quilt Loader also invokes. Never substitute QSL `init`/`client_init` keys for those classes. The generator adapts dependency ranges, custom ModMenu fields, license representation, and legacy access wideners; `jar` and `remapJar` validate descriptor parity and referenced resources, including when tests are skipped. `SharedLoaderMetadataTest` also parses the descriptor using the pinned native Quilt loader on Quilt targets. CI covers both 26.3 Quilt and 1.20.5 Quilt (a multi-version range plus access widener). NeoForge and Forge remain separate artifacts because their Minecraft classes and native loader entrypoints are remapped differently.

Modrinth version uploads must explicitly select both `fabric` and `quilt` for every shared jar; both descriptors are packaged, but verify the website loader selection explicitly. The release-specific `docs/releases/*-upload-metadata.md` guides list exact Minecraft versions, loaders, dependencies, release channels, and verified file hashes. Website loader labels are upload settings, separate from the runtime descriptor.

The release process owns Modrinth upload preparation and publication for verified release artifacts. It collects one explicit release/beta/alpha channel and one verbatim owner changelog for the entire batch. Uploads run sequentially by loader group (Fabric/Quilt, NeoForge, Forge), oldest to newest Minecraft version within each group. Preparation performs no remote writes; publication requires authorization for the concrete Modrinth batch, checks for existing/conflicting uploads, and verifies each remote version before continuing. This skill does not implicitly build, change versions, or publish GitHub releases.

Quilt development runs keep dependency jars intact with `splitModDependencies=false`, while main/client source sets remain separate. Quilt cannot discover metadata inside Loom's grouped split dependency jars. `build.fabric.gradle.kts` mirrors the generated Fabric development launch properties to Quilt's `loader.*` keys so it discovers the named development outputs and matching game jars.

From 26.3, Fabric/Quilt compile classpaths use the shared Mixin 0.17.2 annotation ABI;
runtime dependencies remain loader-owned. Newer Fabric Mixin declares `Redirect.at`
and `slice` as arrays, whose compiled form crashes Quilt's scalar annotation reader.
`SharedMixinAnnotationCompatibilityTest` inspects configured mixin bytecode to prevent
that mismatch; release validation must also start the combined packaged JAR on both loaders.

`gradle/compatibility-cohorts.gradle.kts` owns the current Fabric/Quilt and NeoForge groups: `1.20-1.20.1`, `1.20.2`, `1.20.3-4`, `1.20.5-6`, `1.21-1.21.1`, `1.21.2-4`, `1.21.5`, `1.21.6-8`, `1.21.9-10`, `1.21.11`, `26.1-26.1.2`, and `26.2`. Only the oldest node in each compatibility group emits a public JAR. The matrix contains 90 nodes and collects 43 jars: 13 combined Fabric/Quilt, 11 NeoForge, and 19 Forge. Minecraft 26.3 has a separate Fabric/Quilt cohort using Quilt Loader 0.30.1 or newer (Fabric API requires its advertised Fabric-loader API 0.19.3); Forge and NeoForge 26.3 nodes remain absent until those loaders publish release coordinates. Forge covers every published release from 1.20 through 26.2; 1.20.5 and 1.21.2 have no published Forge coordinate and are intentionally absent. Legacy NeoForge 1.20.1 remains excluded. Forge uses separate version artifacts except the verified 26.1–26.1.2 cohort. All three 26.1-series versions have explicit nodes for each loader; their oldest 26.1 node produces the combined Fabric/Quilt jar and separate NeoForge and Forge jars. Native cohort floors are NeoForge 26.1.0.19-beta and Forge 62.0.9/JavaFML 62. `WaypointsForgeRenderEventsModern` owns 26.1+ callbacks and implements both extracts overloads for Forge 62/63/64. `WaypointsForgeRenderEventsFrameGraphModern` owns 1.21.8–1.21.11 callbacks, preserving the separate targets/executes signatures on those loaders. Both adapters retain the main render-target dependency and call the shared renderer. Public names follow `wWaypoints <mod-version> Fabric <game-range>.jar` (Fabric + Quilt), `wWaypoints <mod-version> NeoForge <game-range>.jar`, and `wWaypoints <mod-version> Forge <game-version>.jar`.

Architectury Loom remains build tooling, but Architectury API is not a runtime dependency of any artifact. Fabric/Quilt metadata must require Fabric API only; NeoForge and Forge metadata must not declare Architectury. Native loader adapters own all runtime integration.

`gradle/resource-pack-metadata.gradle.kts` expands `pack.mcmeta` for every target using its native resource/data pack formats. Minecraft 1.21.9-1.21.11 straddles the native format-validation transition: resource formats are above the resource cutoff but below the data cutoff, so one shared numeric range cannot pass both codecs. NeoForge uses its description-only optional-format contract, while Forge declares the current data format and relies on its native current-format `mod_resources` aggregate for the component's assets. Modern targets after that transition use min/max bounds normally; missing metadata causes Forge's loading-warning screen. `build.forge26.gradle.kts` supplies an identity Tiny mapping only to development runs because Loom's installed naming/mixin remappers still require explicit configuration for unobfuscated Minecraft.

NeoForge metadata uses `iconFile` for the existing square icon from 26.2 onward and `logoFile` on older loaders. `ModIconMetadataCompatibilityTest` checks the processed descriptor and asset; the 26.2 deprecation is a native loading issue that need not appear in logs. The read-only development agent in `dev/smoke/StartupProbe.java`, built by `scripts/build-startup-probe.ps1`, records title-screen reachability and native loading issues without sending input or changing game state. See `dev/README.md`; audio initialization alone is insufficient startup verification.

`1.21.5-forge`, `1.21.10-forge`, and `1.21.11-forge` use `build.forge2111.gradle.kts` with ForgeGradle 7.0.40, their pinned Forge releases, official mappings, and Java 21 under the existing Gradle 9.7/Stonecutter matrix. ForgeGradle's supported source-recompilation pipeline rebuilds enclosing and anonymous Minecraft classes together; Loom's joined binary-patch path leaves incompatible codec classes on 1.21.11; 1.21.5 has a duplicate ScissorState mapping and 1.21.10 loses native class access. The official MDKs/installers use official runtime names for all three, so no reobfuscation step is needed. Main and client inputs remain combined, and main classes/resources share `build/sourceSets/main` so Forge discovers the metadata and annotated entrypoint together during `runClient`. The standard `jar` is already in those Forge targets' runtime namespace; `buildAndCollect` and Maven publication use it directly. Other targets retain their existing build scripts. Verify with `STONECUTTER_CI_TARGET=1.21.11-forge` and the explicit target's `check`, `assemble`, and `buildAndCollect` tasks; its `runClient` uses isolated `run/1.21.11-forge`.

Configuring all 90 Stonecutter nodes takes tens of minutes because every node applies a loader plugin, and it dominates any build that does not narrow the matrix. Three project settings address this: `org.gradle.configureondemand=true` evaluates only the projects the requested tasks reach, `org.gradle.caching=true` reuses task output across nodes and runs, and `org.gradle.jvmargs` is deliberately unset so `GRADLE_USER_HOME/gradle.properties` keeps one heap size for the whole machine and Gradle does not fork a daemon per argument combination. Narrow explicitly with `-Pwwaypoints.targets=` or `STONECUTTER_CI_TARGET`; both accept a comma, semicolon, or space separated list, and the active and version-control nodes are always included.

The default Stonecutter development target is `1.21.11-fabric`. Useful commands:

The push/PR workflow builds `1.20.5-quilt`, `1.21.11-fabric`, `26.2-forge`, `26.3-fabric`, and
`26.3-quilt`; the 26.3 jobs use Java 25. The native parity harness constructs
26.3 mouse events through `SdlInputCompat` so its clicks exercise actual SDL
button values rather than the legacy screen indices.

Local launch property `wwaypoints.devCommands` opts into the sole client-only `/dev`
command through `ClientCommandRegistrar` and `dev/DeveloperCommandRegistrar`.
It opens the existing `SettingsScreen` on a hidden Dev page, exposed as a sixth sidebar
row only in that command-created instance. Ordinary settings and settings search never
expose Dev. `SettingsDevPage` owns its controls and instance authorization; settings
reopens retain that instance state, and its reset clears previews and diagnostic overrides without resetting
player configuration. Its process-local `DeveloperPreviewState` controls the optional dated
party-offer button, trial-button copy, membership presentation in settings/offers,
and normal or exhausted-credits sending popup previews.
Tier previews use `membershipPreview(real)` only in presentation; authentication and
sharing services retain the authoritative snapshot. Preview offer actions perform no
billing, linking, unlinking, or party activation. Normal launches default off. See `dev/README.md`.
The command queues settings after chat closes using `tell` before Minecraft 1.21.2
and `schedule` on later targets; executing inline would close the opened settings.

```powershell
.\gradlew.bat test
.\gradlew.bat build
.\gradlew.bat cleanCohorts buildCohorts
```

`runClient.bat <profile>` is the default fast 1.21.11 Fabric development launch.
Version-named Fabric profiles also select 26.1, 26.1.1, 26.1.2, 26.2, or 26.3;
`-Target` selects one explicitly for custom profiles. These targets enable
DevAuth with `authenticatedDevClient`; `-AuthProfile` reuses an existing
test profile's authentication directory without copying credentials. A+B
retain their separate profile-local accounts and default 1.21.11 target.
It compiles through the isolated Gradle target only when source/build inputs are
newer than the local launch cache, then starts Java directly on repeated runs.
Use `runClient.bat <profile> -Refresh` to regenerate that cache explicitly. The
generated machine-specific classpath stays ignored under `build/`; game data and
profile-local DevAuth credentials stay ignored under `run/`. DevAuth is enabled
only for authenticated development runs and is never bundled into release jars.
For single-client runtime verification, use `runClient.bat sharing-client-b -NoWindowLayout`
with the established wSmoothie account. Use `runClient.bat sharing-client-a` plus
`runClient.bat sharing-client-b` only when sharing or another multiplayer check
requires two simultaneous players, or A+B was explicitly requested. A+B use separate
processes and distinct accounts (A: MemberOne, B: wSmoothie), matching the Run Client
(a)/(b) actions. For paired runs, let the first
client finish any compilation/cache refresh before launching the second. The
launcher also serializes shared cache refreshes and holds a per-profile mutex for
the client's lifetime to reject duplicate processes that would lock Fabric's
processed-mod cache.
On Windows, the fast launcher docks sharing client A to the left half and B to
the right half of the primary monitor after their Minecraft windows appear;
other profiles retain their normal placement.
Native library extraction uses each profile's `.native-temp` directory so A+B
cannot overwrite or lock the same temporary DLL while starting. Preserve
both profiles' game data and credentials when rerunning; inspect each profile's
`logs/latest.log`. Use Prism only when explicitly requested for the current task.

`cleanVersionBuilds` removes only generated `versions/*/build` output while preserving collected cohort JARs.

NeoForge 1.20.2–1.20.4 artifacts emit legacy `META-INF/mods.toml` with a JavaFML 1-compatible minimum and both `mandatory=true` and `type="required"` dependency fields. FML 1 reads mandatory; FML 2 reads type. Later targets retain `neoforge.mods.toml` and their existing loader ranges.
Forge 1.21.3/1.21.5 use `ForgeLevelRendererWorldMixin` for the missing world-stage event; 1.21.6/1.21.7 use retained frame-graph and HUD mixins while those public events are absent. Forge 1.21.4 uses the classic create-pass event; 1.21.8 onward uses the typed pass-definition event. Typed mod events use the mod bus group on 1.21.6–1.21.8 and static buses from 1.21.9. These bridges preserve the shared renderer and always retain the main render target for added frame passes.

The older Forge Loom targets register `wwaypoints.client.mixins.json` through Architectury's Forge extension so development launch arguments and distribution `MixinConfigs` manifests both activate it. The shared buildscript classpath also contains Fabric Loom's identically named API, so `build.forge.gradle.kts` resolves that Forge-only registration on the actual extension. A Mods/title-screen launch cannot verify this: missing accessors first fail when world/HUD rendering begins.

Tests cover persistence/migration, manager hierarchy rules, creation services, label/preset behavior, UI math/state models, import/export helpers, and render contracts. Runtime checks must use an isolated CLI/Gradle instance, never a personal launcher installation.
`gradle/native-render-test.gradle.kts` creates the opt-in `nativeRenderTest` source set and `nativeRenderTestJar` task only with `-PwwaypointsNativeRenderTest=true`. `src/nativeRenderTest/java/com/wwaypoints/dev/nativerender` owns real-client parity scenarios, loader tick registration, native screenshots, and atomic JSON evidence. Its separate development mod uses its own package to avoid Forge/NeoForge split-module packages; none of these classes enter release artifacts. GUI opacity fixtures call production renderers, reset checks exercise the production confirmation and persistence paths in disposable profiles, and world fixtures validate native block shapes and line of sight before capturing depth/opacity modes. World captures release mouse capture and repin the fixture camera immediately before framebuffer capture so physical cursor movement cannot change the comparison view. Successful compilation, scenario assertions, pixel analysis, and visual review remain separate verification gates. See `dev/README.md` for activation and limits.
NeoForge 1.21.1 and 1.21.3+ unit tests use `gradle/neoforge-unit-tests.gradle.kts` and the target's matching official `junit-fml` bootstrap. Native block initialization loads modded feature flags and requires an active FML loading mod list. Real mod/test classes and processed assets load together as a test-only `GAMELIBRARY`; client mod metadata is omitted from that copy so headless tests do not initialize the client entrypoint. The test JVM opens `java.lang.invoke` for FML's transforming module loader. Each target gets a separate `build/neoforge-unit-test` working directory and a copy of client sources for the existing source-contract tests. Loader configuration and caches stay there. FML 4-9 targets (Minecraft 1.21.1 and 1.21.3-1.21.8) additionally use `gradle/neoforge-legacy-unit-tests.gradle.kts`: it supplies the userdev JUnit argument file, resolved bootstrap module path, and Loom's `forgeRuntimeLibrary` classpath. FML 10+ retains its direct bootstrap. These tests verify native classes and domain behavior; they do not replace a real client launch or UI checks.
Forge 47/52 and the 1.21.3–1.21.8 userdev targets expose no transforming JUnit run. Their pure standing-waypoint geometry tests remain in the ordinary suite; the native snow-state assertion runs through the standalone `snow` scenario of `NativeSnowParityScenario` after an isolated client reaches the title screen.

The legacy render-state access widener applies only before Minecraft 1.21.5, matching `LegacyRenderTypes` and `LegacyRenderTypesNeo`. `RenderPipelineStateFactory` owns the 1.21.5–1.21.10 composite state and accesses native protected line-width state through `RenderStateShard` inheritance; ordinary and post-composite pipelines share it. Modern render-pipeline targets do not configure that obsolete widener; access-widener validation remains enabled for targets that use it.
`scripts/shared-folder-reliability.ps1` runs the separate durable-folder suite on
already launched authenticated LAN profiles. Its Initial/AfterRestart stages
check shared snapshots, cap rejection, permissions, owner-offline edits,
process-restart persistence, leave/reinvite and stop-sharing preservation.
Use `run-lan-debugger.ps1 -LaunchOnly -NoWindowLayout` to prepare those clients;
the shared suite never invokes the Party suite. `restart-shared-folder-clients.ps1`
preserves the run identity while restarting only this worktree's A+B, records
process IDs/start times and observed master volumes without changing profile options.
See `dev/README.md` for restart and cleanup instructions.
The opt-in harness can open the real membership popup with
`open_membership_party` and capture it with `capture_ui` without party or waypoint
mutations; see `dev/README.md`. The package bridge stays outside production artifacts.
`LanDebuggerOneTime` exercises real quote/send/accept paths using guarded paired
account fixtures; its explicit maximum charge defaults to zero. Cleanup is
prefix-scoped and refuses uncertain sends or linked trees. `once_observe` reads
the completed activity request without changing cadence, and `offers_refresh`
reads policy without granting access. Commands complete before the next status
sample, so regression scripts wait for matching fresh fixture state.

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
accepted participants' Patreon entitlements or a valid party promotion grant determine
whether the folder is editable. A free new leader retains an accepted paid member's
sponsorship. The transfer guard resolves native nicknames through scoped identity;
nick/unnick invalidates cached leadership until a fresh roster arrives. Promotions
are consumed once native and backend leaders agree, preventing alias removal from
replaying an old transfer. Creation by a guest includes the logical leader as an
invitee; logical ownership alone does not establish accepted backend participation.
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
reconcile against suppressed, paged `/pl` chat rosters:
missing wWaypoints members receive a folder-only invitation. A rejection because
the player belongs to another Party Folder posts a warning and blocks that member's
retries for ten minutes or until a native join/departure resets the block; other
members remain eligible. Stale folder members are
removed, and accepted Hoplite invitations authorize the matching hidden folder invite
before a later list response establishes leadership. A recent Hoplite invitation keeps a
newly forming Party Folder alive while `/pl` reports no active party. Disbanding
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

`HopliteChatListScan` uses Hoplite's plain-chat `/pl [page]` and
`/fl [page]` responses. It suppresses correlated list headers, entries, page
footers, and vanilla unknown-command headings/cursor context for internally sent
list commands. Any intervening outgoing command releases error suppression;
failed scans retain the bounded retry flow without treating an error as an empty roster.
`ChatListenerCoordsMixin` routes server system messages through
`ChatCompat`: before 26.1 the native boolean means overlay (process false), while
26.1+ uses it for server origin (process true) and routes overlays separately.
Local client messages must not become native party evidence. Party reconciliation reads every required page and rejects a truncated final
page; timeouts retry at 1.5, 5, and 15 seconds before yielding. Friend discovery stops once
the header's online count has been collected, treating any activity other than explicit
Offline as online. Party roster parsing retains Hoplite's Online/Offline marker for
Hoplite-only members. Hoplite's privacy-forced Offline marker cannot establish a disconnect or
start a removal countdown. An explicit server disconnect notice
starts the five-minute removal countdown immediately; Hoplite's friend-online notification
clears it when no separate network-reconnect message is emitted. A newer authenticated
presence update also clears that shared presence state when Hoplite omits reconnect notifications,
updating both the party screen and folder people preview without changing native membership.
Party HTTP responses carry optional `X-WWaypoints-Presence-Age` metadata on both 200 and 304:
the transport converts server heartbeat ages to conservative local times using request start,
never reuses cached presence metadata, and preserves the folder's ETag/body cache. This avoids
comparing client/server clocks or letting pre-disconnect presence clear a fresh disconnect.
Filtered network-player responses carry the same metadata for local and cloud parties.
Native disconnect changes request an authoritative Party refresh; backend presence signals
refresh scoped roster observations, which can clear a confirmed disconnect without rereading
the Party tree. There is no timed fallback or five-minute safety refresh.
Hoplite can omit every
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
the client accepts it automatically. Party invitations never enter the manual sharing
inbox or its notifications, including legacy requests outside Hoplite. Acceptance
rechecks active Hoplite management before starting membership work or sending HTTP;
ordinary waypoint and durable-folder invitations remain available everywhere.
Default non-Hoplite mutual-visibility discovery is
unchanged. See `dev/README.md` for the recording workflow.
The default-on **Add New Waypoints to Party** setting creates/reuses a direct username
subfolder in the current editable Party Folder and places ordinary waypoints and clumps
created from the waypoint menu or creation keybinds there. Each client remembers its own
username-folder color in global config and reuses it when creating that folder in a later
party. Username folder names are fixed, and only the matching authenticated account can
change that folder's color or move/delete the folder itself; all party editors can still
manage its contents. Automatic death, supply-drop, and Auto Pick waypoints remain outside it.

The default-on **Allow Party Members to Warp for Me** setting controls the logical
Hoplite leader's consent for the Party Folder **Warp** action. `PartyWarpService`
publishes that capability only for an active, powered cloud party and consumes
fixed-purpose warp metadata from the existing party refresh flow. The backend
atomically enforces accepted membership, sponsor entitlement, leader consent and
a shared, server-enforced 15-second cooldown for teammate requests. Leader-origin relay
requests are rejected; the confirmed native leader's own button sends `p warp` directly,
independent of teammate consent/cooldown, without resetting that cooldown.
Only the connected leader can claim a five-second,
single-use request; `HoplitePartyIntegration` then sends the literal `p warp` command.
No payload contains command text. Claim completion rechecks consent, confirmed native
leadership, server policy, account, party epoch and the exact connection/instance.
Unpowered parties send no warp, capability or claim requests; old backends/clients
without capability metadata fail closed. `PartyWarpAction` shares the existing
16-pixel lightning icon and live disabled/cooldown tooltips between the Party Folder
list/map footer and Party management. Warp uses no new polling loop or config version.

Forge 1.20.2–1.20.4 policy packets use the native optional event channel and clientbound context. Forge 1.21 requires a no-argument entrypoint and a narrow HUD mixin because its native event is absent. `gradle/forge-bootstrap.gradle.kts` fixes only development resolution: Forge 1.20.3 substitutes the first published bootstrap-dev 2.1.0 for unavailable 2.0.0, and Forge 1.21 retains Minecraft jopt-simple 5.0.4 for its module name. Forge 1.20.3 development classes/resources share one output directory for native mod discovery. Forge 1.20.6 retains Java 21 bytecode with the older Mixin language level supported by its loader; synthetic-free scissor redirection covers the Forge 1.20.x line.

World-render callback registration lives in `WaypointRenderCallbacks`; `WaypointsClient` delegates startup registration without changing the version-specific rendering phases.
