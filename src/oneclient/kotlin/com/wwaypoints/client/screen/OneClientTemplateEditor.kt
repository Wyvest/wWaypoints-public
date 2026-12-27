package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wwaypoints.WaypointsClient
import com.wwaypoints.client.WaypointTemplates
import kotlinx.coroutines.delay
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import org.polyfrost.design.ui.components.Confirm
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.popupSurface
import org.polyfrost.design.ui.theme.PolyTheme
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.Path
import org.lwjgl.glfw.GLFW

// The OneClient-native Template Editor (classic `TemplateEditorScreen`): the template rows, the
// footer (hint or status, Import, Done) and the import dialog. Every action calls the same Java
// code the classic screen calls (WaypointTemplates, WaypointsClient, TemplateImportExportService).

/** Classic status colors: muted text, saved/imported, failed, and the "drop a .wtemplate" hint. */
internal enum class TemplateStatusTone { MUTED, SUCCESS, ERROR, WARNING }

/** State shared by the editor body, its rows and its dialogs. */
internal class TemplateEditorUi(
    val classicParent: Screen?,
    private val onApplied: Runnable?,
    private val placement: java.util.function.Consumer<WaypointTemplates.Template>?,
    val close: () -> Unit,
) {
    var status by mutableStateOf("")
    var statusTone by mutableStateOf(TemplateStatusTone.MUTED)
    var statusId by mutableStateOf(0)
    var selectedName by mutableStateOf<String?>(null)
    var editingName by mutableStateOf<String?>(null)
        private set
    /** The open rename field's text, kept here so any action can save it first. */
    var renameDraft by mutableStateOf("")
    var importOpen by mutableStateOf(false)
    /** A delete confirmation is showing; Delete must not queue another. */
    var confirming by mutableStateOf(false)
    /** Name to scroll into view after an import or rename. */
    var revealName by mutableStateOf<String?>(null)

    fun templates(): List<WaypointTemplates.Template> = WaypointTemplates.all().filterNotNull()

    fun say(text: String?, tone: TemplateStatusTone = TemplateStatusTone.MUTED) {
        if (text.isNullOrBlank()) return
        status = text
        statusTone = tone
        statusId++
    }

    fun changed() = OneClientPages.changed()

    fun select(template: WaypointTemplates.Template?) {
        selectedName = template?.name
    }

    fun selected(): WaypointTemplates.Template? {
        val name = selectedName ?: return null
        return templates().firstOrNull { it.name == name }
    }

    /** `applySelected`: places the template at the player, or reports that it is blocked. */
    fun apply(template: WaypointTemplates.Template) {
        select(template)
        if (placement != null) {
            close()
            placement.accept(template)
            return
        }
        if (WaypointsClient.applyTemplate(template)) {
            val name = template.name ?: "Template"
            say("Template applied: $name")
            (classicParent as? WaypointListScreen)?.showStatusToast("Template applied: $name")
            onApplied?.run()
            close()
        } else {
            say("Cannot apply template: waypoints in the way")
        }
    }

    /** `deleteSelected`: the classic "Delete template?" confirmation, then the store delete. */
    fun delete(template: WaypointTemplates.Template?) {
        commitRename()
        val name = template?.name ?: return
        select(template)
        if (confirming) return
        confirming = true
        Confirm.ask(
            "Delete template?",
            "This cannot be undone.",
            "Delete",
            {
                confirming = false
                WaypointTemplates.deleteTemplate(name)
                if (selectedName == name) selectedName = null
                changed()
            },
            ControlStyle.Danger,
            "trash",
            {
                confirming = false
                changed()
            },
        )
    }

    fun beginRename(template: WaypointTemplates.Template) {
        val name = template.name?.takeIf { it.isNotBlank() } ?: return
        commitRename()
        select(template)
        renameDraft = name
        editingName = name
    }

    /**
     * `commitInlineRename`: saves the open rename (a blank value keeps the old name). Every
     * action and closing the window run it first, so a typed name is never lost.
     */
    fun commitRename() {
        val oldName = editingName ?: return
        editingName = null
        val trimmed = renameDraft.trim()
        if (trimmed.isNotEmpty()) {
            WaypointTemplates.renameTemplate(oldName, trimmed)
            selectByName(trimmed)
        }
        changed()
    }

    fun cancelRename() {
        editingName = null
    }

    fun selectByName(name: String?) {
        if (name.isNullOrBlank()) return
        val match = templates().firstOrNull { it.name != null && it.name.equals(name, ignoreCase = true) } ?: return
        selectedName = match.name
        revealName = match.name
    }

    fun move(name: String, index: Int) {
        WaypointTemplates.moveTemplateToIndex(name, index)
        selectByName(name)
        changed()
    }

    /** `TemplateLibraryImportExport.exportTemplate`: native save dialog off the render thread. */
    fun export(template: WaypointTemplates.Template) {
        select(template)
        val json = TemplateImportExportService.buildTemplateExportJson(template)
        val defaultFile = TemplateImportExportService.defaultTemplateExportFileName(template)
        say("Opening save dialog...")
        val mc = Minecraft.getInstance()
        Thread({
            TemplateImportExportService.syncLastNativeDialogDirFromConfig()
            val chosen = TemplateImportExportService.openTemplateFileDialog("Export Template", TemplateImportExportService.SAVE, defaultFile)
            mc.execute {
                if (!chosen.isPicked) {
                    say("Export canceled.")
                    return@execute
                }
                val target = ExportFileUtil.saveTarget(chosen, TemplateImportExportService.EXTENSION)
                val out = target.path()
                TemplateImportExportService.persistLastImportExportDir(out)
                try {
                    ExportFileUtil.writeText(target, json ?: "")
                    say("Saved: ${out.fileName}", TemplateStatusTone.SUCCESS)
                } catch (_: FileAlreadyExistsException) {
                    say(ExportFileUtil.alreadyExistsMessage(out), TemplateStatusTone.ERROR)
                } catch (_: Exception) {
                    say("Template export failed.", TemplateStatusTone.ERROR)
                }
            }
        }, "wwaypoints-template-export-dialog").start()
    }

    /** `browseImportTemplate`: native open dialog off the render thread. */
    fun browseImport() {
        say("Opening import dialog...")
        val mc = Minecraft.getInstance()
        Thread({
            TemplateImportExportService.syncLastNativeDialogDirFromConfig()
            val chosen = TemplateImportExportService.openTemplateFileDialog("Import Template", TemplateImportExportService.LOAD, "").path()
            mc.execute {
                if (chosen == null) say("Import canceled.") else importPath(chosen)
            }
        }, "wwaypoints-template-import-dialog").start()
    }

    /** `importTemplatePath`: validates the file, imports it and selects the new template. */
    fun importPath(path: Path?) {
        if (path == null) {
            say("Import canceled.")
            return
        }
        if (!Files.isRegularFile(path) || !ExportFileUtil.hasExtension(path.fileName.toString(), TemplateImportExportService.EXTENSION)) {
            say("Drop a .wtemplate file to import.", TemplateStatusTone.WARNING)
            return
        }
        TemplateImportExportService.persistLastImportExportDir(path)
        try {
            val imported = TemplateImportExportService.importTemplateFile(path)
            if (imported.isNullOrBlank()) {
                say("Template import failed.", TemplateStatusTone.ERROR)
                return
            }
            say("Imported: $imported", TemplateStatusTone.SUCCESS)
            importOpen = false
            changed()
            selectByName(imported)
        } catch (_: Exception) {
            say("Template import failed.", TemplateStatusTone.ERROR)
        }
    }

    /** `onFilesDrop`: the first .wtemplate file among the dropped paths. */
    fun filesDropped(paths: List<Path>?) {
        val match = paths?.firstOrNull {
            Files.isRegularFile(it) && ExportFileUtil.hasExtension(it.fileName.toString(), TemplateImportExportService.EXTENSION)
        }
        if (match == null) say("Drop a .wtemplate file to import.", TemplateStatusTone.WARNING)
        else importPath(match)
    }
}

/** The Template Editor as its own window, at the classic panel size. */
internal class OneClientTemplateEditorWindow(
    previous: Screen?,
    private val classicParent: Screen?,
    private val onApplied: Runnable?,
    private val initialSelection: String? = null,
    private val placement: java.util.function.Consumer<WaypointTemplates.Template>? = null,
) : OneClientWindowScreen("Templates", previous) {
    private var ui: TemplateEditorUi? = null

    override fun classicSize(layoutWidth: Int, layoutHeight: Int): Pair<Int, Int> = templateEditorUnits()

    /** Same classic proportions as the Preset Library, whose panel and rows classic shares. */
    override fun dpPerClassicUnit(classicWidth: Int, classicHeight: Int): Float = libraryDpPerUnit(classicWidth, classicHeight)

    @Composable
    override fun subtitle(): String = "Manage, reorder, and share your templates."

    @Composable
    override fun ColumnScope.Body() {
        val state = remember {
            TemplateEditorUi(classicParent, onApplied, placement, ::dismiss).also {
                ui = it
                // Opened from a template row's Edit: select that template and scroll it into view.
                it.selectedName = initialSelection
                it.revealName = initialSelection
            }
        }
        TemplateEditorBody(state, Modifier.weight(1f))
    }

    override fun handleKeyPressed(keyCode: Int, modifiers: Int): Boolean {
        val state = ui
        // Delete removes the selected template (with confirmation) when no field is renaming.
        if (keyCode == GLFW.GLFW_KEY_DELETE && state != null && state.editingName == null && !state.importOpen && !state.confirming) {
            state.selected()?.let { state.delete(it) }
            return true
        }
        return super.handleKeyPressed(keyCode, modifiers)
    }

    override fun removed() {
        // Classic closing (Done or the close button) saves an open rename first.
        ui?.commitRename()
        super.removed()
    }

    override fun onFilesDrop(paths: List<Path>) {
        val state = ui ?: return
        Minecraft.getInstance().execute { state.filesDropped(paths) }
    }
}

@Composable
private fun TemplateEditorBody(ui: TemplateEditorUi, modifier: Modifier) {
    val spacing = PolyTheme.current.spacing
    LaunchedEffect(ui.statusId) {
        if (ui.status.isNotEmpty()) {
            val id = ui.statusId
            delay(2400)
            if (id == ui.statusId) ui.status = ""
        }
    }
    // One box, so the import dialog never adds a gap to the window's spaced column.
    Box(modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(spacing.m)) {
            Box(Modifier.fillMaxWidth().weight(1f)) {
                TemplateRows(ui, Modifier.fillMaxSize())
                // The classic status toast sits centered at the top of the list.
                if (ui.status.isNotEmpty()) {
                    Text(
                        ui.status,
                        Modifier.align(Alignment.TopCenter).popupSurface().padding(horizontal = spacing.m, vertical = spacing.xs),
                        color = statusColor(ui.statusTone), style = PolyTheme.typography.small, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, legacyFormatting = false,
                    )
                }
            }
            TemplateFooter(ui)
        }
        if (ui.importOpen) TemplateImportDialog(ui)
    }
}

@Composable
private fun TemplateFooter(ui: TemplateEditorUi) {
    val theme = PolyTheme.current
    // Classic layout: the hint on its own line, then Import and Done at the bottom right.
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(theme.spacing.s)) {
        // The hint gives way to the status toast, as in the classic footer.
        Text(
            if (ui.status.isEmpty()) "Drag and drop to reorder templates." else "",
            color = theme.mutedText, style = PolyTheme.typography.small, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(theme.spacing.m, Alignment.End)) {
            TextButton("Import", { ui.commitRename(); ui.importOpen = true }, leading = { Icon(OneClientIcons.DOWNLOAD, null, Modifier.size(16.dp)) })
            TextButton("Done", { ui.commitRename(); ui.close() })
        }
    }
}

@Composable
internal fun statusColor(tone: TemplateStatusTone): Color {
    val theme = PolyTheme.current
    return when (tone) {
        TemplateStatusTone.MUTED -> theme.textColorSecondary
        TemplateStatusTone.SUCCESS -> theme.success
        TemplateStatusTone.ERROR -> theme.error
        TemplateStatusTone.WARNING -> theme.warning
    }
}
