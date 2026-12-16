package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.polyfrost.design.ui.components.Badge
import org.polyfrost.design.ui.components.BadgeTone
import org.polyfrost.design.ui.components.CardBorder
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Divider
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.Select
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.components.cardSurface
import org.polyfrost.design.ui.theme.PolyTheme
import java.util.Locale

// Shared-folder management of the native share window (classic WaypointShareScreen MANAGE mode):
// the owner's invite card with available-player suggestions, the people roster with permission
// and remove/cancel controls, the status line and Done / Stop Sharing. Owned by the share port.

private val PERMISSIONS = listOf("Viewer", "Editor")

@Composable
internal fun ColumnScope.ShareManageBody(c: ShareController, close: () -> Unit) {
    val theme = PolyTheme.current
    val spacing = theme.spacing
    val owned = c.owned
    val description = if (owned) {
        if (c.owner.isBlank()) "Manage access to this folder." else "Owner: ${c.owner} / Manage folder access."
    } else "This folder is synchronized. Only its owner can invite players or stop sharing."
    Text(description, color = theme.mutedText, maxLines = 2, legacyFormatting = false)
    if (owned) {
        InviteCard(c)
        if (c.availablePlayersExpanded) AvailablePlayers(c)
    }
    val pending = c.people.count { it.pending() }
    Text("People (${c.members.size + 1})" + if (pending > 0) "  ·  $pending pending" else "")
    PersonRow(
        if (c.owner.isBlank()) "Loading owner..." else c.owner, if (owned) "Owner (You)" else "Owner", "star",
        theme.warning, pending = false, badge = false,
    ) {}
    Box(Modifier.fillMaxWidth().weight(1f)) {
        if (c.people.isEmpty()) {
            Text(if (c.loading) "Loading people..." else "No members or invitations yet",
                Modifier.padding(spacing.m), color = theme.mutedText)
        } else {
            val state = rememberLazyListState()
            ScrollContainer(state, Modifier.fillMaxSize()) {
                LazyColumn(state = state, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(c.people, key = { it.username().lowercase(Locale.ROOT) }) { person -> MemberRow(c, person, owned) }
                }
            }
        }
    }
    Divider()
    ShareNotice(c.notice)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        TextButton("Done", close, Modifier.width(96.dp))
        Box(Modifier.weight(1f))
        if (owned) {
            SharingGatedButton("Stop Sharing", { c.confirmStop = true }, !c.loading, icon = "x-circle",
                style = ControlStyle.Danger, modifier = Modifier.width(146.dp))
        }
    }
}

/** "Invite Player": username field, Invite and the available-players disclosure. */
@Composable
private fun InviteCard(c: ShareController) {
    val theme = PolyTheme.current
    val spacing = theme.spacing
    val focus = remember { FocusRequester() }
    // Classic keeps the field focused after a failed invite so the name can be corrected.
    LaunchedEffect(c.loading) { if (!c.loading && c.inviteUsername.isNotEmpty()) runCatching { focus.requestFocus() } }
    Row(
        Modifier.fillMaxWidth().height(56.dp).cardSurface(hoverGlow = false, border = CardBorder.Solid).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.m),
    ) {
        Icon("upload", null, Modifier.size(18.dp), tint = theme.textColor)
        Column(Modifier.weight(1f)) {
            Text("Invite Player", maxLines = 1)
            Text("Invite by username.", color = theme.mutedText, maxLines = 1, style = PolyTheme.typography.small)
        }
        TextField(
            c.inviteUsername, { c.inviteUsername = it }, Modifier.width(190.dp),
            placeholder = "Enter Minecraft username…", maxLength = 16, focusRequester = focus,
            onSubmit = { if (c.canSubmitInlineInvite) c.inviteTyped() },
        )
        SharingGatedButton(if (c.loading) "Inviting…" else "Invite", c::inviteTyped, c.canSubmitInlineInvite,
            icon = "upload", style = ControlStyle.Primary)
        IconButton(
            if (c.availablePlayersExpanded) "down" else "right-arrow", "Available players", c::toggleAvailablePlayers,
            enabled = !c.loading,
        )
    }
}

/** Classic AvailablePlayerInviteList: up to two visible rows, scrolling beyond. */
@Composable
private fun AvailablePlayers(c: ShareController) {
    val theme = PolyTheme.current
    val loading = c.discovering && !c.backgroundRefresh
    Text(if (loading) "Available players · Loading…" else "Available players", color = theme.mutedText)
    val players = c.availableInvites
    if (players.isEmpty()) {
        if (!loading) {
            Text(if (c.playerLoadFailed) "Player suggestions unavailable." else "No other players are available here.",
                Modifier.padding(start = 8.dp).height(34.dp), color = theme.mutedText)
        }
        return
    }
    val rows = minOf(2, players.size)
    val state = rememberLazyListState()
    ScrollContainer(state, Modifier.fillMaxWidth().height((rows * 38 - 4).dp)) {
        LazyColumn(state = state, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(players, key = { it.lowercase(Locale.ROOT) }) { username ->
                Row(
                    Modifier.fillMaxWidth().height(34.dp).cardSurface(hoverGlow = false, border = CardBorder.Solid)
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    SharePlayerFaceImage(username)
                    Text(username, Modifier.weight(1f), maxLines = 1, legacyFormatting = false)
                    SharingGatedButton("Invite", { c.invite(username) }, !c.loading, icon = "upload", style = ControlStyle.Primary)
                }
            }
        }
    }
}

@Composable
private fun MemberRow(c: ShareController, person: SharedFolderPeopleRoster.Person, owned: Boolean) {
    val theme = PolyTheme.current
    val username = person.username()
    val canEdit = c.memberCanEdit(username)
    val role = when {
        person.pending() -> "Invitation pending"
        owned -> ""
        canEdit -> "Editor"
        else -> "Viewer"
    }
    val icon = when (role) { "Editor" -> "paintbrush"; "Viewer" -> "eye"; else -> null }
    PersonRow(username, role, icon, theme.mutedText, person.pending(), badge = person.pending() && !owned) {
        if (!owned) return@PersonRow
        if (!person.pending()) {
            Select(
                if (canEdit) "Editor" else "Viewer", PERMISSIONS, { c.setFolderPermission(username, it == "Editor") },
                Modifier.width(98.dp), enabled = !c.loading, size = ControlSize.Compact,
            )
        }
        SharingGatedButton(
            if (person.pending()) "Cancel Invite" else "Remove",
            { if (person.pending()) c.cancelInvite(person) else c.confirmRemove = username },
            !c.loading, icon = "trash", style = ControlStyle.Danger,
        )
    }
}

/** Classic SharingPeopleRow: face, name, role line, pending accent and the row's controls. */
@Composable
private fun PersonRow(
    username: String,
    role: String,
    roleIcon: String?,
    roleColor: Color,
    pending: Boolean,
    badge: Boolean,
    height: Dp = 48.dp,
    controls: @Composable () -> Unit,
) {
    val theme = PolyTheme.current
    Row(
        Modifier.fillMaxWidth().height(height)
            .cardSurface(hoverGlow = false, border = CardBorder.Solid, borderColor = if (pending) theme.warning.copy(alpha = 0.5f) else null)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SharePlayerFaceImage(username)
        Column(Modifier.weight(1f)) {
            Text(username, maxLines = 1, legacyFormatting = false)
            if (role.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (roleIcon != null) Icon(roleIcon, null, Modifier.size(14.dp), tint = roleColor)
                    Text(role, color = roleColor, maxLines = 1, style = PolyTheme.typography.small, legacyFormatting = false)
                }
            }
        }
        if (badge) Badge("Pending", tone = BadgeTone.Warning)
        controls()
    }
}
