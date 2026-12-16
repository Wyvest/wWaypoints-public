package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.wwaypoints.client.Waypoint
import com.wwaypoints.client.hoplite.HoplitePartyIntegration
import com.wwaypoints.client.sharing.PartySyncService
import com.wwaypoints.client.sharing.SharedFolderItemLimits
import com.wwaypoints.client.sharing.SharedFolderModeService
import com.wwaypoints.client.sharing.SharingAvailability
import com.wwaypoints.client.sharing.SharingCreditPolicy
import com.wwaypoints.client.sharing.SharingCreditService
import com.wwaypoints.client.sharing.SharingOfferService
import com.wwaypoints.client.sharing.WaypointSharingService
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.theme.PolyTheme
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

// Native windows for the classic CreditSendConfirmScreen (explicit authorization of a frozen
// credit quote) and FolderInviteScreen (invitation picker for shared and Party Folders).
// Owned by the share port.

/** Classic CreditSendConfirmScreen: 360 wide, height measured from its detail lines. */
internal class OneClientCreditConfirmWindow(parent: Screen?, classic: CreditSendConfirmScreen) :
    OneClientWindowScreen(classic.title.string, parent, "upload") {
    private val plan: SharingCreditService.Plan = classic.plan()
    private val send: Runnable = classic.send()

    private fun details(): List<String> {
        if (plan.retrying()) return listOf(plan.confirmation())
        val lines = ArrayList<String>()
        lines += "Send to ${plan.size()}" + if (plan.size() == 1) " player" else " players"
        lines += "Your balance: ${plan.balance()} credits"
        if (plan.blockedReason().isEmpty()) lines += "After sending: ${plan.balance() - plan.cost()} credits"
        if (plan.expiry().isNotBlank()) lines += plan.expiry()
        if (plan.blockedReason().isNotBlank()) lines += plan.blockedReason()
        return lines
    }

    private fun contentHeight(width: Int): Int {
        val font = Minecraft.getInstance().font
        return details().sumOf { font.split(Component.literal(it), width).size * (font.lineHeight + 3) + 6 }
    }

    override fun classicSize(layoutWidth: Int, layoutHeight: Int): Pair<Int, Int> {
        val blocked = SharingAvailability.outdated()
        val canvas = ShareModalCanvas(384, if (blocked) 280 else 128 + contentHeight(340))
        val width = canvas.panelWidth(360)
        val height = if (blocked) canvas.blockedHeight(width, BLOCKED) else 104 + contentHeight(width - 20)
        return canvas.units(width, height)
    }

    override fun tick() {
        super.tick()
        if (SharingAvailability.outdated()) return
        SharingOfferService.get().refresh()
        if (!SharingCreditPolicy.enabled()) dismiss()
    }

    @Composable
    override fun ColumnScope.Body() {
        if (SharingAvailability.outdated()) {
            SharingBlockedBody("Send", BLOCKED, ::dismiss)
            return
        }
        val theme = PolyTheme.current
        Text((if (plan.retrying()) "Up to " else "Total cost: ") + plan.cost() + " credits")
        Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            details().forEach { Text(it, color = theme.mutedText, legacyFormatting = false) }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton("Cancel", ::dismiss, Modifier.width(90.dp))
            Box(Modifier.weight(1f))
            SharingGatedButton(
                if (plan.retrying()) "Retry Saved Send" else "Spend ${plan.cost()} credits & send",
                {
                    if (!SharingAvailability.blocked()) {
                        dismiss()
                        send.run()
                    }
                },
                plan.blockedReason().isEmpty(), modifier = Modifier.width(170.dp),
            )
        }
    }

    private companion object {
        const val BLOCKED = "This confirmation cannot start a send while sharing is disabled."
    }
}

/** Classic FolderInviteScreen: 500x360 invitation picker for a shared or Party Folder. */
internal class OneClientFolderInviteWindow(parent: Screen?, classic: FolderInviteScreen) :
    OneClientWindowScreen("Invite Players", parent, "upload") {
    private val editor: WaypointListScreen = classic.editor()
    private val folder: Waypoint = classic.folder()
    private val party get() = SharedFolderModeService.mode(folder) == SharedFolderModeService.Mode.PARTY
    private val picker = RecipientPicker(partyFilters = party, directSubmit = ::sendUsername)
    private val recipientRefresh = ShareRecipientRefresh()
    private var loaded = false
    private var discovering by mutableStateOf(false)
    private var failed by mutableStateOf(false)
    private var busy by mutableStateOf(false)
    private var notice by mutableStateOf("")
    private var inviteAllowed by mutableStateOf(canInvite())
    private var refreshError by mutableStateOf("")

    override fun classicSize(layoutWidth: Int, layoutHeight: Int): Pair<Int, Int> {
        val canvas = ShareModalCanvas()
        val width = canvas.panelWidth(500)
        val height = if (SharingAvailability.outdated()) canvas.blockedHeight(width, BLOCKED) else canvas.panelHeight(360, 280)
        return canvas.units(width, height)
    }

    override fun added() {
        super.added()
        inviteAllowed = canInvite()
        if (!SharingAvailability.outdated() && !loaded && !discovering) load()
    }

    override fun tick() {
        super.tick()
        if (SharingAvailability.outdated()) return
        recipientRefresh.tick(this, canInvite(), busy || discovering, ::load)
        inviteAllowed = canInvite()
    }

    private fun canInvite(): Boolean = !party || HoplitePartyIntegration.canInviteLinkedParty()

    private fun load() {
        if (discovering || busy) return
        recipientRefresh.started()
        discovering = true
        val scope = if (party) ShareRecipientDiscovery.Scope.PARTY else ShareRecipientDiscovery.Scope.WORLD
        ShareRecipientDiscovery.load(WaypointSharingService.get(), scope, loaded && !recipientRefresh.background()) { result -> onClient {
            recipientRefresh.finished(result)
            refreshError = recipientRefresh.error()
            discovering = false
            if (ShareRecipientDiscovery.superseded(result)) return@onClient
            loaded = true
            failed = !result.successful()
            if (result.successful()) {
                val existing = FolderPeoplePreview.rows(folder).map { it.username().lowercase(Locale.ROOT) }.toSet()
                picker.setAvailable(result.value().map { it.username() }.filter { it.lowercase(Locale.ROOT) !in existing })
            }
        } }
    }

    private fun send() {
        if (SharingAvailability.blocked()) return
        if (busy || !canInvite() || picker.selected().isEmpty()) return
        busy = true
        notice = ""
        val selected = picker.selected().toList()
        val remaining = AtomicInteger(selected.size)
        for (username in selected) {
            invite(username) { result -> onClient {
                if (!result.successful()) notice = result.error()
                if (remaining.decrementAndGet() == 0) {
                    busy = false
                    picker.clear()
                    if (notice.isBlank()) notice = "Invitations sent."
                    editor.requestRefresh()
                }
            } }
        }
    }

    private fun sendUsername(username: String) {
        if (SharingAvailability.blocked()) return
        if (busy || !canInvite()) return
        busy = true
        notice = ""
        invite(username) { result -> onClient {
            busy = false
            notice = if (result.successful()) result.value() else result.error()
            editor.requestRefresh()
        } }
    }

    private fun invite(username: String, done: (WaypointSharingService.Result<String>) -> Unit) {
        if (SharingAvailability.blocked()) return
        if (party) PartySyncService.get().invite(username, done)
        else WaypointSharingService.get().invite(WaypointSharingService.get().sharedFolderFor(folder), username, done)
    }

    @Composable
    override fun ColumnScope.Body() {
        if (SharingAvailability.outdated()) {
            SharingBlockedBody("Send Invite", BLOCKED, ::dismiss)
            return
        }
        val theme = PolyTheme.current
        if (!party) Text(SharedFolderItemLimits.SUMMARY, color = theme.mutedText, maxLines = 1, legacyFormatting = false)
        RecipientPickerView(
            picker, multiple = true, busy = busy || !inviteAllowed, discovering = discovering && !recipientRefresh.background(),
            failed = failed, onRetry = ::load, onSubmitEmpty = {}, submitOnEnter = false,
            modifier = Modifier.fillMaxWidth().weight(1f),
        )
        val shown = notice.ifBlank { refreshError }
        val count = picker.selected().size
        if (shown.isNotBlank()) Text(shown, color = theme.mutedText, maxLines = 2, legacyFormatting = false)
        else if (count > 0) {
            Text(count.toString() + if (count == 1) " player selected" else " players selected",
                Modifier.fillMaxWidth(), color = theme.mutedText, textAlign = TextAlign.Center)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton("Done", ::dismiss, Modifier.width(80.dp))
            Box(Modifier.weight(1f))
            SharingGatedButton(if (busy) "Inviting…" else "Send Invite", ::send,
                inviteAllowed && !busy && count > 0, icon = "upload", style = ControlStyle.Primary, modifier = Modifier.width(130.dp))
        }
    }

    private companion object {
        const val BLOCKED = "You cannot invite players to shared or Party Folders while sharing is disabled."
    }
}
