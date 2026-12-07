package com.wwaypoints.client.screen

import androidx.compose.foundation.background
import org.polyfrost.design.ui.components.cardSurface
import org.polyfrost.design.ui.components.Switch
import org.polyfrost.design.ui.components.Slider
import org.polyfrost.design.ui.components.Divider
import org.polyfrost.design.ui.components.CardBorder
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
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.EmptyState
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.IconButtonStyle
import org.polyfrost.design.ui.components.MasterDetailLayout
import org.polyfrost.design.ui.components.NavItem
import org.polyfrost.design.ui.components.NumberField
import org.polyfrost.design.ui.components.PanelHeader
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.SearchField
import org.polyfrost.design.ui.components.Select
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.theme.PolyTheme
import kotlin.math.roundToInt
import kotlin.math.sqrt

// Shared state and helpers of the OneClient Waypoints window. Edits here are coordinated.

internal val manager get() = WaypointsClient.waypointManager

/** Selection survives page switches inside one OneClient window session. */
internal val selectedId = mutableStateOf<String?>(null)

internal fun selectWaypoint(id: String) {
    selectedId.value = id
    Snapshot.sendApplyNotifications()
}

internal fun displayMode(label: Boolean, block: Boolean) = when {
    label && block -> Waypoint.DisplayMode.BOTH
    label -> Waypoint.DisplayMode.LABEL_ONLY
    block -> Waypoint.DisplayMode.BLOCK_ONLY
    else -> Waypoint.DisplayMode.HIDDEN
}

/**
 * Applies an editor change. With the Waypoints window open, the list records one undo step
 * per edited waypoint (Ctrl+Z works as in the classic menu) and re-sorts and refreshes after.
 */
internal fun edit(change: () -> Unit) {
    val list = OneClientWaypointListBackend.current
    list?.beforeEdit()
    change()
    WaypointsClient.saveWaypoints()
    list?.afterEdit()
    OneClientPages.changed()
}

internal fun displayName(waypoint: Waypoint): String = when (waypoint.type) {
    Waypoint.Type.CLUMP -> manager.getClumpDisplayName(waypoint)
    else -> waypoint.name
}.ifBlank { "Unnamed waypoint" }

internal fun subtitle(waypoint: Waypoint): String = when (waypoint.type) {
    Waypoint.Type.FOLDER -> "Folder · ${manager.getFolderMembers(waypoint.id).size} items"
    Waypoint.Type.GROUP -> "Group · ${manager.getGroupMembers(waypoint.id).size} waypoints"
    Waypoint.Type.CLUMP -> "Clump at ${coords(waypoint.position)}"
    Waypoint.Type.NORMAL -> coords(waypoint.position)
}

internal fun typeIcon(waypoint: Waypoint): String = when (waypoint.type) {
    Waypoint.Type.FOLDER -> "folder"
    Waypoint.Type.GROUP -> "group"
    Waypoint.Type.CLUMP -> "dots-grid"
    Waypoint.Type.NORMAL -> if (waypoint.isLocked) "lock" else "star"
}

internal fun coords(pos: BlockPos) = "${pos.x}, ${pos.y}, ${pos.z}"

internal fun distance(a: BlockPos, b: BlockPos): Int {
    val dx = (a.x - b.x).toDouble()
    val dy = (a.y - b.y).toDouble()
    val dz = (a.z - b.z).toDouble()
    return sqrt(dx * dx + dy * dy + dz * dz).roundToInt()
}

internal fun copyCoords(waypoint: Waypoint) {
    Minecraft.getInstance().keyboardHandler.setClipboard(coords(waypoint.position))
}
