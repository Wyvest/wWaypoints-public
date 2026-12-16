package com.wwaypoints.client.screen

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wwaypoints.WaypointsClient
import com.wwaypoints.client.WaypointIcons
import com.wwaypoints.client.WaypointTemplates
import kotlinx.coroutines.delay
import net.minecraft.client.gui.screens.Screen
import org.polyfrost.compose.minecraft.mc.McItemIcon
import org.polyfrost.design.ui.components.CardBorder
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.EmptyState
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.cardSurface
import org.polyfrost.design.ui.components.popupSurface
import org.polyfrost.design.ui.components.selectableRow
import org.polyfrost.design.ui.theme.PolyTheme

// The OneClient-native "Use Template" picker (classic `TemplatePickerScreen`): a list of
// templates (group icon, name, waypoint count), Cancel and Apply. A double-click applies.

/** Classic rows are 26 layout units tall. */
private val PICKER_ROW_HEIGHT = 26.dp

/** How long the classic list shows a status toast. */
private const val STATUS_MILLIS = 2800L

internal class OneClientTemplatePickerWindow(
    previous: Screen?,
    private val classicParent: Screen?,
    private val onApplied: Runnable?,
) : OneClientWindowScreen("Use Template", previous) {
    /**
     * Message shown over the list. Classic reports a blocked apply on the waypoint list drawn
     * behind its popup; the native list is hidden behind this window, so the picker shows it.
     */
    private val status = mutableStateOf("")
    private val statusId = mutableIntStateOf(0)

    override fun classicSize(layoutWidth: Int, layoutHeight: Int): Pair<Int, Int> = templatePickerUnits()

    @Composable
    override fun ColumnScope.Body() {
        val theme = PolyTheme.current
        val spacing = theme.spacing
        val templates = live { WaypointTemplates.all().filterNotNull() }
        var selectedName by remember { mutableStateOf<String?>(null) }
        val selected = templates.firstOrNull { it.name != null && it.name == selectedName }
        LaunchedEffect(statusId.intValue) {
            val id = statusId.intValue
            delay(STATUS_MILLIS)
            if (id == statusId.intValue) status.value = ""
        }
        Box(Modifier.fillMaxWidth().weight(1f).cardSurface(hoverGlow = false, border = CardBorder.Solid)) {
            if (templates.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(spacing.l), contentAlignment = Alignment.Center) { EmptyState("No templates yet") }
            } else {
                ScrollContainer(rememberScrollState(), Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(spacing.xs)) {
                        templates.forEachIndexed { index, template ->
                            androidx.compose.runtime.key(template.name ?: "#$index") {
                                PickerRow(template, template.name != null && template.name == selectedName,
                                    { selectedName = template.name }, { selectedName = template.name; apply(template) })
                            }
                        }
                    }
                }
            }
            if (status.value.isNotEmpty()) {
                Text(
                    status.value,
                    Modifier.align(Alignment.TopCenter).padding(top = spacing.xs).popupSurface().padding(horizontal = spacing.m, vertical = spacing.xs),
                    color = theme.textColorSecondary, style = PolyTheme.typography.small, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, legacyFormatting = false,
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.s, Alignment.CenterHorizontally)) {
            TextButton("Cancel", ::dismiss, Modifier.width(88.dp))
            TextButton("Apply", { selected?.let(::apply) }, Modifier.width(88.dp), style = ControlStyle.Primary, enabled = selected != null)
        }
    }

    /** `applySelected`: on success toast, run the classic callback and close; otherwise stay open. */
    private fun apply(template: WaypointTemplates.Template) {
        val list = classicParent as? WaypointListScreen
        if (WaypointsClient.applyTemplate(template)) {
            list?.showStatusToast("Template applied: " + (template.name ?: "Template"))
            onApplied?.run()
            OneClientPages.changed()
            dismiss()
        } else {
            val message = "Cannot apply template: waypoints in the way"
            list?.showStatusToast(message)
            status.value = message
            statusId.intValue++
        }
    }
}

@Composable
private fun PickerRow(template: WaypointTemplates.Template, selected: Boolean, onSelect: () -> Unit, onDoubleClick: () -> Unit) {
    val theme = PolyTheme.current
    val spacing = theme.spacing
    val iconId = template.group?.iconId ?: "minecraft:grass_block"
    val count = template.members?.size ?: 0
    var last by remember { mutableStateOf(0L) }
    Row(
        Modifier.fillMaxWidth().height(PICKER_ROW_HEIGHT)
            .pointerInput(template.name) {
                // Observes presses without consuming them, so the row's own selection still runs.
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val now = System.currentTimeMillis()
                    if (now - last <= 450L) {
                        last = 0L
                        onDoubleClick()
                    } else last = now
                }
            }
            .selectableRow(selected, onSelect, template.name ?: "Template")
            .padding(horizontal = spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.m),
    ) {
        McItemIcon(WaypointIcons.stack(iconId), Modifier.size(16.dp), size = 16.dp)
        Text(template.name ?: "Template", Modifier.weight(1f), color = theme.textColor, maxLines = 1, overflow = TextOverflow.Ellipsis, legacyFormatting = false)
        Text("$count wp", color = theme.mutedText, style = PolyTheme.typography.small)
    }
}
