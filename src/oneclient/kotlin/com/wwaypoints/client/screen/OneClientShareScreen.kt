package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.wwaypoints.client.sharing.PartySyncService
import com.wwaypoints.client.sharing.SharedFolderItemLimits
import com.wwaypoints.client.sharing.SharingAuthService
import com.wwaypoints.client.sharing.SharingAvailability
import com.wwaypoints.client.sharing.SharingCreditPolicy
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import org.lwjgl.glfw.GLFW
import org.polyfrost.design.ui.components.ConfirmDialog
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.selectableCard
import org.polyfrost.design.ui.theme.PolyTheme
import kotlin.math.max
import kotlin.math.min

// Native window for the classic WaypointShareScreen: one-time send, shared-folder creation,
// invitations and shared-folder management. Same classic modal size (500x440, 620 wide when
// managing) and the same regions: description, Send/Share mode cards, recipient picker, status
// line and footer buttons. Owned by the share port.

internal class OneClientShareWindow(parent: Screen?, classic: WaypointShareScreen) :
    OneClientWindowScreen(classic.title.string, parent, "upload") {
    val controller = ShareController(this, classic.parent, classic.selection(), ::dismiss)

    override val showHeader: Boolean get() = false

    override fun classicSize(layoutWidth: Int, layoutHeight: Int): Pair<Int, Int> {
        val canvas = ShareModalCanvas()
        val c = controller
        var width = canvas.panelWidth(500)
        val height = when {
            c.blocked -> canvas.blockedHeight(width, BLOCKED_CONTEXT)
            c.mode == ShareMode.MANAGE -> {
                width = min(620, max(220, canvas.width - 24))
                val rows = min(3, c.people.size)
                min(500, max(360, min(canvas.height - 24, 360 + rows * 54)))
            }
            else -> canvas.panelHeight(440, 320)
        }
        return canvas.units(width, height)
    }

    override fun added() {
        super.added()
        controller.refresh()
    }

    override fun tick() {
        super.tick()
        controller.tick()
    }

    override fun keyPressed(event: KeyEvent): Boolean {
        val key = event.key()
        val c = controller
        if ((key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) && !c.blocked && c.signedIn &&
            c.mode == ShareMode.ONE_TIME && !c.picker.fieldFocused && !c.loading && c.picker.selected().isNotEmpty()
        ) {
            c.sendRecipients()
            return true
        }
        return super.keyPressed(event)
    }

    @Composable
    override fun ColumnScope.Body() {
        ShareBody(controller, ::dismiss)
    }

    companion object {
        const val BLOCKED_CONTEXT = "Sending waypoints and shared-folder changes is disabled."
    }
}

@Composable
private fun ColumnScope.ShareBody(c: ShareController, close: () -> Unit) {
    val manage = c.mode == ShareMode.MANAGE
    val headerIcon = if (manage) "folder" else "upload"
    val showClose = c.blocked || c.signedIn || c.mode == ShareMode.ONE_TIME
    ShareHeader(c.title, headerIcon, if (showClose) close else null)
    when {
        c.blocked -> SharingBlockedBody("Send", OneClientShareWindow.BLOCKED_CONTEXT, close)
        !c.signedIn -> SignedOutBody(c)
        c.mode == ShareMode.HOME -> HomeBody(c)
        manage -> ShareManageBody(c, close)
        else -> PickerBody(c)
    }
    ShareConfirmations(c)
}

/** Classic buildSignedOut: the account message, one verification action and Close. */
@Composable
private fun ColumnScope.SignedOutBody(c: ShareController) {
    val theme = PolyTheme.current
    val account = c.account
    Text(account.message(), color = theme.mutedText, maxLines = 4, legacyFormatting = false)
    val status = account.status()
    val label = when (status) {
        SharingAuthService.Status.CHECKING, SharingAuthService.Status.STARTING -> "Verifying…"
        SharingAuthService.Status.WAITING -> "Restart connection"
        SharingAuthService.Status.ERROR -> "Try again"
        else -> "Verify Minecraft"
    }
    val enabled = status == SharingAuthService.Status.SIGNED_OUT || status == SharingAuthService.Status.ERROR ||
        status == SharingAuthService.Status.WAITING
    TextButton(
        label, { if (status == SharingAuthService.Status.WAITING) c.restartConnection() else c.verifyMinecraft() },
        Modifier.fillMaxWidth().padding(top = 40.dp), enabled = enabled, fillWidth = true,
    )
    Box(Modifier.weight(1f))
    Row(Modifier.fillMaxWidth()) {
        Box(Modifier.weight(1f))
        TextButton("Close", c::closeOrHome)
    }
}

/** Classic buildHome: One-time Send, create/manage the shared folder, and the party folder. */
@Composable
private fun ColumnScope.HomeBody(c: ShareController) {
    val theme = PolyTheme.current
    Text("Send once, synchronize a durable folder, or manage your Hoplite Party Folder.",
        color = theme.mutedText, maxLines = 2, legacyFormatting = false)
    Column(Modifier.fillMaxWidth().padding(top = theme.spacing.l), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TextButton("One-time Send", { c.openPlayers(ShareMode.ONE_TIME) }, Modifier.fillMaxWidth().height(28.dp), fillWidth = true)
        TextButton(if (c.sharedFolder == null) "Create Shared Folder" else "Manage Shared Folder", c::openFolder,
            Modifier.fillMaxWidth().height(28.dp), fillWidth = true)
        val party = PartySyncService.get()
        if (party.snapshot().present() && party.onCurrentNetwork()) {
            TextButton("Manage Party Folder", c::openPartyFolder, Modifier.fillMaxWidth().height(28.dp), fillWidth = true)
        }
    }
    Box(Modifier.weight(1f))
    Row(Modifier.fillMaxWidth()) {
        Box(Modifier.weight(1f))
        TextButton("Done", c::closeOrHome)
    }
}

/** Classic buildPlayerPicker for one-time send, folder sharing and invitations. */
@Composable
private fun ColumnScope.PickerBody(c: ShareController) {
    val theme = PolyTheme.current
    val spacing = theme.spacing
    val description = when (c.mode) {
        ShareMode.ONE_TIME -> "Send " + (if (c.singleFolder) "this folder" else if (c.selection.size == 1) "this waypoint"
            else "${c.selection.size} waypoints") + " to players in this world. Enter a username or choose below."
        ShareMode.CREATE_FOLDER -> SharedFolderItemLimits.SUMMARY
        else -> "Invite someone in this world by exact username, or choose from local suggestions."
    }
    Text(description, color = theme.mutedText, maxLines = 2, legacyFormatting = false)
    if (c.canChooseFolderMode) FolderModeCards(c)
    if (!c.account.paid() && c.mode != ShareMode.INVITE && (c.mode == ShareMode.CREATE_FOLDER || SharingCreditPolicy.enabled())) {
        val rule = if (c.mode == ShareMode.CREATE_FOLDER) "Free accounts own 1 shared folder; paid accounts own 10. Friends join free."
        else "Patreon recipients are free · Other sends show the credit cost before you confirm"
        Text(rule, color = theme.mutedText, maxLines = 1, style = PolyTheme.typography.small, legacyFormatting = false)
    }
    RecipientPickerView(
        c.picker, multiple = c.mode != ShareMode.INVITE, busy = c.loading,
        discovering = c.discovering && !c.backgroundRefresh, failed = c.playerLoadFailed,
        onRetry = c::retryLoadPlayers, onSubmitEmpty = c::submit, modifier = Modifier.fillMaxWidth().weight(1f),
    )
    ShareNotice(c.notice)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        TextButton(if (c.mode == ShareMode.INVITE) "Back" else if (c.singleFolder) "Cancel" else "Close", c::back, Modifier.width(84.dp))
        Box(Modifier.weight(1f))
        val icon = if (c.mode == ShareMode.INVITE) null else "upload"
        SharingGatedButton(c.sendLabel, c::sendRecipients, c.canSend, icon = icon, style = ControlStyle.Primary,
            modifier = Modifier.width(150.dp))
    }
}

/** Classic FolderShareModeControls: the paired Send / Share cards. */
@Composable
private fun FolderModeCards(c: ShareController) {
    val sharing = c.mode == ShareMode.CREATE_FOLDER
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ModeCard("Send", "Send once to selected players", "upload", !sharing, !c.loading, Modifier.weight(1f)) { c.selectFolderMode(false) }
        ModeCard("Share", "Keep it shared and sync changes", "cloud", sharing, !c.loading, Modifier.weight(1f)) { c.selectFolderMode(true) }
    }
}

@Composable
private fun ModeCard(title: String, detail: String, icon: String, chosen: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val theme = PolyTheme.current
    Row(
        modifier.height(54.dp).selectableCard(chosen, onClick, title, enabled = enabled).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = if (chosen) PolyTheme.accent else theme.mutedText)
        Column {
            Text(title, maxLines = 1, legacyFormatting = false)
            Text(detail, color = theme.mutedText, maxLines = 1, style = PolyTheme.typography.small, legacyFormatting = false)
        }
    }
}

/** Classic StyledConfirmPopupScreen prompts for Stop Sharing and Remove Player. */
@Composable
private fun ShareConfirmations(c: ShareController) {
    if (c.confirmStop) {
        ConfirmDialog(
            "Stop Sharing",
            "Everyone keeps a local copy, but this folder will stop syncing and will be removed from the backend.",
            "Stop Sharing", { c.confirmStop = false; c.stopSharing() }, { c.confirmStop = false },
            dismissLabel = "Keep Sharing", danger = true, confirmEnabled = !SharingAvailability.blocked(),
        )
    }
    c.confirmRemove?.let { username ->
        ConfirmDialog(
            "Remove $username?",
            "They will keep a local copy, but will no longer receive shared-folder updates.",
            "Remove Player", { c.confirmRemove = null; c.removeMember(username) }, { c.confirmRemove = null },
            dismissLabel = "Keep Player", danger = true, confirmEnabled = !SharingAvailability.blocked(),
        )
    }
}
