package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wwaypoints.WaypointsClient
import com.wwaypoints.client.ModPaths
import com.wwaypoints.client.PinnedItems
import com.wwaypoints.client.UiScale
import com.wwaypoints.client.WaypointIcons
import com.wwaypoints.client.label.CustomIconFiles
import com.wwaypoints.client.label.CustomIcons
import net.minecraft.client.Minecraft
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import org.polyfrost.compose.minecraft.mc.McItemIcon
import org.polyfrost.design.ui.components.CardGrid
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.MenuAction
import org.polyfrost.design.ui.components.ModalDialog
import org.polyfrost.design.ui.components.SearchField
import org.polyfrost.design.ui.components.Select
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.components.TooltipBox
import org.polyfrost.design.ui.components.contextMenu
import org.polyfrost.design.ui.components.selectableCard
import org.polyfrost.design.ui.theme.PolyTheme
import java.nio.file.Path
import java.util.Locale
import kotlinx.coroutines.delay

private const val PIN_LIMIT = 96
private val ZOOMS = listOf(0.5f, 0.75f, 1.0f, 1.5f, 2.0f, 3.0f)

/**
 * Classic zoom wheel: each notch scales by 1.1 within 50-300%. With [ctrlOnly] (the grid) only
 * Ctrl+wheel zooms, so the plain wheel still scrolls; the event is taken before the grid scrolls.
 */
private fun Modifier.zoomWheel(ctrlOnly: Boolean, zoom: () -> Float, setZoom: (Float) -> Unit): Modifier =
    pointerInput(ctrlOnly) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type != PointerEventType.Scroll) continue
                if (ctrlOnly && !(event.keyboardModifiers.isCtrlPressed || UiInputUtil.isCtrlDown())) continue
                val change = event.changes.firstOrNull() ?: continue
                val dy = -change.scrollDelta.y
                if (dy == 0f) continue
                setZoom((zoom() * if (dy > 0f) 1.1f else 1f / 1.1f).coerceIn(ZOOMS.first(), ZOOMS.last()))
                event.changes.forEach { it.consume() }
            }
        }
    }

/**
 * Classic icon pickers are their own screens drawn at the plain menu scale
 * (`UiScale.menuScaleFactor`), not at the main window's fitted scale that [classicDp] uses, so
 * their cells are larger. Converts classic picker units to dp at that scale.
 */
private class PickerScale(private val pxPerUnit: Float, private val density: Float, val widthUnits: Float, val heightUnits: Float) {
    fun dp(units: Float): Dp = (units * pxPerUnit / density).dp
}

@Composable
private fun rememberPickerScale(): PickerScale {
    val mc = Minecraft.getInstance()
    val scale = UiScale.menuScaleFactor(mc, WaypointsClient.getConfig()).coerceAtLeast(0.25f)
    val gui = mc.window.guiScale.toFloat().coerceAtLeast(1f)
    return PickerScale(scale * gui, LocalDensity.current.density, mc.window.width / (scale * gui), mc.window.height / (scale * gui))
}

internal class IconTile(val id: String, val label: String, val searchLower: String)

private val itemCatalog = IconCatalog<IconTile>()

/** Empty until a world is joined on versions that load item data then, as in the classic picker. */
private fun catalog(): List<IconTile> = itemCatalog.get(
    BuiltInRegistries.ITEM.filter { it != Items.AIR },
    { WaypointIcons.isUsableIconItem(it) },
    { item ->
        BuiltInRegistries.ITEM.getKey(item)?.let { id ->
            val name = ItemStack(item).hoverName.string
            IconTile(id.toString(), name, "$name $id".lowercase(Locale.ROOT))
        }
    },
)

private val DEFAULT_TILE = IconTile(
    WaypointIcons.DEFAULT_BLOCK_ICON_ID,
    "Default Block",
    "default block current block dynamic shuffle",
)

/** Classic item icon picker: search, pinned section, zoom, right-click pin, Enter picks the first match. */
@Composable
internal fun OneClientIconPicker(currentIconId: String?, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val all = remember { catalog() }
    IconGridDialog(
        title = "Choose Icon",
        searchHint = "Search items (Enter selects first match)...",
        allHeader = "All Items",
        pinLabels = "Pin" to "Unpin",
        pinnedLabel = "Pinned",
        emptyText = if (all.isEmpty()) "Join a world or server to choose a Minecraft item icon."
        else "No matching items. Try another name or item ID.",
        baseCell = 25,
        tiles = all,
        current = currentIconId,
        pinnedIds = { config().pinnedBlockIcons.orEmpty().map { it.trim() }.filter { it.isNotEmpty() && it != WaypointIcons.DEFAULT_BLOCK_ICON_ID } },
        canPin = { it != WaypointIcons.DEFAULT_BLOCK_ICON_ID },
        alwaysFirst = DEFAULT_TILE.takeIf { all.isNotEmpty() },
        togglePin = { id ->
            val cfg = config()
            if (cfg.pinnedBlockIcons == null) cfg.pinnedBlockIcons = ArrayList()
            PinnedItems.toggle(cfg.pinnedBlockIcons, id, PIN_LIMIT)
            WaypointsClient.saveConfig()
        },
        onPick = onPick,
        onDismiss = onDismiss,
        extraControls = null,
    ) { tile, modifier ->
        // Classic draws each item with the game's item renderer (3D blocks); McItemIcon does the same.
        BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
            PickerItemIcon(tile.id, minOf(maxWidth, maxHeight))
        }
    }
}

@Composable
private fun PickerItemIcon(id: String, side: Dp) {
    // Classic redraws the Default Block tile every frame, so it steps through its sample blocks
    // once a second; tick the shown block at the same moments.
    val shown by produceState(WaypointIcons.defaultBlockPreviewIconId(), id) {
        if (id != WaypointIcons.DEFAULT_BLOCK_ICON_ID) return@produceState
        while (true) {
            delay(1000L - System.currentTimeMillis() % 1000L)
            value = WaypointIcons.defaultBlockPreviewIconId()
        }
    }
    val iconId = if (id == WaypointIcons.DEFAULT_BLOCK_ICON_ID) shown else id
    McItemIcon(WaypointIcons.stack(iconId), Modifier.size(side), size = side)
}

/**
 * Classic custom icon picker (images in the custom icons folder): search, favorites, zoom,
 * Open folder, Refresh. Files are added by dropping them into the folder or importing a path.
 * [onPick] receives the file name.
 */
@Composable
internal fun CustomIconPickerPopup(currentFilename: String?, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    var revision by remember { mutableIntStateOf(0) }
    val files = remember(revision) { CustomIcons.listAvailable().map { IconTile(it, it, it.lowercase(Locale.ROOT)) } }
    var importPath by remember { mutableStateOf("") }
    var importNote by remember { mutableStateOf<String?>(null) }
    var imported by remember { mutableStateOf<String?>(null) }
    fun runImport() {
        val name = importIcon(importPath)
        importNote = if (name != null) "Imported $name" else "Could not import that file"
        if (name != null) {
            importPath = ""
            imported = name
            revision++
        }
    }
    IconGridDialog(
        title = "Choose Custom Icon",
        searchHint = "Search files (Enter selects first match)...",
        allHeader = "All Images",
        pinLabels = "Favorite" to "Unfavorite",
        pinnedLabel = "Favorites",
        emptyText = if (files.isEmpty()) "Drag image files into the custom icons folder, or use Import." else "No matches.",
        baseCell = 32,
        tiles = files,
        current = imported ?: currentFilename,
        reveal = imported,
        pinnedIds = { config().pinnedCustomIcons.orEmpty().map { it.trim() }.filter { it.isNotEmpty() } },
        canPin = { true },
        alwaysFirst = null,
        togglePin = { name ->
            val cfg = config()
            if (cfg.pinnedCustomIcons == null) cfg.pinnedCustomIcons = ArrayList()
            PinnedItems.toggle(cfg.pinnedCustomIcons, name, PIN_LIMIT)
            WaypointsClient.saveConfig()
        },
        onPick = onPick,
        onDismiss = onDismiss,
        toolbar = {
            TextButton("Open folder", { ModPaths.openCustomIconsInExplorer() })
            TextButton("Refresh", {
                CustomIcons.invalidateAll()
                invalidateCustomIconImages()
                revision++
            })
        },
        extraControls = {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PolyTheme.current.spacing.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextField(
                    importPath,
                    { importPath = it; importNote = null },
                    Modifier.weight(1f),
                    placeholder = "Path of an image to import (png, jpg, bmp, gif, tga)",
                    onSubmit = ::runImport,
                )
                TextButton("Import", ::runImport, enabled = importPath.isNotBlank())
            }
            importNote?.let { Text(it, color = PolyTheme.current.textColorSecondary, style = PolyTheme.typography.caption) }
        },
    ) { tile, modifier -> PickerCustomIconImage(tile.id, revision, modifier) }
}

/** Copies an image into the custom icons folder like the classic file drop; returns its saved name. */
private fun importIcon(rawPath: String): String? = runCatching {
    val src = Path.of(rawPath.trim().trim('"'))
    val name = CustomIconFiles.importImage(src, ModPaths.ensureCustomIconsDir()) ?: return@runCatching null
    CustomIcons.invalidate(name)
    invalidateCustomIconImages()
    name
}.getOrNull()

@Composable
private fun IconGridDialog(
    title: String,
    searchHint: String,
    allHeader: String,
    pinLabels: Pair<String, String>,
    pinnedLabel: String,
    emptyText: String,
    baseCell: Int,
    tiles: List<IconTile>,
    current: String?,
    reveal: String? = null,
    pinnedIds: () -> List<String>,
    canPin: (String) -> Boolean,
    alwaysFirst: IconTile?,
    togglePin: (String) -> Unit,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
    toolbar: (@Composable () -> Unit)? = null,
    extraControls: (@Composable () -> Unit)?,
    image: @Composable (IconTile, Modifier) -> Unit,
) {
    val theme = PolyTheme.current
    var query by remember { mutableStateOf("") }
    var zoom by remember { mutableStateOf(1.0f) }
    var pinRevision by remember { mutableIntStateOf(0) }

    val pinned = remember(pinRevision, tiles) { pinnedIds() }
    val byId = remember(tiles) { tiles.associateBy { it.id } }
    val q = query.trim().lowercase(Locale.ROOT)
    val ordered = remember(q, pinned, tiles) {
        val terms = q.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val matches: (IconTile) -> Boolean = { tile -> terms.all { tile.searchLower.contains(it) } }
        val pinnedSet = pinned.toHashSet()
        val top = ArrayList<IconTile>()
        if (alwaysFirst != null && matches(alwaysFirst)) top += alwaysFirst
        pinned.forEach { id -> byId[id]?.takeIf(matches)?.let(top::add) }
        top + tiles.filter { it.id !in pinnedSet && it.id != alwaysFirst?.id && matches(it) }
    }
    val topIds = remember(pinned) { buildSet { alwaysFirst?.let { add(it.id) }; addAll(pinned) } }

    fun pick(id: String) {
        onPick(id)
        onDismiss()
    }

    // Classic panel: 620x420 units, at most the screen less 24; the grid fills it below the
    // header, search row and Back button (94 units), and each item is inset 2 units in its cell.
    val picker = rememberPickerScale()
    val panelW = minOf(620f, maxOf(220f, picker.widthUnits - 24f))
    val panelH = minOf(420f, maxOf(180f, picker.heightUnits - 24f))
    val cell = picker.dp(Math.round(baseCell * zoom).coerceAtLeast(8).toFloat())
    val gap = theme.spacing.l
    val tileSize = (cell - gap).coerceAtLeast(8.dp)
    ModalDialog(
        onDismiss = onDismiss,
        width = picker.dp(panelW).coerceAtMost(windowDp() * 0.96f),
        title = { Text(title, style = PolyTheme.typography.titleLarge) },
        scrollBody = false,
        buttons = { TextButton("Back", onDismiss, style = ControlStyle.Secondary) },
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(theme.spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SearchField(
                query,
                { query = it },
                Modifier.weight(1f),
                placeholder = searchHint,
                onSubmit = { if (q.isNotEmpty()) ordered.firstOrNull()?.let { pick(it.id) } },
            )
            toolbar?.invoke()
            Select(zoom, ZOOMS, { zoom = it }, Modifier.width(96.dp).zoomWheel(false, { zoom }) { zoom = it }, label = { "${Math.round(it * 100)}%" },
                // Wheel zoom lands between the presets; show its value like the classic button does.
                placeholder = "${Math.round(zoom * 100)}%", size = ControlSize.Large, contentDescription = "Zoom",
            )
        }
        extraControls?.invoke()
        if (ordered.isEmpty()) {
            Box(Modifier.fillMaxWidth().height(picker.dp(panelH - 94f)), contentAlignment = Alignment.Center) {
                Text(emptyText, color = theme.textColorSecondary)
            }
        } else {
            // Keep the scroll position, but discard CardGrid's placement animations when zoom reflows the rows.
            val gridState = rememberLazyGridState()
            LaunchedEffect(reveal) {
                val index = ordered.indexOfFirst { it.id == reveal }
                // Each group starts with a header, which is a grid entry of its own.
                if (index >= 0) gridState.scrollToItem(index + ordered.take(index + 1).distinctBy { it.id in topIds }.size)
            }
            key(tileSize) {
                CardGrid(
                    items = ordered,
                    key = { it.id },
                    modifier = Modifier.fillMaxWidth().height(picker.dp(panelH - 94f)).zoomWheel(true, { zoom }) { zoom = it },
                    // CardGrid puts spacing.l between cells; shrink each tile by it so tile plus gap is the
                    // classic cell, giving classic's column count and pitch.
                    minCellWidth = tileSize,
                    state = gridState,
                    group = { if (it.id in topIds) pinnedLabel else allHeader },
                ) { tile ->
                    val isPinned = tile.id in pinned
                    TooltipBox(tile.label + if (isPinned) " (Pinned)" else "") {
                        Box(
                            Modifier.size(tileSize)
                                .selectableCard(tile.id == current, { pick(tile.id) }, tile.label)
                                .contextMenu(enabled = canPin(tile.id)) {
                                    listOf(
                                        MenuAction(if (isPinned) pinLabels.second else pinLabels.first, {
                                            togglePin(tile.id)
                                            pinRevision++
                                        }),
                                    )
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            image(tile, Modifier.fillMaxSize().padding(((picker.dp(4f) - gap) / 2).coerceAtLeast(0.dp)))
                        }
                    }
                }
            }
        }
    }
}
