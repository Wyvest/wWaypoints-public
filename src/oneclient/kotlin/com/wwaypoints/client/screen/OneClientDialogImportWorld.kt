package com.wwaypoints.client.screen

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.google.gson.JsonObject
import com.wwaypoints.WaypointsClient
import com.wwaypoints.client.LanWorldSession
import com.wwaypoints.client.ModPaths
import com.wwaypoints.client.WaypointSaveCatalog
import com.wwaypoints.client.WaypointSaveManagement
import com.wwaypoints.client.WaypointStorage
import com.wwaypoints.client.compat.ClientScreenCompat
import kotlinx.coroutines.delay
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.screens.Screen
import org.lwjgl.glfw.GLFW
import org.polyfrost.design.ui.components.ConfirmDialog
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Divider
import org.polyfrost.design.ui.components.EmptyState
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.SectionHeader
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextPromptDialog
import org.polyfrost.design.ui.components.selectableRow
import org.polyfrost.design.ui.theme.PolyTheme
import org.slf4j.LoggerFactory

/**
 * Native "Import saved waypoints" / "Saved waypoints" window (classic [ImportFromWorldScreen]):
 * saves grouped by world kind, keyboard and mouse selection, import into the current world with
 * add/override and overlap decisions, and (when managing) rename label, delete save and the LAN
 * save choices. Every action calls the same services as the classic screen.
 */
internal class OneClientImportWorldWindow(
    classic: ImportFromWorldScreen,
    private val behind: Screen? = ClientScreenCompat.screen(Minecraft.getInstance()),
) : OneClientWindowScreen(
    if (classic.classicField<Boolean>("manage") == true) "Saved waypoints" else "Import saved waypoints",
    behind ?: classic.classicField<Screen>("parent"),
    "upload",
) {
    private val manage: Boolean = classic.classicField("manage") ?: false
    private val lanSession: LanWorldSession.Token? = classic.classicField("lanSession")
    private val backdrop = ParentBackdrop(behind, this)

    private sealed interface Row {
        data class Header(val text: String) : Row
        data class Entry(val save: WaypointSaveCatalog.Save) : Row
    }

    private sealed interface Pending {
        data class Rename(val save: WaypointSaveCatalog.Save) : Pending
        data class Delete(val save: WaypointSaveCatalog.Save) : Pending
        data class Lan(val create: Boolean, val save: WaypointSaveCatalog.Save?) : Pending
        data class ImportChoice(val world: JsonObject, val target: String) : Pending
        data class Overlap(val world: JsonObject, val target: String) : Pending
    }

    private var rows by mutableStateOf<List<Row>>(emptyList())
    private var catalogError by mutableStateOf<String?>(null)
    private var selectedKey by mutableStateOf<String?>(null)
    private var status by mutableStateOf<String?>(null)
    private var pending by mutableStateOf<Pending?>(null)
    private var statusTick = 0

    init {
        reload()
    }

    override val underlay: ((GuiGraphics) -> Unit)? get() = backdrop.underlay()

    override fun init() {
        super.init()
        backdrop.release()
    }

    private fun keyOf(save: WaypointSaveCatalog.Save) = save.directory().toString()

    private fun entries() = rows.filterIsInstance<Row.Entry>()

    private fun selected(): WaypointSaveCatalog.Save? = entries().firstOrNull { keyOf(it.save) == selectedKey }?.save

    /** Classic `rebuildRows`: flush the active world, list the saves grouped by kind. */
    private fun reload() {
        val result = ArrayList<Row>()
        catalogError = null
        try {
            if (Minecraft.getInstance().level != null && WaypointStorage.getActiveLocation() != null) {
                WaypointsClient.saveWaypoints()
                WaypointStorage.flushPendingSaves()
            }
            val saves = WaypointSaveCatalog.list()
            for (kind in ModPaths.WorldKind.values()) {
                val group = saves.filter { it.kind() == kind }
                if (group.isEmpty()) continue
                result.add(Row.Header(kind.folderName()))
                group.forEach { result.add(Row.Entry(it)) }
            }
        } catch (failure: java.io.IOException) {
            catalogError = "Could not read saved waypoints"
            LoggerFactory.getLogger("wwaypoints").warn("Could not list saved waypoint worlds", failure)
        }
        rows = result
        if (selectedKey != null && entries().none { keyOf(it.save) == selectedKey }) selectedKey = null
    }

    private fun flash(message: String?) {
        status = message
        statusTick++
    }

    override fun classicSize(layoutWidth: Int, layoutHeight: Int): Pair<Int, Int> {
        val rowsHeight = rows.fold(0) { sum, row -> sum + if (row is Row.Header) 22 else 38 } + if (rows.isEmpty()) 0 else 6
        val floor = if (rows.isEmpty()) 180 else 240
        val w = maxOf(320, minOf(layoutWidth - 24, 540))
        val h = minOf(layoutHeight - 24, maxOf(floor, minOf(380, 156 + rowsHeight + if (manage) 30 else 0)))
        return w to maxOf(floor, h)
    }

    private fun closeToParent() = ScreenPopupHost.closeTo(behind)

    @Composable
    override fun subtitle(): String? = when {
        rows.isEmpty() -> null
        manage -> "Waypoint saves only. Your Minecraft worlds are unaffected."
        else -> ImportUiChrome.destination()
    }

    override fun handleKeyPressed(key: Int, modifiers: Int): Boolean {
        if (pending == null && (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN)) {
            val list = entries()
            if (list.isNotEmpty()) {
                val index = list.indexOfFirst { keyOf(it.save) == selectedKey }
                val next = (index + if (key == GLFW.GLFW_KEY_DOWN) 1 else -1).coerceIn(0, list.size - 1)
                selectedKey = keyOf(list[next].save)
            }
            return true
        }
        return super.handleKeyPressed(key, modifiers)
    }

    @Composable
    override fun ColumnScope.Body() {
        val theme = PolyTheme.current
        val spacing = theme.spacing
        val save = selected()
        val hasSaves = entries().isNotEmpty()
        LaunchedEffect(statusTick) {
            if (status != null) {
                val tick = statusTick
                delay(4000)
                if (tick == statusTick) status = null
            }
        }
        SaveList(Modifier.weight(1f).fillMaxWidth())
        status?.let { Text(it, color = theme.textColorSecondary, style = PolyTheme.typography.small, legacyFormatting = false) }
        Divider()
        if (manage && hasSaves) {
            val lan = LanWorldSession.current(lanSession, Minecraft.getInstance())
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.s)) {
                TextButton("Rename label", { renameSave() }, Modifier.weight(1f), enabled = save != null, fillWidth = true)
                TextButton("Delete save", { deleteSave() }, Modifier.weight(1f), enabled = save != null, fillWidth = true)
                if (lan) {
                    TextButton("Use for LAN", { selectLanSave(false) }, Modifier.weight(1f), enabled = save != null, fillWidth = true)
                    TextButton("New LAN save", { selectLanSave(true) }, Modifier.weight(1f), fillWidth = true)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.s), verticalAlignment = Alignment.CenterVertically) {
            TextButton("Close", ::closeToParent)
            TextButton(if (catalogError == null) "Refresh" else "Retry", { reload() })
            androidx.compose.foundation.layout.Box(Modifier.weight(1f))
            if (hasSaves) {
                val canImport = save != null && save.waypointCount() > 0 && Minecraft.getInstance().level != null
                TextButton("Import selected save", { openImportChoice() }, style = ControlStyle.Primary, enabled = canImport)
            }
        }
        Dialogs()
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    private fun SaveList(modifier: Modifier) {
        val theme = PolyTheme.current
        if (entries().isEmpty()) {
            EmptyState(
                if (catalogError == null) "No saved waypoints yet" else catalogError!!,
                modifier, icon = "folder",
                text = if (catalogError == null) {
                    "Worlds and servers appear here after you save waypoints in them. Use Refresh to check again."
                } else {
                    "Check that your waypoint files are accessible, then choose Retry."
                },
            )
            return
        }
        ScrollContainer(rememberScrollState(), modifier) {
            Column(Modifier.fillMaxWidth().padding(theme.spacing.xs), verticalArrangement = Arrangement.spacedBy(theme.spacing.xs)) {
                rows.forEach { row ->
                    when (row) {
                        is Row.Header -> SectionHeader(row.text)
                        is Row.Entry -> {
                            val key = keyOf(row.save)
                            val requester = remember(key) { BringIntoViewRequester() }
                            val isSelected = key == selectedKey
                            LaunchedEffect(isSelected) { if (isSelected) runCatching { requester.bringIntoView() } }
                            EntryRow(row.save, isSelected, Modifier.bringIntoViewRequester(requester)) { selectedKey = key }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun EntryRow(save: WaypointSaveCatalog.Save, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
        val theme = PolyTheme.current
        val count = save.waypointCount()
        Row(
            modifier.fillMaxWidth().selectableRow(selected, onClick, save.title() ?: "").padding(theme.spacing.m),
            horizontalArrangement = Arrangement.spacedBy(theme.spacing.m),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(save.title() ?: "", color = theme.textColor, maxLines = 1, legacyFormatting = false)
                Text(save.subtitle() ?: "", color = theme.textColorSecondary, style = PolyTheme.typography.small, maxLines = 1, legacyFormatting = false)
            }
            Text("$count waypoint" + if (count == 1) "" else "s", color = theme.textColorSecondary, legacyFormatting = false)
        }
    }

    // --- actions, one-to-one with the classic screen ------------------------------------------

    private fun renameSave() {
        val save = selected()
        if (save == null) { flash("Select a save first."); return }
        pending = Pending.Rename(save)
    }

    private fun deleteSave() {
        val save = selected()
        if (save == null) { flash("Select a save first."); return }
        pending = Pending.Delete(save)
    }

    private fun selectLanSave(create: Boolean) {
        val save = selected()
        if (!create && save == null) { flash("Select a server save first."); return }
        if (!create && (save!!.kind() != ModPaths.WorldKind.SERVER ||
                save.directory() != ModPaths.worldDir(ModPaths.WorldKind.SERVER, save.worldId()).toAbsolutePath().normalize())
        ) {
            flash("Use Import to copy waypoints from this save.")
            return
        }
        pending = Pending.Lan(create, save)
    }

    private fun openImportChoice() {
        val save = selected()
        if (save == null) { flash("Select a world/server first."); return }
        val currentWorldId = WaypointsClient.getCurrentWorldId()
        if (currentWorldId == null || currentWorldId.isBlank()) { flash("Join a world/server first."); return }
        if (Minecraft.getInstance().level == null || WaypointStorage.getActiveLocation() == null) {
            flash("Join a world/server first.")
            return
        }
        val world: JsonObject? = try {
            WaypointSaveCatalog.export(save)
        } catch (failure: java.io.IOException) {
            flash("Could not read this save. Check the game log.")
            LoggerFactory.getLogger("wwaypoints").warn("Could not import saved waypoint world", failure)
            return
        }
        if (world == null || !world.has("dimensions") || !world.get("dimensions").isJsonObject ||
            world.getAsJsonObject("dimensions").size() <= 0
        ) {
            flash("No waypoint data found.")
            return
        }
        pending = Pending.ImportChoice(world, ImportExportDataService.currentWorldOrServerLabel(Minecraft.getInstance()))
    }

    private fun count(value: Int) = value.toString() + if (value == 1) " waypoint" else " waypoints"

    private fun finishImport(imported: Int) {
        flash(if (imported >= 0) "Import complete (${count(imported)})." else "Import failed.")
        pending = null
    }

    private fun importOverride(world: JsonObject) {
        val imported = ImportExportDataService.applyImportSingleWorldOverrideCurrent(world)
        flash(if (imported < 0) "Import failed." else "Import complete (${count(imported)}).")
        pending = null
    }

    private fun importAdd(world: JsonObject) {
        val currentWorldId = WaypointsClient.getCurrentWorldId()
        if (currentWorldId == null || currentWorldId.isBlank()) {
            flash("Join a world/server first.")
            pending = null
            return
        }
        val dims = if (world.has("dimensions") && world.get("dimensions").isJsonObject) world.getAsJsonObject("dimensions") else JsonObject()
        if (!ImportExportDataService.hasAnyOverlapsWithCurrentWorld(dims, currentWorldId)) {
            finishImport(ImportExportDataService.applyImportSingleWorldAddToCurrent(world, MergeConflictPolicy.KEEP_CURRENT))
            return
        }
        pending = Pending.Overlap(world, ImportExportDataService.currentWorldOrServerLabel(Minecraft.getInstance()))
    }

    @Composable
    private fun Dialogs() {
        when (val dialog = pending) {
            null -> Unit
            is Pending.Rename -> TextPromptDialog(
                "Rename save label", dialog.save.title() ?: "",
                onConfirm = { label ->
                    try {
                        WaypointSaveManagement.rename(dialog.save, label)
                        reload()
                        flash("Save label updated.")
                    } catch (failure: java.io.IOException) {
                        flash(failure.message)
                    }
                    pending = null
                },
                onDismiss = { pending = null },
                confirmLabel = "Confirm", maxLength = 64,
            )
            is Pending.Delete -> ConfirmDialog(
                "Delete waypoint save?",
                "Remove \"${dialog.save.title()}\" from saved waypoints? A recovery copy is kept in Deleted Saves. The Minecraft world is unaffected.",
                "Delete save",
                onConfirm = {
                    val active = WaypointStorage.getActiveLocation()
                    try {
                        WaypointStorage.flushPendingSaves()
                        WaypointSaveManagement.archive(dialog.save, if (active == null) null else ModPaths.worldDir(active.kind(), active.safeName()))
                        reload()
                        flash("Waypoint save deleted; recovery copy retained.")
                    } catch (failure: java.io.IOException) {
                        flash(failure.message)
                    }
                    pending = null
                },
                onDismiss = { pending = null },
                danger = true,
            )
            is Pending.Lan -> ConfirmDialog(
                "LAN waypoint save",
                if (dialog.create) "Start a separate waypoint save for this LAN world? The previous save remains available."
                else "Use \"${dialog.save?.title()}\" whenever this LAN world is recognized? The current save remains available.",
                "Confirm",
                onConfirm = {
                    try {
                        LanWorldSession.select(lanSession, if (dialog.create) null else dialog.save?.worldId())
                        val settings = SettingsScreen(null)
                        settings.page = SettingsScreen.Page.IMPORT
                        settings.importSubTab = 0
                        Minecraft.getInstance().setScreen(settings)
                    } catch (failure: java.io.IOException) {
                        flash(failure.message)
                        pending = null
                    }
                },
                onDismiss = { pending = null },
                danger = true,
            )
            is Pending.ImportChoice -> DecisionDialog(
                "Would you like to add to ${dialog.target} or override it?",
                listOf(
                    DecisionChoice("Add to ${dialog.target}", true) { importAdd(dialog.world) },
                    DecisionChoice("Override ${dialog.target}", false) { importOverride(dialog.world) },
                ),
                DecisionChoice("Cancel", false) { pending = null },
                onEscape = { pending = null },
            )
            is Pending.Overlap -> DecisionDialog(
                "Some waypoints will overlap in ${dialog.target}. What would you like to do?",
                listOf(
                    DecisionChoice("Keep Existing", true) {
                        finishImport(ImportExportDataService.applyImportSingleWorldAddToCurrent(dialog.world, MergeConflictPolicy.KEEP_CURRENT))
                    },
                    DecisionChoice("Override Existing", false) {
                        finishImport(ImportExportDataService.applyImportSingleWorldAddToCurrent(dialog.world, MergeConflictPolicy.OVERRIDE_CONFLICTS))
                    },
                ),
                DecisionChoice("Cancel", false) { pending = null },
                onEscape = { pending = null },
            )
        }
    }
}
