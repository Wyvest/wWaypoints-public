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

private val manager get() = WaypointsClient.waypointManager

/** Selection survives page switches inside one OneClient window session. */
private val selectedId = mutableStateOf<String?>(null)

internal fun selectWaypoint(id: String) {
    selectedId.value = id
    Snapshot.sendApplyNotifications()
}

@Composable
internal fun OneClientWaypointsMenu(modifier: Modifier = Modifier) {
    LaunchedEffect(Unit) {
        while (true) {
            delay(500)
            OneClientPages.changed()
        }
    }
    Box(modifier.fillMaxSize()) {
        MasterDetailLayout(
            list = { WaypointList() },
            detail = {
                val selected = live { selectedId.value?.let { manager.getById(it) } }
                if (selected == null) NoSelection() else WaypointEditor(selected)
            },
            listWidth = 300.dp,
        )
    }
}

@Composable
private fun WaypointList() {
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
private fun NoSelection() {
    if (live { Minecraft.getInstance().level == null }) {
        EmptyState("Join a world first", Modifier.fillMaxSize(), icon = "list", text = "Waypoints belong to a world or server.")
        return
    }
    EmptyState(
        "Select a waypoint",
        Modifier.fillMaxSize(),
        icon = "list",
        text = "Pick a waypoint to edit it, or create one where you stand.",
        action = { TextButton("New waypoint here", ::createAtPlayer, style = ControlStyle.Primary) },
    )
}

/**
 * One page with no scrolling, laid out like the classic wWaypoints editor: name and
 * coordinates across the top, Label and Block Display side by side, actions in the footer.
 */
@Composable
private fun WaypointEditor(waypoint: Waypoint) {
    val spacing = OneConfigTheme.current.spacing
    val permission = live { WaypointListMutationPolicy.canMutate(manager, listOf(waypoint), waypoint.type == Waypoint.Type.FOLDER) }
    val editable = permission.allowed() && !live { waypoint.isLocked }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(spacing.l)) {
        PanelHeader(
            displayName(waypoint),
            subtitle = permission.reason()?.takeIf { !permission.allowed() } ?: subtitle(waypoint),
            icon = typeIcon(waypoint),
            actions = {
                IconButton("external-link", "More options in the classic editor", { openClassic { WaypointListScreen(waypoint.id) } })
            },
        )
        Panel {
            NameAndCoordinates(waypoint, editable)
        }
        if (waypoint.type == Waypoint.Type.FOLDER) {
            EmptyState(
                "Folder", Modifier.weight(1f).fillMaxWidth(), icon = "folder",
                text = "Rename the folder above. Arrange its contents in the classic editor.",
                action = { TextButton("Open classic editor", { openClassic { WaypointListScreen(waypoint.id) } }) },
            )
        } else {
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.l)) {
                LabelPanel(waypoint, editable, Modifier.weight(1f).fillMaxHeight())
                BlockPanel(waypoint, editable, Modifier.weight(1f).fillMaxHeight())
            }
        }
        Toolbar {
            LabeledSwitch("Locked", live { waypoint.isLocked }, permission.allowed()) { edit { waypoint.isLocked = it } }
            LabeledSwitch("Visible", live { !waypoint.isHidden }, permission.allowed()) { edit { waypoint.isHidden = !it } }
            Box(Modifier.weight(1f))
            TextButton("Delete Waypoint", "trash", { delete(waypoint) }, enabled = editable, style = ControlStyle.Danger)
        }
    }
}

/** A card holding one group of controls, titled like the classic editor's panels. */
@Composable
private fun Panel(
    modifier: Modifier = Modifier,
    title: String? = null,
    enabled: Boolean? = null,
    onEnabled: (Boolean) -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val spacing = OneConfigTheme.current.spacing
    Column(
        modifier.fillMaxWidth().cardSurface(hoverGlow = false, border = CardBorder.Solid).padding(spacing.l),
        verticalArrangement = Arrangement.spacedBy(spacing.m),
    ) {
        if (title != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), style = OneConfigTheme.typography.titleSmall)
                if (enabled != null) Switch(enabled, onEnabled, stateLabel = false)
            }
            Divider()
        }
        content()
    }
}

@Composable
private fun Caption(text: String) = Muted(text)

@Composable
private fun LabeledSwitch(label: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(OneConfigTheme.current.spacing.s)) {
        Switch(checked, onChange, enabled = enabled, stateLabel = false)
        Text(label, style = OneConfigTheme.typography.bodyMedium)
    }
}

@Composable
private fun NameAndCoordinates(waypoint: Waypoint, editable: Boolean) {
    val spacing = OneConfigTheme.current.spacing
    var name by remember(waypoint.id) { mutableStateOf(waypoint.name) }
    val coordinates = waypoint.type == Waypoint.Type.NORMAL && editable
    val showCoordinates = waypoint.type == Waypoint.Type.NORMAL || waypoint.type == Waypoint.Type.CLUMP
    val pos = live { waypoint.position }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(spacing.m)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
            Caption("Name")
            TextField(name, {
                name = it
                edit { waypoint.name = it.trim() }
            }, Modifier.fillMaxWidth(), placeholder = "Unnamed waypoint", enabled = editable, maxLength = 64)
        }
        if (!showCoordinates) return@Row
        val move = { x: Int, y: Int, z: Int -> edit { waypoint.position = BlockPos(x, y, z) } }
        Coordinate("X", pos.x, coordinates) { move(it, pos.y, pos.z) }
        Coordinate("Y", pos.y, coordinates) { move(pos.x, it, pos.z) }
        Coordinate("Z", pos.z, coordinates) { move(pos.x, pos.y, it) }
        TextButton("Copy Coords", "copy", { copyCoords(waypoint) })
    }
}

@Composable
private fun Coordinate(axis: String, value: Int, enabled: Boolean, onChange: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(OneConfigTheme.current.spacing.xs)) {
        Caption(axis)
        NumberField(value.toFloat(), { onChange(it.roundToInt()) }, enabled = enabled, width = 96.dp)
    }
}

@Composable
private fun LabelPanel(waypoint: Waypoint, editable: Boolean, modifier: Modifier) {
    val spacing = OneConfigTheme.current.spacing
    val mode = live { waypoint.displayMode ?: Waypoint.DisplayMode.BOTH }
    val presets = live { LabelPresetStore.myPresets().filterNotNull() }
    val current = live { presets.firstOrNull { it.id == waypoint.sourcePresetId } }
    Panel(modifier, "Label", mode.includesLabel(), { label -> if (editable) edit { waypoint.displayMode = displayMode(label, mode.includesBlock()) } }) {
        Caption("Waypoint Color")
        Swatches(waypoint, editable)
        Caption("Preset")
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.m)) {
            Select(
                current, presets, { preset ->
                    edit { if (preset != null) WaypointLabelPresetService.applyCreationPreset(waypoint, WaypointCreationStyle.fromPreset(preset)) }
                },
                Modifier.weight(1f), label = { it?.let(LabelPresetStore::displayName) ?: "Custom" },
                enabled = editable && presets.isNotEmpty(), placeholder = "Custom",
            )
            TextButton("Manage Presets", { openClassic { PresetLibraryScreen(it) } })
        }
        TextButton("Edit Label", "external-link", {
            openPopup { SettingsScreen.waypointLabelStylist(it, waypoint) { WaypointsClient.saveWaypoints(); OneClientPages.changed() } }
        }, enabled = editable && mode.includesLabel())
    }
}

@Composable
private fun BlockPanel(waypoint: Waypoint, editable: Boolean, modifier: Modifier) {
    val cfg = config()
    val mode = live { waypoint.displayMode ?: Waypoint.DisplayMode.BOTH }
    val block = editable && mode.includesBlock()
    Panel(modifier, "Block Display", mode.includesBlock(), { on -> if (editable) edit { waypoint.displayMode = displayMode(mode.includesLabel(), on) } }) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Render Through Walls", Modifier.weight(1f), style = OneConfigTheme.typography.bodyMedium)
            Switch(live { waypoint.renderThroughWallsOverride ?: cfg.renderThroughWalls }, { edit { waypoint.renderThroughWallsOverride = it } }, enabled = block, stateLabel = false)
        }
        OpacitySlider("Fill Opacity", live { if (waypoint.hasFillOpacityPercentOverride()) waypoint.fillOpacityPercentOverride else cfg.fillOpacityPercent }, block) {
            edit { waypoint.fillOpacityPercentOverride = it }
        }
        OpacitySlider("Outline Opacity", live { if (waypoint.hasOutlineOpacityPercentOverride()) waypoint.outlineOpacityPercentOverride else cfg.outlineOpacityPercent }, block) {
            edit { waypoint.outlineOpacityPercentOverride = it }
        }
    }
}

@Composable
private fun OpacitySlider(label: String, value: Int, enabled: Boolean, onChange: (Int) -> Unit) {
    Caption(label)
    Slider(
        value.toFloat(), { onChange(it.toInt()) }, Modifier.fillMaxWidth(),
        range = 0f..100f, step = 1f, enabled = enabled, valueText = { "${it.toInt()}%" },
    )
}

@Composable
private fun Swatches(waypoint: Waypoint, editable: Boolean) {
    val spacing = OneConfigTheme.current.spacing
    val folder = waypoint.type == Waypoint.Type.FOLDER
    val current = live { waypoint.color and 0xFFFFFF }
    Row(horizontalArrangement = Arrangement.spacedBy(spacing.xs)) {
        for (index in 0 until WaypointListScreen.QUICK_COLOR_SWATCH_COUNT) {
            val rgb = WaypointColors.presetRgb(folder, index) and 0xFFFFFF
            val selected = rgb == current
            Box(
                Modifier.size(22.dp)
                    .background(Color(0xFF000000.toInt() or rgb), RoundedCornerShape(5.dp))
                    .border(
                        if (selected) 2.dp else 1.dp,
                        if (selected) OneConfigTheme.accent else OneConfigTheme.current.borderColor,
                        RoundedCornerShape(5.dp),
                    )
                    .then(if (editable) Modifier.clickable {
                        val hsv = ColorUtil.rgbToHsv(rgb)
                        edit { waypoint.setColorHsv(hsv[0], hsv[1], hsv[2]) }
                    } else Modifier),
            )
        }
    }
}

@Composable
private fun ColorDot(rgb: Int, modifier: Modifier = Modifier) {
    Box(modifier.size(10.dp).background(Color(0xFF000000.toInt() or (rgb and 0xFFFFFF)), CircleShape))
}

private fun displayMode(label: Boolean, block: Boolean) = when {
    label && block -> Waypoint.DisplayMode.BOTH
    label -> Waypoint.DisplayMode.LABEL_ONLY
    block -> Waypoint.DisplayMode.BLOCK_ONLY
    else -> Waypoint.DisplayMode.HIDDEN
}

private fun edit(change: () -> Unit) {
    change()
    WaypointsClient.saveWaypoints()
    OneClientPages.changed()
}

private fun displayName(waypoint: Waypoint): String = when (waypoint.type) {
    Waypoint.Type.CLUMP -> manager.getClumpDisplayName(waypoint)
    else -> waypoint.name
}.ifBlank { "Unnamed waypoint" }

private fun subtitle(waypoint: Waypoint): String = when (waypoint.type) {
    Waypoint.Type.FOLDER -> "Folder · ${manager.getFolderMembers(waypoint.id).size} items"
    Waypoint.Type.GROUP -> "Group · ${manager.getGroupMembers(waypoint.id).size} waypoints"
    Waypoint.Type.CLUMP -> "Clump at ${coords(waypoint.position)}"
    Waypoint.Type.NORMAL -> coords(waypoint.position)
}

private fun typeIcon(waypoint: Waypoint): String = when (waypoint.type) {
    Waypoint.Type.FOLDER -> "folder"
    Waypoint.Type.GROUP -> "group"
    Waypoint.Type.CLUMP -> "dots-grid"
    Waypoint.Type.NORMAL -> if (waypoint.isLocked) "lock" else "star"
}

private fun coords(pos: BlockPos) = "${pos.x}, ${pos.y}, ${pos.z}"

private fun distance(a: BlockPos, b: BlockPos): Int {
    val dx = (a.x - b.x).toDouble()
    val dy = (a.y - b.y).toDouble()
    val dz = (a.z - b.z).toDouble()
    return sqrt(dx * dx + dy * dy + dz * dz).roundToInt()
}

private fun copyCoords(waypoint: Waypoint) {
    Minecraft.getInstance().keyboardHandler.setClipboard(coords(waypoint.position))
}

private fun delete(waypoint: Waypoint) {
    openPopup {
        StyledConfirmPopupScreen(
            it, net.minecraft.network.chat.Component.literal("Delete waypoint?"),
            net.minecraft.network.chat.Component.literal("Delete \"${displayName(waypoint)}\"?"),
            { confirmed ->
                if (confirmed) {
                    manager.removeWaypoint(waypoint)
                    if (selectedId.value == waypoint.id) selectedId.value = null
                    WaypointsClient.saveWaypoints()
                    OneClientPages.changed()
                }
            },
            net.minecraft.network.chat.Component.literal("Delete"), net.minecraft.network.chat.Component.literal("Cancel"),
        )
    }
}

private fun deleteAllUnlocked() {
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

private fun createAtPlayer() {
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
