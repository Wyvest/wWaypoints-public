# Client sharing availability

This is the development 0.9.0 client contract. It does not add these handlers to
already-installed 0.8.x clients. Backend rules select exact reported release
strings; a new or unlisted release remains available. Player files/formats do not change.

## Operator states

| State | Online sharing | Client explanation |
| --- | --- | --- |
| Available | Permitted after the launch check | Normal sharing controls |
| Update required | Blocked | Update guidance and a Get update action |
| Service unavailable | Blocked | No update is available; restart Minecraft to check again. No download action. |

The owner website's Client access controls select exact releases, a state and a
private audit reason, then review/apply the change. The audit reason is not player
popup text. Restoring Available clears the selected rules; it does not affect
unselected versions. The client holds an explicit block for its current process,
so restore requires restarting Minecraft. There is no background status polling.

## Wire contract

`GET /api/v3/client/status` is unauthenticated and returns HTTP 200. Every request
still identifies its packaged release with `X-WWaypoints-Version`.

```json
{"blocked":true,"deprecated":true,"update_available":false,"reason":"service_unavailable"}
```

For update-required, `update_available` is true and `reason` is
`update_required`. Available uses both block booleans false,
`update_available:false` and `reason:null`. `deprecated` remains for compatibility.

An already-connected account receives the same fields in a `type:"deprecated"`
frame, followed by close code 4426 with the plain reason `update_required` or
`service_unavailable`. Explicit HTTP refusals use 426 and the same JSON fields.
Refusals also carry `X-WWaypoints-Block-Reason` and
`X-WWaypoints-Update-Available`; Java's failed WebSocket upgrade may expose only
headers. The client understands the plain close reason if the preceding frame is lost.

Old explicit 426/deprecated signals lacking metadata retain update-required
compatibility. An explicit false update flag/service-unavailable reason prevents
an update claim. Ordinary 429/503 responses stay transient, even with a long
Retry-After; they are not proof that a release has been cut off.

## Client behavior

`SharingLaunchGate` owns the launch latch and reason. `SharingAvailability`
provides request-free UI snapshots; its older `outdated()` name is a compatibility
alias for blocked, including the no-update case. A late success cannot reopen
the gate. Authentication, HTTP dispatch, socket sends and stale response handlers
honor the cutoff, including linked Party native actions and queued warp/preset work.

Sharing settings retain a persistent explanation. Waypoint/preset sends, Party
management, requests, folder invitations/cloud management and invitation editors
show the matching reason. Disabled controls keep vanilla hover explanations;
keyboard and already-open confirmations are guarded too. Local editing/deletion
of ordinary waypoints remains available.

Both modes clear/suppress backend notices, invitation badges, operator popups and
late notification callbacks. This is independent of notification preferences.
Local waypoint/preset files and settings are retained; a global availability
cutoff does not itself turn every hosted folder into a detached local folder.

## Verification and previews

Focused regressions include `SharingBlockReasonTest`, `SharingCutoffTest`,
`SharingLiveCutoffTest`, `SharingLaunchGateTest`, `SharingHttpTransportTest`,
`SharingAuthServiceTest` and `SharingUnavailableUiTest`. They cover reason parsing,
late callbacks, notification silence, transient outages and disabled input.

The opt-in [native review harness](../dev/settings-review/README.md#outdated-sharing-review)
captures the actual screens without changing production policy. Its
`sharing_cutoff` command accepts either wire reason; `sharing_surface` opens
bounded sharing edge-case fixtures. Restart the review client to clear the block.

`hosting_loss_preview` is a separate folder-localization popup preview. Those
drafts distinguish trial expiry, membership loss and an administrator restriction,
but production dispatch needs an authoritative hosting-loss event. A missing
folder alone must never invent a cause. Previewing the popup does not change
membership, detach a folder or send an invitation.
