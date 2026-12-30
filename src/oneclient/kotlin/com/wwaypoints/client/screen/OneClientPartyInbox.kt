package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import com.wwaypoints.client.sharing.SharingAvailability
import com.wwaypoints.client.sharing.WaypointSharingService
import com.wwaypoints.client.sharing.WaypointSharingService.Invitation
import com.wwaypoints.client.sharing.WaypointSharingService.InvitationType
import net.minecraft.client.gui.screens.Screen
import org.polyfrost.design.ui.components.Badge
import org.polyfrost.design.ui.components.CardBorder
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.cardSurface
import org.polyfrost.design.ui.theme.PolyTheme

// Native "Sharing Requests" window (classic SharingInvitationInboxScreen): incoming invitations
// with Decline/Accept, outgoing requests with Cancel, live expiry countdowns.

private const val INBOX_BLOCKED = "Sharing requests cannot be accepted, declined or cancelled while sharing is disabled."

internal class OneClientPartyInboxWindow(previousScreen: Screen?, private val dimensionKey: String) :
    OneClientPartyWindow("Sharing Requests", previousScreen, "bell") {
    private val sharing = WaypointSharingService.get()
    private val inbox = SharingInboxItems()
    private var items by mutableStateOf(load())
    private var status by mutableStateOf("")

    /** Classic order: incoming first, then outgoing, otherwise as the service lists them. */
    private fun load(): List<Invitation> {
        inbox.update(sharing.invitations(dimensionKey))
        return inbox.items()
    }

    private fun reload() { items = load() }

    override fun classicSize(layoutWidth: Int, layoutHeight: Int): Pair<Int, Int> {
        val frame = partyModalFrame()
        val w = frame.panelWidth(440)
        val h = if (blocked) frame.blockedPanelHeight(w, 10, INBOX_BLOCKED) else frame.panelHeight(338, 260)
        return frame.units(w, h)
    }

    @Composable
    override fun subtitle(): String? = if (blocked) null else status.ifBlank { "Incoming invitations and outgoing requests" }

    @Composable
    override fun RowScope.HeaderActions() {
        if (!blocked && items.isNotEmpty()) Badge(if (items.size > 99) "99+" else items.size.toString())
    }

    override fun onTick() {
        if (SharingAvailability.outdated()) return
        if (inbox.update(sharing.invitations(dimensionKey))) items = inbox.items()
    }

    private fun respond(invitation: Invitation, accept: Boolean) {
        if (SharingAvailability.blocked()) return
        status = if (accept) "Accepting..." else "Declining..."
        sharing.respondToInvitation(invitation, accept) { result ->
            partyOnClient { status = if (result.successful()) result.value() else result.error(); reload() }
        }
    }

    private fun cancel(invitation: Invitation) {
        if (SharingAvailability.blocked()) return
        status = "Cancelling..."
        sharing.cancelInvitation(invitation) { result ->
            partyOnClient { status = if (result.successful()) result.value() else result.error(); reload() }
        }
    }

    @Composable
    override fun ColumnScope.Body() {
        if (blocked) {
            PartySharingBlockedBody(this@OneClientPartyInboxWindow, null, INBOX_BLOCKED)
            return
        }
        val spacing = PolyTheme.current.spacing
        Box(Modifier.fillMaxWidth().weight(1f)) {
            if (items.isEmpty()) {
                Text(
                    "No pending sharing requests", Modifier.align(Alignment.TopCenter).padding(top = 42.dp),
                    color = PolyTheme.current.mutedText, legacyFormatting = false,
                )
            } else {
                val state = rememberLazyListState()
                ScrollContainer(state, Modifier.fillMaxSize()) {
                    LazyColumn(state = state, verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        items(items) { InboxRow(it) }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Box(Modifier.weight(1f))
            TextButton("Close", ::close)
        }
    }

    @Composable
    private fun InboxRow(invitation: Invitation) {
        val theme = PolyTheme.current
        val spacing = theme.spacing
        val accent = if (invitation.incoming()) theme.info else theme.success
        Row(
            Modifier.fillMaxWidth().cardSurface(hoverGlow = false, border = CardBorder.Solid)
                .drawBehind { drawRect(accent, size = Size(2.dp.toPx(), size.height)) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.padding(start = spacing.m, top = spacing.s, bottom = spacing.s).size(32.dp)
                    .cardSurface(hoverGlow = false, border = CardBorder.Solid, borderColor = accent.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center,
            ) {
                if (invitation.incoming()) PartyPlayerFace(invitation.sender(), invitation.senderUuid(), 26.dp)
                else Icon("upload", null, Modifier.size(16.dp), tint = accent)
            }
            Column(Modifier.weight(1f).padding(horizontal = spacing.m)) {
                FitText(inboxTitle(invitation))
                val countdown = if (invitation.expiresAtEpochMs() > 0L)
                    " · " + invitation.secondsRemaining(now) + "s" else ""
                FitText(inboxSummary(invitation) + countdown, muted = true)
            }
            Row(Modifier.padding(end = spacing.m), horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
                if (invitation.incoming()) {
                    TextButton("Decline", { respond(invitation, false) }, size = ControlSize.Compact)
                    TextButton("Accept", { respond(invitation, true) }, size = ControlSize.Compact, style = ControlStyle.Primary)
                } else {
                    TextButton("Cancel", { cancel(invitation) }, size = ControlSize.Compact, style = ControlStyle.Danger)
                }
            }
        }
    }
}

private fun inboxTitle(invitation: Invitation): String {
    if (!invitation.incoming()) return when (invitation.type()) {
        InvitationType.WAYPOINTS -> "You sent waypoints to " + invitation.recipient()
        InvitationType.SHARED_FOLDER -> "You invited " + invitation.recipient() + " to a shared folder"
        InvitationType.PARTY -> "You invited " + invitation.recipient() + " to a Waypoints party"
        else -> invitation.recipient()
    }
    return when (invitation.type()) {
        InvitationType.WAYPOINTS -> invitation.sender() + " sent you waypoints"
        InvitationType.SHARED_FOLDER -> invitation.sender() + " invited you to a shared folder"
        InvitationType.PARTY -> invitation.sender() + " invited you to a Waypoints party"
        else -> invitation.sender()
    }
}

private fun inboxSummary(invitation: Invitation): String {
    if (invitation.type() == InvitationType.PARTY) return "Party folder"
    val items = invitation.payload()?.getAsJsonArray("items")
    val count = items?.size() ?: 0
    var name = invitation.name()
    if (name.isNullOrBlank() && items != null && !items.isEmpty) {
        val first = items.get(0)
        if (first.isJsonObject && first.asJsonObject.has("name")) name = first.asJsonObject.get("name").asString
    }
    val contents = count.toString() + if (count == 1) " waypoint" else " waypoints"
    return if (name.isNullOrBlank()) contents else "$name · $contents"
}
