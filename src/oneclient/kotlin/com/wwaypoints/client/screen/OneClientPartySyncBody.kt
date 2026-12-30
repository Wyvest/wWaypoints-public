package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wwaypoints.client.hoplite.HoplitePartyIntegration
import com.wwaypoints.client.sharing.PartySyncService
import org.polyfrost.design.ui.components.Badge
import org.polyfrost.design.ui.components.BadgeTone
import org.polyfrost.design.ui.components.CardBorder
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Divider
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.components.TooltipBox
import org.polyfrost.design.ui.components.cardSurface
import org.polyfrost.design.ui.theme.PolyTheme

// Layout of the native Manage Party Folder window, top to bottom as classic: description,
// membership offer, invite card (+ available players), Members heading, leader row, member rows,
// notice + Warp, then Done and Disband/Leave.

@Composable
internal fun ColumnScope.PartySyncBody(w: OneClientPartySyncWindow) {
    if (w.blocked) {
        PartySharingBlockedBody(w, "Invite", PARTY_BLOCKED)
        return
    }
    val theme = PolyTheme.current
    val spacing = theme.spacing
    if (!w.manages) {
        // Classic: no party on this network (or none at all). Signed-out accounts see their status.
        Box(Modifier.fillMaxWidth().weight(1f)) {
            if (!w.signedIn) Text(w.account.message() ?: "", color = theme.mutedText, maxLines = 4, legacyFormatting = false)
        }
        if (w.signedIn) Text("Party Folders are generated automatically by Hoplite Party Management.", color = theme.mutedText, maxLines = 2, legacyFormatting = false)
        Row(Modifier.fillMaxWidth()) { Box(Modifier.weight(1f)); TextButton("Close", w::close) }
        return
    }
    if (!w.signedIn) {
        Text(w.account.message() ?: "", color = theme.mutedText, maxLines = 4, legacyFormatting = false)
        TextButton("Open Sharing Settings", w::close, fillWidth = true)
        Box(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth()) { Box(Modifier.weight(1f)); TextButton("Close", w::close) }
        return
    }
    val party = w.displayedParty
    Text(manageDescription(party), color = theme.mutedText, maxLines = 2, overflow = TextOverflow.Ellipsis, legacyFormatting = false)
    if (w.membershipVisible) MembershipCard(w)
    val showInvite = w.canInvite()
    if (showInvite) InviteCard(w)
    if (showInvite && w.availableExpanded) AvailablePlayers(w)
    val pending = w.people.count { it.pending() }
    val members = w.people.count { !it.pending() } + 1
    Text(
        "Members ($members)" + if (pending > 0) "  ·  $pending pending" else "",
        color = theme.textColor, legacyFormatting = false,
    )
    val members0 = HoplitePartyIntegration.partyMembers()
    val local = w.account.minecraftUsername()
    PeopleRow(
        w, PartyPeopleRoster.displayName(party.owner(), members0),
        if (local != null && local.equals(party.owner(), ignoreCase = true)) "Leader (You)" else "Leader",
        owner = true, pending = false, controls = false, connected = party.ownerConnected(), paid = party.ownerPaid(),
        wwaypointsUser = party.ownerWwaypointsUser(), rawName = party.owner(),
    ) {}
    Box(Modifier.fillMaxWidth().weight(1f)) {
        if (w.people.isEmpty()) {
            Text("No members or invitations yet", Modifier.padding(start = spacing.m, top = spacing.s), color = theme.mutedText, legacyFormatting = false)
        } else {
            val state = rememberLazyListState()
            ScrollContainer(state, Modifier.fillMaxSize()) {
                LazyColumn(state = state, verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    items(w.people) { person -> MemberRow(w, person, members0) }
                }
            }
        }
    }
    Divider()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.m)) {
        val notice = w.notice
        val error = notice.startsWith("Could") || notice.contains("required")
        Text(
            notice, Modifier.weight(1f), color = if (error) theme.error else theme.mutedText,
            maxLines = 2, overflow = TextOverflow.Ellipsis, legacyFormatting = false,
        )
        TooltipBox(w.warpReason.ifEmpty { "Warp party to leader's lobby." }) {
            TextButton("Warp", "lightning-01", w::requestWarp, enabled = w.warpReason.isEmpty())
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        TextButton("Done", w::close)
        Box(Modifier.weight(1f))
        TextButton(
            if (party.owned()) "Disband Party" else "Leave Party", "trash", w::confirmExit,
            style = ControlStyle.Danger, enabled = !w.loading,
        )
    }
    PartyConfirmDialog(w.confirm) { w.confirm = null }
}

@Composable
private fun MembershipCard(w: OneClientPartySyncWindow) {
    val theme = PolyTheme.current
    val spacing = theme.spacing
    Column(
        Modifier.fillMaxWidth().cardSurface(hoverGlow = false, border = CardBorder.Solid).padding(spacing.m),
        verticalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        Text("Party sync is not powered", color = theme.textColor, legacyFormatting = false)
        Text("One paid member powers live waypoints for everyone.", color = theme.mutedText, legacyFormatting = false)
        TextButton(
            w.membershipAction, "lightning-01", w::openMembershipOffer, Modifier.padding(top = spacing.xs),
            style = ControlStyle.Primary, fillWidth = true,
        )
    }
}

@Composable
private fun InviteCard(w: OneClientPartySyncWindow) {
    val theme = PolyTheme.current
    val spacing = theme.spacing
    val heading: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.l)) {
            Icon("upload", null, Modifier.size(16.dp), tint = theme.textColor)
            Column {
                Text("Invite Player", color = theme.textColor, legacyFormatting = false)
                Text("Invite by username.", color = theme.mutedText, legacyFormatting = false)
            }
        }
    }
    val controls: @Composable (Modifier) -> Unit = { fieldModifier ->
        TextField(
            w.inviteValue, { w.inviteValue = it }, fieldModifier,
            placeholder = "Enter Minecraft username…", label = "Minecraft username", maxLength = 16,
            onSubmit = { w.inviteTyped() },
        )
        TextButton(
            if (w.loading) "Inviting…" else "Invite", "upload", w::inviteTyped,
            style = ControlStyle.Primary, enabled = w.canSubmitInvite,
        )
        IconButton(
            if (w.availableExpanded) "down" else "right-arrow", "Available players", w::toggleAvailable,
            enabled = !w.loading,
        )
    }
    Column(
        Modifier.fillMaxWidth().cardSurface(hoverGlow = false, border = CardBorder.Solid).padding(spacing.m),
        verticalArrangement = Arrangement.spacedBy(spacing.m),
    ) {
        if (w.compact) {
            heading()
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.m)) {
                controls(Modifier.weight(1f))
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.m)) {
                Box(Modifier.weight(1f)) { heading() }
                controls(Modifier.width(190.dp))
            }
        }
    }
}

@Composable
private fun AvailablePlayers(w: OneClientPartySyncWindow) {
    val theme = PolyTheme.current
    val spacing = theme.spacing
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
        Text(if (w.discoveringVisible) "Available players · Loading…" else "Available players", color = theme.mutedText, legacyFormatting = false)
        if (w.available.isEmpty()) {
            if (!w.discoveringVisible) Text(
                if (w.playerLoadFailed) "Player suggestions unavailable." else "No other players are available here.",
                Modifier.padding(start = spacing.m), color = theme.mutedText, legacyFormatting = false,
            )
        } else {
            val state = rememberLazyListState()
            // Classic shows at most two rows at a time and scrolls the rest.
            ScrollContainer(state, Modifier.fillMaxWidth().heightIn(max = 92.dp)) {
                LazyColumn(state = state, verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                    items(w.available) { username ->
                        Row(
                            Modifier.fillMaxWidth().cardSurface(hoverGlow = false, border = CardBorder.Solid)
                                .padding(horizontal = spacing.m, vertical = spacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.m),
                        ) {
                            PartyPlayerFace(username, null)
                            FitText(username, Modifier.weight(1f))
                            TextButton(
                                "Invite", "upload", { w.invite(username) }, size = ControlSize.Compact,
                                style = ControlStyle.Primary, enabled = !w.loading,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MemberRow(w: OneClientPartySyncWindow, person: PartyPeopleRoster.Person, hopliteMembers: List<String>) {
    val owned = w.displayedParty.owned()
    PeopleRow(
        w, PartyPeopleRoster.displayName(person.username(), hopliteMembers), if (person.pending()) "Invited" else "Member",
        owner = false, pending = person.pending(), controls = owned, connected = person.connected(), paid = person.paid(),
        wwaypointsUser = person.wwaypointsUser(), rawName = person.username(),
    ) {
        if (!owned) return@PeopleRow
        if (FolderMemberControls.transferVisible(true, owned, false, person.pending(), HoplitePartyIntegration.managesLinkedParty())) {
            TextButton("Transfer", { w.confirmMember(PartyMemberAction.TRANSFER, person) }, size = ControlSize.Compact, enabled = !w.loading)
        }
        TextButton(
            if (person.pending()) "Cancel Invite" else "Remove", "trash",
            { w.confirmMember(if (person.pending()) PartyMemberAction.CANCEL_INVITE else PartyMemberAction.REMOVE, person) },
            size = ControlSize.Compact, style = ControlStyle.Danger, enabled = !w.loading,
        )
    }
}

/** Classic `SharingPeopleRow` for a party: face with presence tooltip, name, role, bolt and offline status. */
@Composable
private fun PeopleRow(
    w: OneClientPartySyncWindow, name: String, role: String, owner: Boolean, pending: Boolean, controls: Boolean,
    connected: Boolean, paid: Boolean, wwaypointsUser: Boolean, rawName: String,
    actions: @Composable () -> Unit,
) {
    val theme = PolyTheme.current
    val spacing = theme.spacing
    val roleColor = if (paid) theme.warning else theme.mutedText
    val offline = PartyMemberPresence.offlineLabel(PartyMemberPresence.visibleOfflineUntil(rawName, connected), w.now)
    Row(
        Modifier.fillMaxWidth().cardSurface(
            hoverGlow = false, border = CardBorder.Solid,
            borderColor = if (pending) theme.warning.copy(alpha = 0.5f) else null,
        ).padding(horizontal = spacing.m, vertical = spacing.s),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.m),
    ) {
        // Like classic, the face follows the shown (real) name, not a server nickname in the roster.
        TooltipBox({ PresenceTooltip(wwaypointsUser, connected, paid) }) { PartyPlayerFace(name, null) }
        Column(Modifier.weight(1f)) {
            FitText(name)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                if (paid && !pending && !owner) Icon("lightning-01", null, Modifier.size(12.dp), tint = theme.warning)
                if (owner) Icon("star-filled", null, Modifier.size(12.dp), tint = roleColor)
                Text(role, color = roleColor, maxLines = 1, legacyFormatting = false)
                if (offline.isNotBlank()) FitText("· $offline", color = roleColor)
            }
        }
        if (pending && !controls) Badge("Pending", tone = BadgeTone.Warning)
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.s), verticalAlignment = Alignment.CenterVertically) { actions() }
    }
}

/** Classic `PartyMemberPresence.tooltip` lines in theme colours. */
@Composable
private fun PresenceTooltip(wwaypointsUser: Boolean, connected: Boolean, paid: Boolean) {
    val theme = PolyTheme.current
    Column {
        if (!wwaypointsUser || !connected) {
            Text("wWaypoints not connected", color = theme.mutedText, legacyFormatting = false)
        } else {
            Text("wWaypoints Connected", color = theme.success, legacyFormatting = false)
            Text(if (paid) "Patreon Active" else "Free User", color = if (paid) theme.warning else theme.mutedText, legacyFormatting = false)
        }
    }
}

private fun manageDescription(current: PartySyncService.Info): String {
    if (!current.present()) return "This party is no longer available."
    if (!current.active()) return when (current.status()) {
        "host_offline" -> "Host offline. The party expires in " + maxOf(0L, (current.graceSeconds() + 59L) / 60L) + " minutes."
        "access_paused" -> "Hoplite roster ready. Live sync is optional."
        else -> "The party is active, but its waypoints stay hidden until you join its network."
    }
    val leader = "Leader: " + PartyPeopleRoster.displayName(current.owner(), HoplitePartyIntegration.partyMembers())
    return if (current.owned()) "$leader / Manage party access." else "$leader / Party waypoints sync across this server network."
}
