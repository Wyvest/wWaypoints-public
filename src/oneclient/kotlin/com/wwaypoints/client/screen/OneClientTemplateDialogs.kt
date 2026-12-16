package com.wwaypoints.client.screen

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wwaypoints.client.Waypoint
import com.wwaypoints.client.WaypointTemplates
import com.wwaypoints.client.label.preset.LabelPreset
import com.wwaypoints.client.label.preset.LabelPresetStore
import net.minecraft.client.gui.screens.Screen
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.DialogTitle
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.ModalDialog
import org.polyfrost.design.ui.components.Select
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.theme.PolyTheme

/** The classic import drop zone: drop a .wtemplate anywhere, or browse for one. */
@Composable
internal fun TemplateImportDialog(ui: TemplateEditorUi) {
    val theme = PolyTheme.current
    val spacing = theme.spacing
    val close = { ui.importOpen = false }
    ModalDialog(
        onDismiss = close,
        width = units(390),
        title = { DialogTitle("Import Template") },
        buttons = { TextButton("Cancel", close) },
        scrollBody = false,
    ) {
        Column(
            Modifier.fillMaxWidth().height(170.dp).border(1.dp, theme.borderColor, theme.shapes.medium).padding(spacing.l),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.m, Alignment.CenterVertically),
        ) {
            Icon("down", null, Modifier.size(34.dp), tint = theme.textColor)
            Text("Drag and drop your .wtemplate file here", color = theme.textColor, textAlign = TextAlign.Center)
            Text("or click the button below to browse", color = theme.mutedText, style = PolyTheme.typography.small, textAlign = TextAlign.Center)
            TextButton("Browse File", ui::browseImport, style = ControlStyle.Primary)
        }
        if (ui.status.isNotEmpty()) {
            Text(ui.status, color = statusColor(ui.statusTone), style = PolyTheme.typography.small, maxLines = 2, overflow = TextOverflow.Ellipsis, legacyFormatting = false)
        }
    }
}

internal class OneClientTemplateNameWindow(
    previous: Screen?,
    private val initial: String,
    private val onSubmit: java.util.function.Consumer<String>?,
) : OneClientWindowScreen("Create Template", previous) {
    override val showHeader: Boolean get() = false

    override fun classicSize(layoutWidth: Int, layoutHeight: Int): Pair<Int, Int> = templateModalUnits(360, 160, 140)

    @Composable
    override fun ColumnScope.Body() {
        val spacing = PolyTheme.current.spacing
        var value by remember { mutableStateOf(initial.take(32)) }
        val focus = rememberOpenFocus()
        val submit = {
            val name = value.trim()
            if (name.isNotEmpty()) onSubmit?.accept(name)
            OneClientPages.changed()
            dismiss()
        }
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(spacing.s)) {
            Text("Create Template", Modifier.fillMaxWidth(), color = PolyTheme.current.textColor, style = PolyTheme.typography.title, textAlign = TextAlign.Center)
            Muted("Template name")
            // A classic EditBox keeps its default 32-character limit.
            TextField(value, { value = it }, Modifier.fillMaxWidth().then(focus.modifier), size = ControlSize.Compact, maxLength = 32, focusRequester = focus.requester, onSubmit = { submit() })
            Box(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.s, Alignment.CenterHorizontally)) {
                TextButton("Cancel", ::dismiss, Modifier.width(88.dp), size = ControlSize.Compact)
                TextButton("Save", { submit() }, Modifier.width(88.dp), style = ControlStyle.Primary, size = ControlSize.Compact)
            }
        }
    }
}
