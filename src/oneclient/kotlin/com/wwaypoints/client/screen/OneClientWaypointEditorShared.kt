package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import org.polyfrost.design.ui.components.Confirm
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
    val spacing = PolyTheme.current.spacing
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
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.m)) {
            val presence = if (party) PartyMemberPresence.tooltip(person.wwaypointsUser(), person.connected() == true, person.paid())
                .joinToString("\n") { it.string } else null
            LockTip(presence) { Icon("profiles", null, tint = PolyTheme.current.textColorSecondary) }
            Column(Modifier.weight(1f)) {
                Text(name, style = PolyTheme.typography.bodyMedium, maxLines = 1)
                val offline = PartyMemberPresence.offlineLabel(person.offlineUntilMs(), System.currentTimeMillis())
                if (!offline.isNullOrEmpty()) Muted(offline)
            }
            val key = person.username().lowercase(Locale.ROOT)
            if (FolderMemberControls.roleEditable(party, owned, person.owner(), person.pending())) {
                Select(
                    state.roles[key] ?: person.role(), listOf("Viewer", "Editor"),
                    { role -> changeRole(e, state, folder, person, role) },
                    Modifier.width(110.dp), enabled = !state.busy && !blocked,
                )
            } else {
                Badge(person.role())
            }
            if (FolderMemberControls.transferVisible(party, owned, person.owner(), person.pending(), HoplitePartyIntegration.managesLinkedParty())) {
                LockTip(if (blocked) SharingAvailability.hint() else null) {
                    TextButton("Transfer", { transfer(e, state, folder, person) }, enabled = !state.busy && !blocked)
                }
            }
            if (owned && !person.owner()) {
                LockTip(if (blocked) SharingAvailability.hint() else null) {
                    TextButton(if (person.pending()) "Cancel" else "Remove", { remove(e, state, folder, person) },
                        style = ControlStyle.Danger, enabled = !state.busy && !blocked)
                }
            }
        }
    }
}

private class MemberState {
    var busy by mutableStateOf(false)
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
    Confirm.ask(
        (if (person.pending()) "Cancel invitation for " else "Remove ") + "$username?",
        if (person.pending()) "This invitation will no longer be usable." else "This player will lose access to the shared waypoints.",
        if (person.pending()) "Cancel Invitation" else "Remove",
        {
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
