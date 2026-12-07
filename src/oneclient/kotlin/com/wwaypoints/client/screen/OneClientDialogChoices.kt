package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.wwaypoints.WaypointsClient
import com.wwaypoints.client.WaypointMenuNavigation
import com.wwaypoints.client.label.preset.LabelPreset
import com.wwaypoints.client.label.preset.LabelPresetStore
import java.util.function.Consumer
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import org.polyfrost.design.ui.components.Card
import org.polyfrost.design.ui.components.CardBorder
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.Select
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.theme.PolyTheme

/** Classic [ImportDecisionScreen]: a message with one or two stacked choices and Cancel. */
internal class OneClientImportDecisionDialog(
    classic: ImportDecisionScreen,
) : OneClientDialogScreen("Import waypoints", classic.classicField<Screen>("parent")) {
    private val message: String = classic.classicField("message") ?: ""
    private val choices: List<ImportDecisionScreen.Choice> = classic.classicField("primaryChoices") ?: emptyList()
    private val cancelChoice: ImportDecisionScreen.Choice? = classic.classicField("cancelChoice")

    private fun run(choice: ImportDecisionScreen.Choice?) {
        choice?.action()?.run()
    }

    private fun cancel() {
        if (cancelChoice != null) run(cancelChoice) else closeToParent()
    }

    override fun onEscape() = cancel()

    @Composable
    override fun Dialog() {
        DecisionDialog(
            message,
            choices.map { choice -> DecisionChoice(choice.label(), choice.emphasized()) { run(choice) } },
            cancelChoice?.let { choice -> DecisionChoice(choice.label(), false, ::cancel) },
        )
    }
}

/** One button of a decision dialog. */
internal class DecisionChoice(val label: String, val emphasized: Boolean, val action: () -> Unit)

/**
 * Classic import-decision layout: message, one choice at the bottom right or several stacked
 * full-width choices, and Cancel at the bottom left. [onEscape] non-null lets Escape close it.
 */
@Composable
internal fun DecisionDialog(
    message: String,
    choices: List<DecisionChoice>,
    cancel: DecisionChoice?,
    onEscape: (() -> Unit)? = null,
) {
    val stacked = choices.size > 1
    ClassicDialog(
        460, 0, "Import waypoints",
        buttons = {
            cancel?.let { TextButton(it.label, it.action) }
            Box(Modifier.weight(1f))
            if (!stacked) choices.firstOrNull()?.let { choice ->
                TextButton(choice.label, choice.action, style = ControlStyle.Primary)
            }
        },
        onEscape = onEscape,
    ) {
        Text(message, color = PolyTheme.current.textColor, legacyFormatting = false)
        if (stacked) choices.forEach { choice ->
            TextButton(
                choice.label, choice.action, Modifier.fillMaxWidth(),
                style = if (choice.emphasized) ControlStyle.Primary else ControlStyle.Secondary,
                fillWidth = true,
            )
        }
    }
}

/** Classic [CreateExitConfirmScreen]: leaving while creating a waypoint (Continue / Close). */
internal class OneClientCreateExitDialog(
    classic: CreateExitConfirmScreen,
) : OneClientDialogScreen("Waypoint not created", classic.classicField<Screen>("parent")) {
    private fun closeMenu() {
        val mc = Minecraft.getInstance()
        WaypointsClient.onWaypointMenuClosed(mc)
        mc.setScreen(null)
        WaypointsClient.scheduleWaylandCursorRegrab(mc)
    }

    /** Classic: Escape closes the whole menu, same as the Close button. */
    override fun onEscape() = closeMenu()

    @Composable
    override fun Dialog() {
        val theme = PolyTheme.current
        ClassicDialog(
            420, 176, "Waypoint not created",
            buttons = null,
        ) {
            Text(
                "You didn't finish creating your waypoint.", Modifier.fillMaxWidth(),
                color = theme.textColorSecondary, legacyFormatting = false,
            )
            Text("What would you like to do?", Modifier.fillMaxWidth(), color = theme.textColorSecondary, legacyFormatting = false)
            TextButton("Continue editing", ::closeToParent, Modifier.fillMaxWidth(), style = ControlStyle.Primary, fillWidth = true)
            TextButton("Close", ::closeMenu, Modifier.fillMaxWidth(), style = ControlStyle.DangerFilled, fillWidth = true)
        }
    }
}

/** Classic [PresetDeleteConfirmScreen]: how many waypoints use the preset and where to remap them. */
internal class OneClientPresetDeleteDialog(
    classic: PresetDeleteConfirmScreen,
) : OneClientDialogScreen("Delete Preset?", classic.classicField<Screen>("parent")) {
    private val preset: LabelPreset? = classic.classicField("preset")
    private val counts: PresetDeleteConfirmScreen.AffectCounts =
        classic.classicField("counts") ?: PresetDeleteConfirmScreen.AffectCounts(0, 0)
    private val replacements: List<LabelPreset> = classic.classicField("replacements") ?: emptyList()
    private val onConfirm: Consumer<LabelPreset>? = classic.classicField("onConfirm")
    private val onCancel: Runnable? = classic.classicField("onCancel")
    private var selected by mutableStateOf(replacements.firstOrNull())

    /** Same branching as classic `resolve`. */
    private fun resolve(confirmed: Boolean) {
        val confirm = onConfirm
        val cancel = onCancel
        if (confirmed && confirm != null) {
            selected?.let { confirm.accept(it) }
        } else if (!confirmed && cancel != null) {
            cancel.run()
        } else {
            closeToParent()
        }
    }

    override fun onEscape() = resolve(false)

    private fun count(value: Int) = "$value waypoint" + if (value == 1) "" else "s"

    @Composable
    override fun Dialog() {
        val theme = PolyTheme.current
        val name = preset?.name ?: "(unknown)"
        val heading: AnnotatedString = buildAnnotatedString {
            append("Delete ")
            withStyle(SpanStyle(color = PolyTheme.accent)) { append(name) }
            append("?")
        }
        ClassicDialog(
            320, 126, "Delete preset",
            buttons = {
                TextButton("Cancel", { resolve(false) })
                TextButton("Remap & Delete", { resolve(true) }, style = ControlStyle.DangerFilled, enabled = selected != null)
            },
        ) {
            Text(heading, color = theme.textColor)
            Text("${count(counts.currentWorld())} in this world use this preset.", color = theme.textColorSecondary, legacyFormatting = false)
            Text("${count(counts.otherWorlds())} in other saves use this preset.", color = theme.textColorSecondary, legacyFormatting = false)
            Text("Remap them to:", color = theme.textColorSecondary, legacyFormatting = false)
            Select(
                selected, replacements, { selected = it }, Modifier.fillMaxWidth(),
                label = { LabelPresetStore.displayName(it) }, enabled = replacements.isNotEmpty(),
            )
        }
    }
}

/** Classic [WaypointCreateMenuScreen]: the Create chooser opened from the waypoint list. */
internal class OneClientCreateMenuDialog(
    private val classic: WaypointCreateMenuScreen,
) : OneClientDialogScreen("Create", classic.classicField<Screen>("parent")) {
    private val list: WaypointListScreen = classic.classicField("waypointList")!!

    /** Classic `runOnWaypointList`: some actions run before the menu closes, others after. */
    private fun run(action: Runnable, before: Boolean) {
        val sameParent = classicParent === list
        if (before && sameParent) action.run()
        closeToParent()
        if (!before && sameParent) action.run()
    }

    @Composable
    override fun Dialog() {
        val nav = list.nav()
        val root = nav == null || nav.activeType() == WaypointMenuNavigation.ScopeType.ROOT
        val folder = nav != null && nav.activeType() == WaypointMenuNavigation.ScopeType.FOLDER
        val theme = PolyTheme.current
        ClassicDialog(
            340, 320, "Create",
            buttons = { TextButton("Cancel", ::closeToParent) },
        ) {
            Text("Choose what to create", color = theme.textColorSecondary, legacyFormatting = false)
            Action("plus", "Create Waypoint", "Place a waypoint at the selected location.", true) { run({ list.enterCreateMode(true) }, true) }
            Action("folder", "New Folder", "Organize waypoints inside a folder.", root || folder) { run({ list.createFolderFromContext() }, false) }
            Action("cloud", "New Shared Folder", "Keep a folder live with other players.", root, enchanted = true) {
                run({ list.createSharedFolderFromContext() }, false)
            }
            Action("layers", "Create Group", "Organize nearby waypoints into a collapsible group.", root || folder) { run({ list.createGroupFromContext() }, false) }
            Action("copy-plus", "Use Template", "Create from a saved waypoint template.", true) { run({ list.openTemplatePicker() }, false) }
        }
    }

    @Composable
    private fun Action(icon: String, title: String, description: String, enabled: Boolean, enchanted: Boolean = false, onClick: () -> Unit) {
        val theme = PolyTheme.current
        Card(
            Modifier.fillMaxWidth(), onClick = onClick, enabled = enabled,
            border = CardBorder.Gradient, borderColor = if (enchanted) PolyTheme.accent else null,
            contentPadding = androidx.compose.foundation.layout.PaddingValues(theme.spacing.m),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(theme.spacing.m), verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, Modifier.size(20.dp), tint = if (enchanted) PolyTheme.accent else theme.textColor)
                Column(Modifier.weight(1f)) {
                    Text(title, color = theme.textColor, legacyFormatting = false)
                    Text(description, color = theme.textColorSecondary, style = PolyTheme.typography.small, legacyFormatting = false)
                }
            }
        }
    }
}
