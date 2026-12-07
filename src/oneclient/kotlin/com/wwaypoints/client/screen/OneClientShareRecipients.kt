package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import com.wwaypoints.client.hoplite.HoplitePartyIntegration
import com.wwaypoints.client.sharing.WaypointSharingService
import org.polyfrost.design.ui.components.Checkbox
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.TabItem
import org.polyfrost.design.ui.components.TabRow
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.components.selectableRow
import org.polyfrost.design.ui.theme.PolyTheme
import java.util.Locale

// Native port of the classic ShareRecipientPicker: exact-username entry, verified suggestions,
// multi or single selection, account status, Hoplite friend/lobby filters and refresh. Selection
// rules come from the same ShareRecipientSelection / ShareRecipientFilter classes.

internal class RecipientPicker(
    private val partyFilters: Boolean = false,
    /** When set, "Send Invite" submits a typed username directly instead of selecting it. */
    val directSubmit: ((String) -> Unit)? = null,
) {
    private val selection = ShareRecipientSelection()
    private val entitlements = HashMap<String, Boolean>()
    private var version by mutableIntStateOf(0)
    var query by mutableStateOf("")
    var filter by mutableStateOf(ShareRecipientFilter.ALL)
    var showAccountStatus by mutableStateOf(false)
    var loadingFriends by mutableStateOf(false)
        private set
    var fieldFocused by mutableStateOf(false)
    private var requestedFriends = false
    val focus = FocusRequester()
    private var restoreFocus = false

    private fun changed() { version++ }

    fun setAvailable(usernames: List<String>) { selection.setAvailable(usernames); changed() }

    fun setPlayerEntitlements(players: List<WaypointSharingService.Player>) {
        entitlements.clear()
        players.forEach { entitlements[it.username().lowercase(Locale.ROOT)] = it.paid() }
        changed()
    }

    fun accountStatus(username: String): String {
        if (!showAccountStatus) return ""
        val paid = entitlements[username.lowercase(Locale.ROOT)]
        return if (paid == null) "Status unknown" else if (paid) "Patreon" else "Free user"
    }

    fun selected(): List<String> { version; return selection.selected() }
    fun contains(username: String): Boolean { version; return selection.contains(username) }

    fun selectedPatreonRecipients(): Set<String> =
        selected().filter { entitlements[it.lowercase(Locale.ROOT)] == true }.toSet()

    fun retainSelected(usernames: List<String>) { selection.retain(usernames); changed() }

    fun clear() { selection.clear(); query = ""; changed() }

    fun toggle(username: String, multiple: Boolean) { selection.toggle(username, multiple); changed() }

    fun enteringUsername(): Boolean = fieldFocused && query.isNotBlank()

    /** Classic addUsername: select (or directly submit) the exact typed username. */
    fun addUsername(busy: Boolean, multiple: Boolean) {
        val username = query.trim()
        if (busy || !ShareRecipientSelection.validUsername(username)) return
        val submit = directSubmit
        if (submit != null) {
            query = ""
            restoreFocus = true
            submit(username)
            return
        }
        if (!selection.add(username, multiple)) return
        query = ""
        restoreFocus = true
        changed()
    }

    fun hoplite(): Boolean = partyFilters && HoplitePartyIntegration.active()

    fun candidates(): List<String> {
        version
        val active = if (hoplite()) filter else ShareRecipientFilter.ALL
        return active.apply(selection.candidates(query), selection.selected(),
            HoplitePartyIntegration.friends(), HoplitePartyIntegration.lobbyPlayers())
    }

    fun selectFilter(next: ShareRecipientFilter) {
        if (filter == next) return
        filter = next
        if (next == ShareRecipientFilter.FRIENDS && !requestedFriends) refreshFriends()
        changed()
    }

    fun refreshFriends() {
        if (loadingFriends) return
        requestedFriends = true
        loadingFriends = true
        HoplitePartyIntegration.refreshFriends { onClient { loadingFriends = false; changed() } }
    }

    fun consumeFocusRestore(): Boolean = restoreFocus.also { restoreFocus = false }
}

/**
 * The picker body: heading, username field with Add/Send Invite, the suggestion label with
 * Refresh, optional party filters and the selectable player rows (scrolls inside its area).
 */
@Composable
internal fun RecipientPickerView(
    picker: RecipientPicker,
    multiple: Boolean,
    busy: Boolean,
    discovering: Boolean,
    failed: Boolean,
    onRetry: () -> Unit,
    onSubmitEmpty: () -> Unit,
    modifier: Modifier = Modifier,
    /** FolderInviteScreen has no Enter action; the share window adds or sends on Enter. */
    submitOnEnter: Boolean = true,
) {
    val theme = PolyTheme.current
    val spacing = theme.spacing
    val canAdd = !busy && ShareRecipientSelection.validUsername(picker.query)
    LaunchedEffect(picker.selected().size, picker.query) {
        if (picker.consumeFocusRestore()) runCatching { picker.focus.requestFocus() }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(spacing.s)) {
        Text("Add recipients by username")
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.m)) {
            TextField(
                picker.query, { picker.query = it },
                Modifier.weight(1f).onFocusChanged { picker.fieldFocused = it.isFocused },
                placeholder = "Username or search…", enabled = !busy, leadingIcon = "search",
                focusRequester = picker.focus,
                onSubmit = if (!submitOnEnter) null else {
                    { if (picker.query.isNotBlank()) picker.addUsername(busy, multiple) else onSubmitEmpty() }
                },
            )
            if (picker.directSubmit != null) {
                SharingGatedButton("Send Invite", { picker.addUsername(busy, multiple) }, canAdd, icon = "upload")
            } else {
                TextButton("Add username", { picker.addUsername(busy, multiple) }, enabled = canAdd)
            }
        }
        val selected = picker.selected()
        val label = when {
            picker.loadingFriends -> "Scanning friends list…"
            selected.isEmpty() || picker.directSubmit != null -> "Available wWaypoints users"
            else -> "Selected & wWaypoints users · ${selected.size} selected"
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), color = theme.mutedText, maxLines = 1, legacyFormatting = false)
            TextButton(
                if (discovering || picker.loadingFriends) "Loading…" else "Refresh",
                {
                    if (picker.hoplite() && picker.filter == ShareRecipientFilter.FRIENDS) picker.refreshFriends()
                    onRetry()
                },
                size = ControlSize.Compact, enabled = !busy && !discovering && !picker.loadingFriends,
            )
        }
        if (picker.hoplite()) {
            TabRow(
                ShareRecipientFilter.values().map { TabItem(it, it.label()) }, picker.filter, picker::selectFilter,
                Modifier.widthIn(max = 240.dp), size = ControlSize.Compact, enabled = !busy,
            )
        }
        val names = picker.candidates()
        Box(Modifier.fillMaxWidth().weight(1f)) {
            if (names.isEmpty()) {
                val message = when {
                    picker.query.isNotBlank() -> "Add an exact username above."
                    picker.loadingFriends -> "Scanning friends list…"
                    discovering -> "Loading wWaypoints users…"
                    failed -> "Suggestions unavailable. You can still enter a username."
                    else -> (if (picker.hoplite()) picker.filter else ShareRecipientFilter.ALL).emptyMessage()
                }
                Text(message, Modifier.padding(spacing.m), color = theme.mutedText, maxLines = 2, legacyFormatting = false)
            } else {
                val state = rememberLazyListState()
                ScrollContainer(state, Modifier.fillMaxSize()) {
                    LazyColumn(state = state, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        items(names, key = { it.lowercase(Locale.ROOT) }) { name ->
                            RecipientRow(name, picker.contains(name), picker.accountStatus(name), !busy) {
                                picker.toggle(name, multiple)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** One suggestion: face, name, optional account status and a selection checkbox. */
@Composable
private fun RecipientRow(username: String, selected: Boolean, status: String, enabled: Boolean, onToggle: () -> Unit) {
    val theme = PolyTheme.current
    val spacing = theme.spacing
    Row(
        Modifier.fillMaxWidth().height(34.dp)
            .selectableRow(selected, onToggle, username, enabled = enabled)
            .padding(horizontal = spacing.m),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.m),
    ) {
        SharePlayerFaceImage(username)
        Column(Modifier.weight(1f)) {
            Text(username, maxLines = 1, legacyFormatting = false, color = if (enabled) theme.textColor else theme.mutedText)
            if (status.isNotEmpty()) {
                Text(
                    status, maxLines = 1, style = PolyTheme.typography.small, legacyFormatting = false,
                    color = if (status == "Patreon") theme.warning else theme.mutedText,
                )
            }
        }
        Checkbox(selected, null)
    }
}
