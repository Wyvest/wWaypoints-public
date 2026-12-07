package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.wwaypoints.client.sharing.WaypointSharingService
import com.wwaypoints.client.sharing.WaypointSharingService.CloudFolder
import net.minecraft.client.gui.screens.Screen
import org.polyfrost.design.ui.components.CardBorder
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.cardSurface
import org.polyfrost.design.ui.theme.PolyTheme
import kotlin.math.max
import kotlin.math.min

// Native "Cloud · Shared folders" window (classic CloudFoldersScreen): account-wide owned folders,
// paged like the classic list, with Stop Sharing (confirmed), Refresh and Done.

private const val CLOUD_BLOCKED = "Cloud folders cannot be refreshed or managed. Existing local copies are kept."

internal class OneClientPartyCloudFoldersWindow(previousScreen: Screen?) :
    OneClientPartyWindow("Cloud · Shared folders", previousScreen, "cloud") {
    private val sharing = WaypointSharingService.get()
    private var folders by mutableStateOf<List<CloudFolder>>(emptyList())
    private var folderLimit by mutableIntStateOf(1)
    private var loaded = false
    private var busy by mutableStateOf(false)
    private var notice by mutableStateOf("")
    private var page by mutableIntStateOf(0)
    private var confirm by mutableStateOf<PartyConfirm?>(null)

    override fun classicSize(layoutWidth: Int, layoutHeight: Int): Pair<Int, Int> {
        val frame = partyModalFrame()
        val w = frame.panelWidth(480)
        val h = if (blocked) frame.blockedPanelHeight(w, 10, CLOUD_BLOCKED) else frame.panelHeight(360, 240)
        return frame.units(w, h)
    }

    /** Classic `initModal` loads once the window is built and sharing is available. */
    override fun onTick() {
        if (!loaded && !busy && !blocked) load()
    }

    private fun load() {
        busy = true
        notice = "Loading…"
        sharing.cloudFolders { result ->
            partyOnClient {
                busy = false
                loaded = true
                if (result.successful()) {
                    folders = result.value().folders()
                    folderLimit = result.value().limit()
                    notice = if (folders.isEmpty()) "You have no shared folders." else ""
                } else notice = result.error()
            }
        }
    }

    private fun confirmStop(folder: CloudFolder) {
        confirm = PartyConfirm(
            "Stop Sharing",
            "Stop sharing \"" + folder.name() + "\"? This frees a cloud slot. Existing local copies are kept.",
            "Stop Sharing", "Keep Sharing",
        ) {
            busy = true
            sharing.stopCloudFolder(folder) { result ->
                partyOnClient {
                    busy = false
                    if (result.successful()) load() else notice = result.error()
                }
            }
        }
    }

    @Composable
    override fun ColumnScope.Body() {
        if (blocked) {
            PartySharingBlockedBody(this@OneClientPartyCloudFoldersWindow, null, CLOUD_BLOCKED)
            return
        }
        val theme = PolyTheme.current
        val spacing = theme.spacing
        // Classic rows per page from the panel height.
        val perPage = max(1, (partyModalFrame().panelHeight(360, 240) - 110) / 46)
        val clampedPage = max(0, min(page, (max(1, folders.size) - 1) / perPage))
        if (clampedPage != page) page = clampedPage
        FitText(folders.size.toString() + " / " + folderLimit + " owned folders · All worlds")
        FitText(notice, muted = true)
        Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.s)) {
            val from = page * perPage
            for (index in from until min(folders.size, from + perPage)) {
                val folder = folders[index]
                Row(
                    Modifier.fillMaxWidth().cardSurface(hoverGlow = false, border = CardBorder.Solid).padding(spacing.s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        FitText(folder.name())
                        FitText(folder.serverKey(), muted = true)
                        FitText(folder.worldKey() + " · " + folder.dimensionKey(), muted = true)
                    }
                    TextButton("Stop Sharing", { confirmStop(folder) }, style = ControlStyle.Danger, enabled = !busy)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.s), verticalAlignment = Alignment.CenterVertically) {
            TextButton("Done", ::close)
            TextButton("Refresh", ::load, enabled = !busy)
            Box(Modifier.weight(1f))
            if (folders.size > perPage) {
                TextButton("Previous", { page-- }, enabled = page > 0)
                TextButton("Next", { page++ }, enabled = (page + 1) * perPage < folders.size)
            }
        }
        PartyConfirmDialog(confirm) { confirm = null }
    }
}
