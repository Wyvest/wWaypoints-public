package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.popupSurface
import org.polyfrost.design.ui.theme.PolyTheme

/**
 * The Waypoints window body in the classic arrangement: the list column on the left at the
 * classic list width (30% of the window, clamped like the classic layout) and the details
 * panel filling the rest, separated by the classic panel padding.
 */
@Composable
internal fun OneClientWaypointsMenu(backend: OneClientWaypointListBackend, modifier: Modifier = Modifier) {
    backend.observe()
    LaunchedEffect(Unit) {
        // Keeps the editor's live values (distance, sharing state) fresh, as before.
        while (true) {
            delay(500)
            OneClientPages.changed()
        }
    }
    val screen = backend.screen
    val ready = backend.ready()
    val listWeight = if (ready) screen.listWidth.toFloat().coerceAtLeast(1f) else 0.3f
    val detailsWeight = if (ready) screen.detailsWidth.toFloat().coerceAtLeast(1f) else 0.7f
    val spacing = PolyTheme.current.spacing
    Box(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(spacing.l)) {
            Column(Modifier.weight(listWeight).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(spacing.s)) {
                WaypointListHeader(backend)
                WaypointListViewport(backend, Modifier.weight(1f).fillMaxWidth())
                DeleteUnlockedButton(backend, Modifier.fillMaxWidth())
            }
            Column(Modifier.weight(detailsWeight).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(spacing.s)) {
                // The editor draws the classic mode header itself (title, helper line, Visible toggle).
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    val multi = live { selectedIds.value }
                    val selected = live { selectedId.value?.let { manager.getById(it) } }
                    when {
                        multi.size > 1 -> WaypointMultiEditor(multi)
                        selected == null -> NoSelection()
                        else -> WaypointEditor(selected)
                    }
                }
            }
        }
        StatusToast(backend, Modifier.align(Alignment.TopStart))
    }
}

/** Short confirmations ("Copied 3 waypoints", "Undo") the classic list shows for 2.8 seconds. */
@Composable
private fun StatusToast(backend: OneClientWaypointListBackend, modifier: Modifier) {
    backend.observe()
    val screen = backend.screen
    val text = screen.statusToastText ?: return
    if (System.currentTimeMillis() > screen.statusToastUntilMs) return
    Box(modifier.widthIn(max = 320.dp).popupSurface(PolyTheme.current.shapes.medium).padding(horizontal = 10.dp, vertical = 6.dp)) {
        Text(text, style = PolyTheme.typography.small, maxLines = 2, legacyFormatting = false)
    }
}
