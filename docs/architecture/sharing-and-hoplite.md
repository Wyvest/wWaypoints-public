# Sharing and Hoplite architecture

Read this for account delivery, recipient discovery, one-time sends, durable shared
folders, or Hoplite Party synchronization. Use [the architecture map](README.md)
for other domains.
Paths below are relative to `src/client/java/com/wwaypoints/client` unless linked.
This describes the client contract; backend deployment, policy values, lease
expiry, and cross-instance delivery require separate backend/live verification.

## Ownership and entry points

| Owner | Responsibility |
| --- | --- |
| [WaypointSharingService](../../src/client/java/com/wwaypoints/client/sharing/WaypointSharingService.java) | World/account lifecycle, acknowledged presence, discovery facade, inbox and durable-folder reconciliation. |
| [SharingAuthService](../../src/client/java/com/wwaypoints/client/sharing/SharingAuthService.java) | Minecraft authentication, opaque bearer session, optional Patreon link and entitlement validation. |
| `sharing/SharingAccountStream`, `SharingLiveConnection` | Account socket, revision signals, message frames and reconnect state. |
| `sharing/SharingApiClient`, `SharingHttpTransport` | Typed REST operations, wire parsing, pooled HTTP, gzip and conditional responses. |
| `sharing/SharingCreditService`, `OneTimeSendAttempt`, `OneTimeSendJournal` | Quotes, frozen consent, dispatch identity and uncertain-send recovery. |
| [PartySyncService](../../src/client/java/com/wwaypoints/client/sharing/PartySyncService.java) | Transient Party tree, cloud revisions, dimension snapshots and native cleanup. |
| [HoplitePartyIntegration](../../src/client/java/com/wwaypoints/client/hoplite/HoplitePartyIntegration.java) | Native roster evidence, commands, logical leadership and backend reconciliation. |
| `sharing/PartyWarpService` | Consent-aware request/claim flow for the specific Hoplite Party warp command. |

`WaypointsClient.tickClient` dispatches integration/sharing; world callbacks reset
world services. The message prompt drives menu socket ticks before the server
policy gate. Screens present service snapshots, not authoritative permissions.

## Account and event lifecycle
Minecraft ownership is proven through Mojang; `PatreonAuthStore` stores only the backend's opaque session.
Patreon linking validates ticketed links on the selected backend, rebasing legacy production links.
Waiting screens can request fresh tickets; unlink confirms in-game and uses the verified bearer, without browser cookies.
Validation is initial, explicit or event-driven; obsolete async generations fail. A saved session may be another player's:
the socket opens with it, but preset invitations, operator messages and receive policies wait for
`verifiedSessionToken`. Only a failed first check repeats by itself, three times at most.
`SharingAccountStream` routes the `client` channel to account revalidation and
offer invalidation. `SharingLiveConnection` connects to `/api/v3/stream` and
consumes refresh signals, full operator messages and pace frames; every route is
`/api/v3/`, applied once in `SharingBackend.endpoint`. REST remains authoritative for waypoint
data and permissions: the socket carries no waypoint uploads and cannot authorize a mutation.
`SharingLaunchGate` asks `/api/v3/client/status` once per launch (memory only) whether this release is
served; every request waits for it, a deprecated release stays closed and a failed check backs off, never
permits. `SharingStreamPace` holds the backend pace (clamped): tab-list-only presence and reads wait, moves never.
`SharingAvailability` exposes cutoff without requests; the [availability protocol](../client-availability.md) distinguishes
`update_required` from `service_unavailable`. Only the former offers an update; both block sharing actions
and suppress/clear backend notices and operator messages, including late callbacks. Ordinary 429/503 stays retryable.
Local data/preferences stay usable; restart rechecks the release. No cutoff flag or player override is persisted.
The account socket runs in menus and worlds with an existing token; only a token change/sign-out resets it.
`SharingWorldPresence` closes it on a real leave unless its ready frame has `disconnect_withdraws` (server switch `REALTIME_DISCONNECT_WITHDRAWS`, off by default) (back in 1-6 s, 15 s at most when repeated, six handshakes a minute); invalid contexts skip sharing but keep ticking it;
a closed gate `suspend`s it, a forbidding server blocks it. LAN publication or an Essential-hosted session supplies an eligible context later.
Ready frames establish revisions; later signals coalesce on the game thread. Already-held revisions
cause no read. `presence` hashes compare equality, not order; network/world scopes distinguish
discovery-only changes from roster invalidation.
`PushRefreshSchedule` bounds retries without idle polling. Reconnect baselines repair missed changes.
While disconnected, opening Waypoints requests one paced inbox and folder read, skipping folders
with unsent edits. Screen reinitialization and the map-only editor do not trigger reads.
Generation guards reject obsolete callbacks; one handshake is in flight at most. Failures, budget and backoff
clear only after 60 s up (`STABLE_MS`) or an account reset, so post-ready drops escalate with jitter; refusals wait
Retry-After. HTTP `X-WWaypoints-Pace` applies while no stream is ready. Java answers protocol Ping;
do not add duplicate Pong writes. Initial connection success is silent; recovery,
disconnect and exhausted retries use topic-scoped `UiToast` cards. `SharingToastService`
uses those same styled cards for received waypoints, invitations, folder-sync warnings
and Party disbands, with existing UI icons. Notices do not take focus.
`ClientMessageService` queues full messages for between-session menus; dismissal precedes acknowledgement.
`ClientActivityReporter` registers verified runtime version/loader once per account/process without presence or authentication.

## Context, presence and discovery
`SharingContextResolver` constructs server, world, viewed dimension (including menu overrides), instance and
visibility identities, with LAN/Essential adapters. Storage and sharing identities are separate; do not normalize Party save keys.
Presence publishes changed location/visibility and after socket establishment.
Acknowledged presence gates dependent reads. `SharingPresenceCache` coalesces publication. `SharingPresenceSchedule` bounds failures.
`SharingPresenceWithdrawal` orders departures with pending reports, waiting up to 3 s for a different place when `disconnect_withdraws` is advertised.
With `presence` advertised, the socket reports presence and maps `presence_nack` to `SharingApiException`.
Without that feature, after a drop or after 10 s of silence, presence uses REST (tab-list-only every 30 s; liveness is 45 s). The upgrade advertises
`X-WWaypoints-Large-Roster: 1` for the 32,768-character bound. With `roster` advertised, `SharingRoster`
answers discovery from the snapshot and deltas after the last ack's `roster_rev`; a gap reconnects.
Clients without the header use REST discovery on presence hints. The send quote decides credit eligibility.
With `watch`, `SharingWatch` sends `PartyLocalPresence`'s member names (acked, one frame in flight, retried per
`retry_ms`); `party_presence` or a confirmed watch raises `WATCHED`, a network party read for members elsewhere.
`SharingPlayerDiscovery` coalesces scope reads, retains verified previews and spaces demanded
world/network reads by three seconds. Queued demand uses the latest context and is cancelled before
dispatch after lifecycle resets. `PartyLocalPresence` applies the same cadence to pending roster hints; neither creates idle reads.
`screen/ShareRecipientDiscovery` and `ShareRecipientRefresh` retain newer pending revisions, discard
superseded results, and preserve input on identical results. Tab lists provide visibility, never proof
of mod availability; exact manual usernames also require backend validation.
`SharePlayerFace` shares native-first faces across party, invitation, preset and sharing UI.
`skin/PlayerSkinPreview` also serves Nick Hider, with bounded MCHeads caching and official fallback.
CDN textures never prove identity. Cache eviction releases textures; failures back off.
`SharingSkinProfiles` keeps UUID-keyed login textures separate from nick skins and waits off-thread.
Individual sends/durable invitations use world/mutual visibility, even on Hoplite;
only Party invitations use network discovery. Deliveries are dimension-scoped,
durable invitations world-scoped, and Party membership network-scoped. Self is
rejected. `SharingReceivePolicyService`/`SharingReceivePolicyScreen` edit backend
UUID-bound whitelist/blacklist account state separately from accepted membership and visual settings. Both editors hide prevention controls when unrestricted (empty blacklist); existing restrictions start OFF.
`SharingReceivePolicyMemory` atomically keeps suspended lists by Minecraft UUID in `config/wwaypoints-sharing-prevention.json` with backup recovery. OFF restores the list, defaulting to an empty block list. Backend wire format is unchanged.

## One-time delivery and consent

`SharingCreditService` prepares selection and per-recipient quotes. Known paid
senders/recipients can use a zero-credit cap; unknown/free cases require quotes
and nonzero cost explicit consent. Backend `unlimited_sharing_enabled`/`unlimited_sharing_active`
and valid `unlimited_sharing_expires_on` (YYYY-MM-DD, exclusive Toronto midnight) allow a zero
spending cap. Missing/invalid fields disable it; credit fields retain their meaning.
Paid badges remain truthful; no polling is added. The backend owns balances/expiry/entitlement;
`SharingCreditPolicy` interprets availability, never grants free delivery.
`WaypointSendBatch` retains undelivered recipients after partial success.
`OneTimeSendAttempt` freezes request UUID, payload, location, account, recipient
and spending cap. `OneTimeSendJournal` atomically records attempted sends before
dispatch in `<gameDir>/config/wwaypoints-pending-sends.json`, without tokens or
wallet balances. Unreadable recovery data fails closed. Uncertain retries retain
identity and consent across screen changes/restarts, updating only transient
presence fields. The persisted attempt count bounds dispatches; exhausting it
does not erase the UUID or make a duplicate delivery safe.
Quotes share bounded admission and recheck account/location/cooldown at start.
Waiting does not spend attempts or replace consent. Transport never replays writes;
explicit retries reuse unresolved sends, completed plans cannot redispatch, and
accepted deliveries become independent local copies after acknowledgement.
`AcceptedWaypoints` holds an acceptance whose answer never arrived, for this session only,
and finishes it when the same account is back in the same dimension.

`PresetSharingService` sends immutable snapshots to exact accounts independently of worlds.
Sending requires sender OR recipient membership, or the backend trial; free recipients can accept.
Recipient receive policy and explicit acceptance remain authoritative.
`PresetInvitations` refreshes the account inbox on socket revisions/account baselines with bounded retries.
Two-minute invitation deadlines persist per UUID in `config/wwaypoints-preset-invitations.json`; Settings badges/banners lead to inline library consent.
Notification duration/category are independent of invitation expiry. Sharing embeds an offer for unconnected accounts and a compact Minecraft identity header for connected accounts; its browser-return action uses existing membership authentication. Invitation policy editors share an account/restore-scoped `SharingReceivePolicyEditor`: local drafts update immediately, one PUT runs at a time, and intervening edits coalesce into the next complete snapshot. Pending drafts survive screen changes for the session; failed writes retain the draft with explicit retry. Stale acknowledgements cannot replace newer edits, and account/restore changes retire queued work. Username resolution remains asynchronous and does not lock mode or removal controls.
`SharedPresetSnapshot` preserves composition, globals, block appearance and reset origins.
Custom icons resolve by filename from the recipient's Custom Icons folder. Embedded bytes are discarded.
Remote IDs never replace local identities. Acceptance saves an independent copy
(or identical existing content), then acknowledges. Missing images display a question mark.
Deterministic receipts and accepted/unacknowledged retention make retries safe; unsupported
snapshots remain declineable. Preset file exchange is retired; templates retain free file exchange.

## Durable shared folders

`SharedFolderDraftService`/editor activate local drafts; icons never prove linkage.
`SharingStateStore` atomically persists account-scoped IDs, world, materialized
dimension, revision/hash in `<gameDir>/config/wwaypoints-sharing-state.json`, with
`.bak` recovery. Legacy links require an authoritative matching ID before adoption.

The current promotional allowance permits one free durable folder; sharing membership permits ten. Do not market the free allowance as permanent. Client create,
convert and owner invite/edit controls defer allowance enforcement to backend writes.
Durable folders materialize the same world-specific tree across local dimensions.
Transitions import authority before change detection; stale copies cannot overwrite
newer edits. Absence affects only the requested world. `SharedFolderPages` applies
only complete valid enumeration; malformed pages/IDs/cursors or overflow retain bindings.

`SharedFolderPermissions` stores session-only Viewer/Editor grants; saved bindings
never grant guest editing. Roots remain unlocked: Viewer access is permission
state, not a persisted lock. `WaypointListMutationPolicy` gates list/map mutations
and destinations, while the backend must enforce permission with revision writes.
Owners manage access and invitations; accepted Editors can edit while the owner
is offline. Leaving or stopping sharing retains the local tree. `SharedFolderKeptCopies` gives edited
retained waypoints new IDs before a join would write over them; an untouched copy becomes the shared folder again.
`SharedFolderItemLimits` caps uploads at 100 records including containers; clumps
count once. Oversized existing trees may strictly shrink without truncation.
Party/one-time limits are separate. `CloudFoldersScreen` reads owned metadata and the backend ownership quota on demand.

## Revisioned edits and wire safety

`SharingUploadSchedule` batches changes without indefinitely postponing editing.
Durable uploads share bounded capacity; `SharedFolderDirtyTracker` avoids encoding
unchanged roots. In-flight edits remain pending. Writes use acknowledged revisions
without a preflight GET.

`PartyEditRebase` merges independent fields/membership/clump positions against an
acknowledged base scoped to Party/context/dimension. Remote conflicts/deletions
win; removed containers do not leak children. Revoked permission forbids rebase.
`SharingWireJson` compares exact wire values so float widening cannot create edits.
Acknowledgement records the sent payload, not subsequent local changes. Until then the merge treats a remote
value equal to an upload under way as this player's own, so an edit made after sending is newer, also when the reply is lost.

Party edits have priority over scope-only hints. `PartyRefreshCoordinator` may
overlap overdue reads with uploads but defers applying them until upload completion;
stale reads cannot roll back acknowledged edits. Conflicts and uncertain writes
require fresh reconciliation. Durable reads wait for upload completion.
`SharedFolderThrottledEdits` merges unsent edits with newer cloud revisions using the acknowledged
tree, which survives leaving a world but not a restart. A rejoining Editor resumes edits at an unchanged
revision without it. A hash cannot reconstruct a missing base, so throttled changes then remain
local with export/rejoin feedback, and otherwise the newer cloud tree wins.
`SharingHttpTransport` provides bounded decoding, opportunistic gzip, account-scoped
ETag caching and `SharingRetryBackoff` cooldowns. Only validated 304 responses reuse
cached data. Deliberate POST actions bypass existing background cooldowns at both
request checks; reads, presence, uploads and one-time sends honor them. Server
responses still establish backpressure, and lifecycle validation applies to all work.
Admission rejection and an uncertain committed write are different:
only HTTP 429 skips post-failure write reconciliation. Lifecycle/token guards
discard obsolete completions. Every backend request, including auth/activity/socket
handshake, must send `X-WWaypoints-Version` from `ClientReleaseVersion.current()`.

`WaypointSharingCodec` materializes effective sender appearance and emits compact
format-11 clumps independently of local-file migration; see
[the format contract](../waypoint-format-v11.md). `WaypointSharingSafety` validates
wire size, counts, coordinates, nesting, geometry and expanded properties before
mutation. Compact decoding bounds remain separate from local creation/rendering
limits. Received folder/subfolder visibility is local; individual waypoint/clump
visibility synchronizes. `ReceivedLabelAppearanceService` interprets receiver
preferences at resolution time; canonical stored appearance remains the transport
and persistence source. Attribution and receipt highlights are session metadata.

## Hoplite evidence and Party lifecycle

`HoplitePartyState` interprets native system chat and roster/menu evidence.
`HopliteChatListScan` correlates bounded paged `/pl` and `/fl` responses, with friend
refresh priority; `HopliteMenuScan` observes player-opened menus. Automatic work
never opens inventories or suppresses unrelated containers. Destructive roster
reconciliation requires recent complete evidence from `HoplitePartyRosterAuthority`.

`HopliteNetwork` equates valid default-port `hoplite.gg` addresses for Party scope;
other servers/ports retain exact identity. Native names remain command targets.
`LocalPlayerIdentity`/`PartyLocalPresence` resolve unique authenticated aliases for
presentation/retention, never permissions. Connectivity is account/network/roster
scoped and distinct from native offline countdowns.

Every confirmed native member can receive a local transient Party shell without
backend allocation or recurring polling. A sponsored cloud Party uses the same
tree with authoritative capabilities. Logical Hoplite leader, authenticated backend
coordinator, accepted membership and paid sponsorship are separate concepts.
Managed creation accepts only the activating account and records the native leader
as logical owner, including leaders without the mod. Scoped roster discovery invites
verified participants afterward; logical ownership does not establish accepted membership.
Missing capabilities fail closed. Paid accepted participants can sponsor editing;
native invite/remove/transfer/leave/disband controls still follow confirmed Hoplite
roles when cloud editing is unavailable. Managed Party invitations are reconciled
by integration rather than shown in the ordinary Sharing Requests inbox. They are accepted from the
confirmed leader, or as the only one waiting from a confirmed member (nicknames need a proven account).

`HopliteBackendActions` bounds automatic writes per meaningful context and rejects
old action tickets. Leadership transfer promotes natively, then reconciles the
same cloud Party; `HopliteTransferRequest` requires matching account, connection,
Party and newer authoritative ownership context. Cloud disappearance requests
fresh native evidence rather than inferring a native disband or recreating blindly.
`NativePartyCleanup` immediately removes departed local trees and blocks restoration
until pending acceptance/creation and remote cleanup settle.
`PartyDimensionSnapshots` retains each viewed dimension's pending tree and merge
base; switching invalidates old callbacks and requires a destination read before
upload. Network-wide identity survives lobby/dimension changes; process-local trees
are recovered from authoritative state after full lifecycle resets. A disconnect first sends a waiting edit;
`PartyUnsentEdits` keeps unconfirmed ones in memory, merged back only for the same verified account, Party, network and context with edit access. A departure or a different Party retires them. Party data
must never enter waypoint files: `TransientWaypointFilter` removes the root,
descendants, backing maps and external container references from save snapshots.

`PartyWarpService` publishes the leader's local consent policy and lets members
request the fixed command through authenticated Party state. The leader claims a
request before execution, then rechecks expiry, powered state, native leadership,
consent, exact connection and context. It never executes arbitrary backend text.
Warp deadlines use each response's `Date` (including 304), conservatively accounting for precision/latency; backend claims enforce expiry and cooldowns.

`SharingOfferService` reads policy on UI/account demand with backpressure; success
does not schedule another read. Each UI/policy demand permits at most three transient
read attempts. Failed reads retain known policy and show recovery feedback instead
of hiding offers; powering failures never replay consent automatically.
Offers are not entitlement. Free Party promotion
requires explicit consent and a valid backend date; trial availability only changes
the membership action. Returning from an offer never resubmits a send or mutation.

## Focused verification
Focused tests live in [sharing](../../src/test/java/com/wwaypoints/client/sharing/),
[Hoplite](../../src/test/java/com/wwaypoints/client/hoplite/), and
[screens](../../src/test/java/com/wwaypoints/client/screen/). Start with
`BackendRequestVersionHeaderTest` and the changed responsibility's tests:
auth/stream/backpressure, credit journals, durable paging/permissions/limits,
Party rebase/dimensions/cleanup/warp or Hoplite roster/transition sequences.
Then run relevant broader checks; existing tests are not evidence of a passing run.
Use distinct authenticated accounts for sharing tests, and check both the sender
and the recipient. Do not run load or destructive tests against the hosted service.
