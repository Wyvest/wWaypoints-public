package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wwaypoints.client.Waypoint
import com.wwaypoints.client.hoplite.HoplitePartyIntegration
import com.wwaypoints.client.sharing.PartySyncService
import com.wwaypoints.client.sharing.PartyWarpService
import com.wwaypoints.client.sharing.SharedFolderItemLimits
import com.wwaypoints.client.sharing.SharedFolderModeService
import com.wwaypoints.client.sharing.SharingAvailability
import com.wwaypoints.client.sharing.SharingEditAttribution
import com.wwaypoints.client.sharing.WaypointSharingService
import net.minecraft.client.Minecraft
import org.polyfrost.design.ui.components.Badge
import org.polyfrost.design.ui.components.BadgeTone
import org.polyfrost.design.ui.components.ConfirmDialog
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.Select
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.Toasts
import org.polyfrost.design.ui.theme.PolyTheme
import java.util.Locale

// Shared and party folders: the membership prompt, Advanced (shortcut), Members with their
// inline controls, and the party Warp action. Membership writes stay in the sharing services.

internal object OneClientEditorSharing {
    /** The last editor of a shared item, as the classic attribution face shows it. */
    fun attribution(e: OneClientEditorEngine): SharingEditAttribution.Attribution? {
        val selected = e.selected ?: return null
        if (e.multiSelectedIds.size > 1) return null
        val id = selected.id
        val folder = WaypointSharingService.get().containingSharedFolderFor(selected)
        val durableMember = folder != null && id != folder.localFolderId()
        val party = PartySyncService.get().snapshot()
        val partyMember = party.present() && id != party.localFolderId() && PartySyncService.get().transientWaypointIds().contains(id)
        return if (durableMember || partyMember) SharingEditAttribution.get(id) else null
    }

    /** The classic Send/Invite tooltip for non-party shared folders. */
    fun shareTooltip(e: OneClientEditorEngine): String? {
        val editor = e.sharedFolderEditor ?: return null
        if (!editor.active() || party(e.selected)) return null
        return SharedFolderItemLimits.HELP
    }

    fun party(folder: Waypoint?): Boolean = SharedFolderModeService.mode(folder) == SharedFolderModeService.Mode.PARTY

    /** Folders with a Warp request in flight, like the classic per-folder PartyWarpAction. */
    private val warpPending = mutableStateMapOf<String, Boolean>()

    fun warpDisabledReason(folderId: String?): String = when {
        SharingAvailability.blocked() -> SharingAvailability.hint()
        folderId != null && warpPending[folderId] == true -> "Requesting party warp…"
        else -> PartyWarpService.get().disabledReason()
    }

    fun requestWarp(folderId: String) {
        if (warpDisabledReason(folderId).isNotEmpty()) return
        warpPending[folderId] = true
        PartyWarpService.get().request { result ->
            Minecraft.getInstance().execute {
                warpPending.remove(folderId)
                Toasts.show(if (result.successful()) result.value() else result.error())
                OneClientPages.changed()
            }
        }
    }
}

/** The party Warp button, placed before Invite in the footer of a party folder. */
@Composable
internal fun WarpButton(e: OneClientEditorEngine) {
    // Engine and sharing state are plain Java; re-read them whenever the editor reports a change.
    live { }
    val editor = e.sharedFolderEditor ?: return
    if (!editor.active() || !OneClientEditorSharing.party(e.selected)) return
    val folderId = e.selected?.id ?: return
    val reason = OneClientEditorSharing.warpDisabledReason(folderId)
    LockTip(reason.ifEmpty { "Warp party to leader's lobby." }) {
        TextButton("Warp", "lightning-01", { OneClientEditorSharing.requestWarp(folderId) }, enabled = reason.isEmpty())
    }
}

@Composable
internal fun SharedFolderSections(e: OneClientEditorEngine) {
    // Engine and sharing state are plain Java; re-read them whenever the editor reports a change.
    live { }
    val folder = e.selected ?: return
    val party = OneClientEditorSharing.party(folder)
    if (party && PartyMembershipPrompt.visible()) {
        EditorCard {
            Text("Party sync is not powered", style = PolyTheme.typography.titleSmall)
            Muted("One paid member powers live waypoints for everyone.")
            TextButton(PartyMembershipPrompt.actionLabel(), "lightning-01", {
                OneClientEditor.act { if (PartyMembershipPrompt.visible()) MembershipOfferScreen.openParty(it) }
            }, Modifier.fillMaxWidth(), style = ControlStyle.Primary, fillWidth = true)
        }
    }
    if (!party && e.shown(e.folderKeybindRow)) {
        EditorCard(title = "Advanced") { FolderShortcut(e) }
    }
    EditorCard(title = "Members") { Members(e, folder, party) }
}

/** One row per member with the classic inline role, Transfer and Remove/Cancel controls. */
@Composable
private fun Members(e: OneClientEditorEngine, folder: Waypoint, party: Boolean) {
    live { }
    val theme = PolyTheme.current
    val spacing = theme.spacing
    val people = FolderPeoplePreview.rows(folder)
    if (people.isEmpty()) {
        Muted("No members yet. Use Invite to add players.")
        return
    }
    val state = remember(folder.id) { MemberState() }
    val shared = WaypointSharingService.get().sharedFolderFor(folder)
    val owned = if (party) PartySyncService.get().snapshot().owned() else shared != null && shared.owned()
    val blocked = SharingAvailability.blocked()
    for (person in people) {
        val name = if (party) PartyPeopleRoster.displayName(person.username(), HoplitePartyIntegration.partyMembers()) else person.username()
        val key = person.username().lowercase(Locale.ROOT)
        val roleEditable = FolderMemberControls.roleEditable(party, owned, person.owner(), person.pending())
        val transferVisible = FolderMemberControls.transferVisible(party, owned, person.owner(), person.pending(),
            HoplitePartyIntegration.managesLinkedParty())
        val removable = owned && !person.owner()
        val rowModifier = if (person.pending()) Modifier.fillMaxWidth().pendingOutline(theme.shapes.small, spacing.xs) else Modifier.fillMaxWidth()
        Row(rowModifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.m)) {
            val presence = if (party) PartyMemberPresence.tooltip(person.wwaypointsUser(), person.connected() == true, person.paid())
                .joinToString("\n") { it.string } else null
            LockTip(presence) { SharePlayerFaceImage(person.username()) }
            Column(Modifier.weight(1f)) {
                Text(name, style = PolyTheme.typography.bodyMedium, maxLines = 1)
                MemberRole(person, party)
            }
            // Classic marks pending rows that have no controls with an amber Pending badge.
            if (person.pending() && !roleEditable && !transferVisible && !removable) Badge("Pending", tone = BadgeTone.Warning)
            if (roleEditable) {
                Select(
                    state.roles[key] ?: person.role(), listOf("Viewer", "Editor"),
                    { role -> changeRole(e, state, folder, person, role) },
                    Modifier.width(110.dp), enabled = !state.busy && !blocked,
                )
            }
            if (transferVisible) {
                LockTip(if (blocked) SharingAvailability.hint() else null) {
                    TextButton("Transfer", { transfer(e, state, folder, person) }, enabled = !state.busy && !blocked)
                }
            }
            if (removable) {
                LockTip(if (blocked) SharingAvailability.hint() else null) {
                    TextButton(if (person.pending()) "Cancel" else "Remove", { remove(e, state, folder, person) },
                        style = ControlStyle.Danger, enabled = !state.busy && !blocked)
                }
            }
        }
    }
    state.confirm?.let { person -> RemoveConfirm(e, state, folder, person) }
}

/**
 * The classic role line under the name: the paid party bolt, the role icon and the role in the
 * classic presence colour, then the inline offline status.
 */
@Composable
private fun MemberRole(person: FolderPeoplePreview.Row, party: Boolean) {
    val theme = PolyTheme.current
    // SharingPeopleRow.roleColor: gold for a paying party member or paying owner, muted otherwise.
    val gold = person.paid() && (person.connected() != null || person.owner())
    val color = if (gold) theme.warning else theme.mutedText
    val role = person.role()
    val icon = when {
        role.startsWith("Owner") || role.startsWith("Leader") -> "star-filled"
        role == "Editor" -> "paintbrush"
        role == "Viewer" -> "eye"
        else -> null
    }
    val offline = PartyMemberPresence.offlineLabel(person.offlineUntilMs(), System.currentTimeMillis())
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(theme.spacing.xs)) {
        if (party && person.paid() && !person.pending() && !person.owner()) {
            Icon("lightning-01", null, Modifier.size(12.dp), tint = theme.warning)
        }
        if (icon != null) Icon(icon, null, Modifier.size(12.dp), tint = color)
        Text(role, color = color, maxLines = 1)
        if (!offline.isNullOrEmpty()) {
            Text(" · $offline", color = if (person.paid()) theme.warning else theme.mutedText, maxLines = 1)
        }
    }
}

/**
 * Classic's faint amber pending-invitation outline, drawn just outside the row so it keeps its
 * alignment. The small vertical outset leaves a gap between two pending rows in a row.
 */
private fun Modifier.pendingOutline(shape: Shape, outsetX: Dp, outsetY: Dp = 2.dp): Modifier = drawBehind {
    val x = outsetX.toPx()
    val y = outsetY.toPx()
    val outline = shape.createOutline(Size(size.width + 2 * x, size.height + 2 * y), layoutDirection, this)
    translate(-x, -y) { drawOutline(outline, PENDING_OUTLINE, style = Stroke(1.dp.toPx())) }
}

private val PENDING_OUTLINE = Color(SharingPeopleRow.PENDING_OUTLINE)

private class MemberState {
    var busy by mutableStateOf(false)
    var confirm by mutableStateOf<FolderPeoplePreview.Row?>(null)
    val roles = mutableStateMapOf<String, String>()
}

private fun stillSelected(e: OneClientEditorEngine, folder: Waypoint): Boolean =
    FolderMemberControls.selectionUnchanged(folder.id, e.selected?.id)

private fun changeRole(e: OneClientEditorEngine, state: MemberState, folder: Waypoint, person: FolderPeoplePreview.Row, role: String) {
    if (SharingAvailability.blocked() || state.busy || (role != "Viewer" && role != "Editor")) return
    val shared = WaypointSharingService.get().sharedFolderFor(folder)
    if (!FolderMemberControls.roleEditable(OneClientEditorSharing.party(folder), shared != null && shared.owned(), person.owner(), person.pending())) return
    val key = person.username().lowercase(Locale.ROOT)
    state.roles[key] = role
    state.busy = true
    WaypointSharingService.get().setFolderPermission(shared, person.username(), role == "Editor") { result ->
        Minecraft.getInstance().execute {
            state.roles.remove(key)
            done(e, state, folder, result)
        }
    }
}

private fun transfer(e: OneClientEditorEngine, state: MemberState, folder: Waypoint, person: FolderPeoplePreview.Row) {
    if (SharingAvailability.blocked() || state.busy || person.owner() || person.pending() || !OneClientEditorSharing.party(folder)) return
    if (!stillSelected(e, folder)) return
    state.busy = true
    PartySyncService.get().transferOwnership(person.username()) { result -> Minecraft.getInstance().execute { done(e, state, folder, result) } }
}

private fun remove(e: OneClientEditorEngine, state: MemberState, folder: Waypoint, person: FolderPeoplePreview.Row) {
    if (SharingAvailability.blocked() || state.busy) return
    val username = person.username()
    val party = OneClientEditorSharing.party(folder)
    val finish = { result: WaypointSharingService.Result<String> -> Minecraft.getInstance().execute { done(e, state, folder, result) } }
    if (party && !person.pending()) {
        if (!stillSelected(e, folder)) return
        state.busy = true
        PartySyncService.get().removeMember(username, finish)
        return
    }
    state.confirm = person
}

/** Classic StyledConfirmPopupScreen for Remove and Cancel Invitation, with its Back button. */
@Composable
private fun RemoveConfirm(e: OneClientEditorEngine, state: MemberState, folder: Waypoint, person: FolderPeoplePreview.Row) {
    val username = person.username()
    val party = OneClientEditorSharing.party(folder)
    val finish = { result: WaypointSharingService.Result<String> -> Minecraft.getInstance().execute { done(e, state, folder, result) } }
    ConfirmDialog(
        (if (person.pending()) "Cancel invitation for " else "Remove ") + "$username?",
        if (person.pending()) "This invitation will no longer be usable." else "This player will lose access to the shared waypoints.",
        if (person.pending()) "Cancel Invitation" else "Remove",
        {
            state.confirm = null
            if (!SharingAvailability.blocked() && stillSelected(e, folder)) {
                state.busy = true
                val sharing = WaypointSharingService.get()
                when {
                    person.pending() && person.invitation() != null -> sharing.cancelInvitation(person.invitation(), finish)
                    party -> PartySyncService.get().removeMember(username, finish)
                    else -> sharing.removeMember(sharing.sharedFolderFor(folder), username, finish)
                }
            }
        },
        { state.confirm = null },
        dismissLabel = "Back", danger = true,
    )
}

private fun done(e: OneClientEditorEngine, state: MemberState, folder: Waypoint, result: WaypointSharingService.Result<String>) {
    state.busy = false
    Toasts.show(if (result.successful()) result.value() else result.error())
    val shared = WaypointSharingService.get().sharedFolderFor(folder)
    if (shared != null) WaypointSharingService.get().loadFolderPeople(shared) { e.requestRefresh() }
    e.requestRefresh()
    e.updateActionButtons()
    OneClientPages.changed()
}
