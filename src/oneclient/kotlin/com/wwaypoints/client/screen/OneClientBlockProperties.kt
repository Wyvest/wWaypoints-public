package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.wwaypoints.WaypointsClient
import com.wwaypoints.client.UiScale
import com.wwaypoints.client.label.preset.LabelPreset
import com.wwaypoints.client.label.preset.LabelPresetStore
import net.minecraft.client.gui.screens.Screen
import org.polyfrost.design.ui.components.ControlRow
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Divider
import org.polyfrost.design.ui.components.Slider
import org.polyfrost.design.ui.components.Switch
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TooltipBox
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.theme.PolyTheme
import java.util.Locale
import kotlin.math.abs

// Native "Block Properties" editor for label presets, ported from the classic
// PresetBlockPropertiesScreen. The rows composable reads and writes through a small model.

/** What the block-properties rows read and write. */
internal interface BlockPropertiesModel {
    val applyLabel: String
    /** Block Display cannot be toggled (the Block Only preset). */
    val blockDisplayLocked: Boolean
    /** Nothing here can be edited (the preset no longer exists). */
    val editable: Boolean
    val hasThickness: Boolean
    /** Values the Block Display and Render Through Walls Reset buttons restore. */
    val defaultBlockDisplay: Boolean
    val defaultThroughWalls: Boolean
    val globalFill: Int get() = WaypointsClient.getConfig().fillOpacityPercent
    val globalOutline: Int get() = WaypointsClient.getConfig().outlineOpacityPercent
    val globalThickness: Float get() = WaypointsClient.getConfig().outlineThickness

    fun blockDisplay(): Boolean
    fun setBlockDisplay(on: Boolean)
    fun throughWalls(): Boolean
    fun setThroughWalls(on: Boolean)
    fun fill(): Int
    fun setFill(value: Int)
    fun outline(): Int
    fun setOutline(value: Int)
    fun thickness(): Float = globalThickness
    fun thicknessOverridden(): Boolean = false
    fun setThickness(value: Float) {}
    fun canApply(): Boolean
    fun apply()
    fun begin() {}
    fun finish() {}
}

internal class PresetBlockModel(private val presetId: String, private val edits: BlockPropertiesEditSession) : BlockPropertiesModel {
    private fun preset(): LabelPreset? = LabelPresetStore.findById(presetId)
    private fun save(change: (LabelPreset) -> Unit) {
        val preset = preset() ?: return
        change(preset)
        edits.save(preset)
        OneClientPages.changed()
    }

    override val applyLabel get() = "Apply to All Presets"
    override val blockDisplayLocked get() = LabelPresetStore.isBlockOnlyPreset(preset())
    override val editable get() = preset() != null
    override val hasThickness get() = true
    override val defaultBlockDisplay get() = PresetBlockPropertiesActions.DEFAULT_BLOCK_DISPLAY
    override val defaultThroughWalls get() = PresetBlockPropertiesActions.DEFAULT_THROUGH_WALLS

    override fun blockDisplay() = preset()?.let { LabelPresetStore.isBlockOnlyPreset(it) || it.blockRender } ?: false
    override fun setBlockDisplay(on: Boolean) = save { if (!LabelPresetStore.isBlockOnlyPreset(it)) it.blockRender = on }
    override fun throughWalls() = preset()?.blockThroughWalls ?: false
    override fun setThroughWalls(on: Boolean) = save { it.blockThroughWalls = on }
    override fun fill() = preset()?.fillOpacityPercent?.takeIf { it >= 0 } ?: globalFill
    override fun setFill(value: Int) = save { it.fillOpacityPercent = if (value == globalFill) -1 else value.coerceIn(0, 100) }
    override fun outline() = preset()?.outlineOpacityPercent?.takeIf { it >= 0 } ?: globalOutline
    override fun setOutline(value: Int) = save { it.outlineOpacityPercent = if (value == globalOutline) -1 else value.coerceIn(0, 100) }
    override fun thickness() = preset()?.outlineThickness?.takeIf { it.isFinite() } ?: globalThickness
    override fun thicknessOverridden() = preset()?.outlineThickness != null
    override fun setThickness(value: Float) =
        save { it.outlineThickness = if (abs(value - globalThickness) < 0.0001f) null else value.coerceIn(0f, 10f) }

    override fun canApply() = PresetBlockPropertiesActions.canApply(preset(), LabelPresetStore.myPresets(), WaypointsClient.getConfig())
    override fun apply() {
        if (PresetBlockPropertiesActions.apply(preset(), LabelPresetStore.myPresets(), WaypointsClient.getConfig())) {
            LabelPresetStore.save()
            OneClientPages.changed()
        }
    }

    override fun begin() = edits.begin()
    override fun finish() = edits.finish()
}

private fun thicknessText(value: Float, overridden: Boolean) =
    String.format(Locale.ROOT, if (overridden) "%.1f" else "Default (%.1f)", value)

/** The classic rows: Block Display, Through Walls, Fill/Outline Opacity and (presets) Outline Thickness. */
@Composable
internal fun BlockPropertiesRows(model: BlockPropertiesModel, modifier: Modifier = Modifier) {
    val spacing = PolyTheme.current.spacing
    val editable = live { model.editable }
    val blockOn = live { model.blockDisplay() }
    val dependent = editable && blockOn
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.s)) {
        val locked = model.blockDisplayLocked
        val displayRow = @Composable {
            DefaultToggleRow("Block Display", "Show the block highlight.", blockOn, model.defaultBlockDisplay, editable && !locked) {
                model.setBlockDisplay(it)
            }
        }
        if (locked) TooltipBox("Block Display must stay on for the Block Only preset.") { displayRow() } else displayRow()
        DefaultToggleRow("Render Through Walls", "Show highlights behind blocks.", live { model.throughWalls() }, model.defaultThroughWalls, dependent) {
            model.setThroughWalls(it)
        }
        OpacityRow("Fill Opacity", "Block fill transparency.", live { model.fill() }, dependent, model, model.globalFill) { model.setFill(it) }
        OpacityRow("Outline Opacity", "Block edge transparency.", live { model.outline() }, dependent, model, model.globalOutline) { model.setOutline(it) }
        if (model.hasThickness) {
            val value = live { model.thickness() }
            val overridden = live { model.thicknessOverridden() }
            ControlRow("Outline Thickness", description = "Block edge width.", enabled = dependent) {
                if (overridden) TextButton("Reset", { model.setThickness(model.globalThickness) }, enabled = dependent)
                Slider(
                    value, { model.begin(); model.setThickness(it) }, Modifier.width(220.dp),
                    range = 0f..10f, step = 0.5f, enabled = dependent,
                    valueText = { thicknessText(it, overridden) },
                    onValueChangeFinished = { model.finish() },
                )
            }
        }
    }
}

/** A switch row with the classic revert: Reset shows while the value differs from its default. */
@Composable
private fun DefaultToggleRow(
    label: String,
    description: String,
    checked: Boolean,
    default: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
) = ControlRow(label, description = description, enabled = enabled) {
    if (checked != default) TextButton("Reset", { onChange(default) }, enabled = enabled)
    Switch(checked, onChange, enabled = enabled, stateLabel = false)
}

@Composable
private fun OpacityRow(
    label: String,
    description: String,
    value: Int,
    enabled: Boolean,
    model: BlockPropertiesModel,
    global: Int,
    onChange: (Int) -> Unit,
) = ControlRow(label, description = description, enabled = enabled) {
    if (value != global) TextButton("Reset", { onChange(global) }, enabled = enabled)
    Slider(
        value.toFloat(), { model.begin(); onChange(it.toInt()) }, Modifier.width(220.dp),
        range = 0f..100f, step = 1f, enabled = enabled, valueText = { "${it.toInt()}%" },
        onValueChangeFinished = { model.finish() },
    )
}

/** "Apply to All" button; disabled while nothing would change. */
@Composable
internal fun PresetApplyToAll(model: BlockPropertiesModel) {
    TextButton(model.applyLabel, { model.apply() }, enabled = live { model.canApply() })
}

private fun blockPropertiesWindowUnits(height: Int): Pair<Int, Int> {
    val mc = net.minecraft.client.Minecraft.getInstance()
    val cfg = WaypointsClient.getConfig()
    val guiW = mc.window.guiScaledWidth
    val guiH = mc.window.guiScaledHeight
    val requested = UiScale.menuScaleFactor(mc, cfg)
    val fitted = ModalScaleFit.fit(requested, mc.window.guiScale.toDouble(), guiW, guiH, BlockPropertiesUi.WIDTH + 24, height + 24)
    return classicWindowUnits(BlockPropertiesUi.WIDTH, height, fitted)
}

/** Window shell for the block-properties editor. */
internal abstract class OneClientBlockPropertiesWindow(
    parent: Screen?,
    private val classicHeight: Int,
) : OneClientWindowScreen("Block Properties", parent) {
    protected abstract fun model(): BlockPropertiesModel

    override fun classicSize(layoutWidth: Int, layoutHeight: Int): Pair<Int, Int> = blockPropertiesWindowUnits(classicHeight)

    @Composable
    override fun RowScope.HeaderActions() {}

    @Composable
    override fun ColumnScope.Body() {
        val model = remember { model() }
        Column(Modifier.weight(1f)) { BlockPropertiesRows(model) }
        Divider()
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            PresetApplyToAll(model)
            TextButton("Done", { model.finish(); dismiss() }, style = ControlStyle.Primary)
        }
    }

    override fun removed() {
        model().finish()
        super.removed()
    }
}

internal class OneClientPresetBlockPropertiesWindow(parent: Screen?, private val presetId: String) :
    OneClientBlockPropertiesWindow(parent, BlockPropertiesUi.PRESET_HEIGHT) {
    private val model = PresetBlockModel(presetId, BlockPropertiesEditSession())
    override fun model(): BlockPropertiesModel = model
}
