package com.wwaypoints.client.screen

import androidx.compose.foundation.background
import org.polyfrost.oneconfig.api.ui.v1.components.cardSurface
import org.polyfrost.oneconfig.api.ui.v1.components.Switch
import org.polyfrost.oneconfig.api.ui.v1.components.Slider
import org.polyfrost.oneconfig.api.ui.v1.components.Divider
import org.polyfrost.oneconfig.api.ui.v1.components.CardBorder
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.wwaypoints.WaypointsClient
import com.wwaypoints.client.ColorUtil
import com.wwaypoints.client.Waypoint
import com.wwaypoints.client.WaypointColors
import com.wwaypoints.client.WaypointCreationStyle
import com.wwaypoints.client.WaypointLabelPresetService
import com.wwaypoints.client.label.preset.LabelPresetStore
import com.wwaypoints.client.sharing.PartyNewWaypointPlacement
import kotlinx.coroutines.delay
import net.minecraft.client.Minecraft
import net.minecraft.core.BlockPos
import org.polyfrost.oneconfig.api.ui.v1.components.ControlStyle
import org.polyfrost.oneconfig.api.ui.v1.components.EmptyState
import org.polyfrost.oneconfig.api.ui.v1.components.IconButton
import org.polyfrost.oneconfig.api.ui.v1.components.IconButtonStyle
import org.polyfrost.oneconfig.api.ui.v1.components.MasterDetailLayout
import org.polyfrost.oneconfig.api.ui.v1.components.NavItem
import org.polyfrost.oneconfig.api.ui.v1.components.NumberField
import org.polyfrost.oneconfig.api.ui.v1.components.PanelHeader
import org.polyfrost.oneconfig.api.ui.v1.components.ScrollContainer
import org.polyfrost.oneconfig.api.ui.v1.components.SearchField
import org.polyfrost.oneconfig.api.ui.v1.components.Select
import org.polyfrost.oneconfig.api.ui.v1.components.Text
import org.polyfrost.oneconfig.api.ui.v1.components.TextButton
import org.polyfrost.oneconfig.api.ui.v1.components.TextField
import org.polyfrost.oneconfig.api.ui.v1.theme.OneConfigTheme
import kotlin.math.roundToInt
import kotlin.math.sqrt

// Left pane of the OneClient Waypoints window: the waypoint tree and its actions.

@Composable
internal fun WaypointList() {
    val spacing = OneConfigTheme.current.spacing
    var query by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(spacing.m)) {
        Toolbar {
            SearchField(query, { query = it }, Modifier.weight(1f), placeholder = "Search waypoints")
            IconButton("plus", "New waypoint here", ::createAtPlayer, enabled = live { Minecraft.getInstance().player != null }, style = IconButtonStyle.Framed)
        }
        val items = live {
            val player = Minecraft.getInstance().player
            manager.getWaypoints()
                .filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }
                .map { it to player?.let { p -> distance(p.blockPosition(), it.position) } }
        }
        if (items.isEmpty()) {
            EmptyState(
                if (query.isBlank()) "No waypoints here" else "No matches",
                icon = "search",
                text = if (query.isBlank()) "Create one at your position with +." else null,
            )
            return@Column
        }
        val state = rememberLazyListState()
        ScrollContainer(state, Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(state = state, verticalArrangement = Arrangement.spacedBy(spacing.xxs)) {
                items(items, key = { it.first.id }) { (waypoint, distance) ->
                    val selected = selectedId.value == waypoint.id
                    NavItem(
                        selected = selected,
                        label = displayName(waypoint),
                        onClick = { selectedId.value = waypoint.id },
                        icon = typeIcon(waypoint),
                        trailing = {
                            // Muted text disappears on the accent fill of a selected row.
                            if (distance != null) {
                                if (selected) Text("${distance}m", style = OneConfigTheme.typography.small) else Muted("${distance}m")
                            }
                            ColorDot(waypoint.color, Modifier.padding(start = spacing.s))
                        },
                    )
                }
            }
        }
        TextButton("Delete All Unlocked Waypoints", "trash", ::deleteAllUnlocked, Modifier.fillMaxWidth(), style = ControlStyle.Danger)
    }
}

@Composable
internal fun ColorDot(rgb: Int, modifier: Modifier = Modifier) {
    Box(modifier.size(10.dp).background(Color(0xFF000000.toInt() or (rgb and 0xFFFFFF)), CircleShape))
}

internal fun deleteAllUnlocked() {
    openPopup {
        StyledConfirmPopupScreen(
            it, net.minecraft.network.chat.Component.literal("Delete all unlocked waypoints?"),
            net.minecraft.network.chat.Component.literal("This cannot be undone."),
            { confirmed ->
                if (confirmed) {
                    manager.clearUnlocked()
                    WaypointsClient.saveWaypoints()
                    if (selectedId.value?.let(manager::getById) == null) selectedId.value = null
                    OneClientPages.changed()
                }
            },
            net.minecraft.network.chat.Component.literal("Delete"), net.minecraft.network.chat.Component.literal("Cancel"),
        )
    }
}

internal fun createAtPlayer() {
    val client = Minecraft.getInstance()
    val player = client.player ?: return
    val pos = WaypointsClient.standingWaypointPos(player)
    manager.getWaypointAt(pos)?.let {
        selectedId.value = it.id
        return
    }
    val created = manager.createWaypoint(pos, "", WaypointColors.cycle(false).rgb(), WaypointListScreen.DEFAULT_ICON_ID, false, Waypoint.Type.NORMAL)
    PartyNewWaypointPlacement.placeCurrent(manager, config(), created)
    WaypointsClient.saveWaypoints()
    selectedId.value = created.id
    OneClientPages.changed()
}
