package com.wwaypoints.client.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.wwaypoints.WaypointsClient
import com.wwaypoints.client.ModConfig
import com.wwaypoints.client.Waypoint
import com.wwaypoints.client.WaypointFadeDefaults
import com.wwaypoints.client.WaypointIcons
import com.wwaypoints.client.compat.ClientScreenCompat
import java.util.Locale
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import org.polyfrost.design.ui.components.NumberField
import org.polyfrost.design.ui.components.RangeSlider
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.Select
import org.polyfrost.design.ui.components.Slider
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.theme.PolyTheme

/**
 * Native Hoplite/death waypoint appearance window (classic [HopliteAppearanceScreen]) in the
 * classic order: Display, Color, Label and Properties (and Block) sections, "Reset page" and
 * "Back". Every control reads and writes the same [ModConfig] fields and saves the same way.
 */
internal class OneClientHopliteWindow(
    classic: HopliteAppearanceScreen,
    private val behind: Screen? = ClientScreenCompat.screen(Minecraft.getInstance()),
) : OneClientWindowScreen(
    classic.classicField<HopliteAppearanceScreen.Kind>("kind")?.label ?: "Hoplite Appearance",
    behind ?: classic.classicField<Screen>("parent"),
    "cog",
) {
    private val kind: HopliteAppearanceScreen.Kind =
        classic.classicField("kind") ?: HopliteAppearanceScreen.Kind.SUPPLY_DROP
    private val backdrop = ParentBackdrop(behind, this)
    private var revision by mutableIntStateOf(0)

    override val underlay: ((GuiGraphics) -> Unit)? get() = backdrop.underlay()

    override fun init() {
        super.init()
        backdrop.release()
        normalize()
    }

    override fun classicSize(layoutWidth: Int, layoutHeight: Int): Pair<Int, Int> {
        val w = minOf(440, maxOf(260, layoutWidth - 24))
        var h = minOf(420, maxOf(240, layoutHeight - 24))
        if (kind == HopliteAppearanceScreen.Kind.AUTO_PICK) h = minOf(layoutHeight - 24, h + 26)
        return w to h
    }

    private fun appearance(): ModConfig.HopliteAppearance {
        val cfg = WaypointsClient.getConfig() ?: return ModConfig.HopliteAppearance()
        return when (kind) {
            HopliteAppearanceScreen.Kind.AUTO_PICK -> cfg.hopliteAutoPickAppearance
            HopliteAppearanceScreen.Kind.DEATH -> cfg.deathWaypointAppearance
            HopliteAppearanceScreen.Kind.SUPPLY_DROP -> cfg.hopliteSupplyDropAppearance
        }
    }

    private val labelOnly get() = kind == HopliteAppearanceScreen.Kind.SUPPLY_DROP || kind == HopliteAppearanceScreen.Kind.DEATH

    /** The forced values the classic `init()` writes whenever it lays the screen out. */
    private fun normalize() {
        val a = appearance()
        if (labelOnly && a.displayMode != Waypoint.DisplayMode.LABEL_ONLY) {
            a.displayMode = Waypoint.DisplayMode.LABEL_ONLY
            WaypointsClient.saveConfig()
        }
        if (kind == HopliteAppearanceScreen.Kind.DEATH) {
            a.blockThroughWalls = false
            a.outlineOpacityPercent = 0
            a.fillOpacityPercent = 0
        }
    }

    private fun changed(change: () -> Unit) {
        change()
        WaypointsClient.saveConfig()
        revision++
    }

    private fun closeToParent() = ScreenPopupHost.closeTo(behind)

    private fun resetPage() {
        val cfg = WaypointsClient.getConfig() ?: return
        when (kind) {
            HopliteAppearanceScreen.Kind.AUTO_PICK -> {
                cfg.hopliteAutoPickAppearance = ModConfig.defaultHopliteAutoPickAppearance()
                cfg.hopliteAutoPickDeleteOnArrivalDefault = true
            }
            HopliteAppearanceScreen.Kind.DEATH -> {
                cfg.deathWaypointAppearance = ModConfig.defaultDeathWaypointAppearance()
                cfg.deathWaypointDeleteOnArrivalDefault = true
                cfg.deathWaypointLimit = 8
            }
            HopliteAppearanceScreen.Kind.SUPPLY_DROP -> {
                cfg.hopliteSupplyDropAppearance = ModConfig.defaultHopliteSupplyDropAppearance()
                cfg.hopliteSupplyDropDeleteOnArrivalDefault = true
            }
        }
        WaypointsClient.saveConfig()
        normalize()
        revision++
    }

    private fun openIconPicker() {
        ScreenPopupHost.open(this, IconPickerScreen(this, { id ->
            appearance().iconId = id
            WaypointsClient.saveConfig()
            ScreenPopupHost.closeTo(this)
        }, true, null))
    }

    private fun openColorPicker() {
        ScreenPopupHost.open(this, HsvColorPickerScreen(this, Component.literal("Pick Fixed Color"), appearance().fixedColorRgb) { rgb ->
            appearance().fixedColorRgb = rgb
            WaypointsClient.saveConfig()
            revision++
        })
    }

    @Composable
    override fun ColumnScope.Body() {
        val theme = PolyTheme.current
        val rev = revision
        ScrollContainer(rememberScrollState(), Modifier.weight(1f).fillMaxWidth()) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(theme.spacing.l)) {
                key(rev) { Sections() }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton("Reset page", ::resetPage)
            Box(Modifier.weight(1f))
            TextButton("Back", ::closeToParent)
        }
    }

    @Composable
    private fun Sections() {
        val a = appearance()
        val death = kind == HopliteAppearanceScreen.Kind.DEATH
        val forced = labelOnly
        var display = a.displayMode ?: Waypoint.DisplayMode.BOTH
        if (forced) display = Waypoint.DisplayMode.LABEL_ONLY else if (display == Waypoint.DisplayMode.HIDDEN) display = Waypoint.DisplayMode.BOTH
        val labelEnabled = display.includesLabel()
        val blockEnabled = !forced && display.includesBlock()

        Section(if (death) "Label" else "Display") {
            if (!forced) {
                SelectRow(
                    "Display mode", null, display,
                    listOf(Waypoint.DisplayMode.BOTH, Waypoint.DisplayMode.LABEL_ONLY, Waypoint.DisplayMode.BLOCK_ONLY),
                    { displayModeName(it) },
                ) { picked ->
                    changed {
                        a.displayMode = if (picked == Waypoint.DisplayMode.HIDDEN) Waypoint.DisplayMode.BOTH else picked
                        if (picked.includesLabel() && (a.labelType == null || a.labelType == Waypoint.LabelType.NONE)) {
                            a.labelType = Waypoint.LabelType.INITIAL
                        }
                    }
                }
            }
            if (labelEnabled) {
                val type = if (a.labelType != null && a.labelType != Waypoint.LabelType.NONE) a.labelType else Waypoint.LabelType.INITIAL
                SelectRow(
                    "Label type", "Only used when Display mode includes labels.", type,
                    listOf(Waypoint.LabelType.TEXT, Waypoint.LabelType.ICON, Waypoint.LabelType.INITIAL),
                    { labelTypeName(it) },
                ) { picked -> changed { a.labelType = picked } }
                if (type == Waypoint.LabelType.ICON) IconRow(a)
            }
        }
        Section("Color") {
            Row("Fixed color", null) { ColorRow(a) }
        }
        Section("Label") {
            SwitchRow(
                "Show distance",
                if (labelEnabled || death) null else "Disabled: Display mode does not include labels.",
                a.showDistance, enabled = labelEnabled || death,
            ) { v -> changed { a.showDistance = v } }
            FadeRangeRow(a, labelEnabled || death)
        }
        Section("Properties") {
            if (death) DeathLimitRow()
            DeleteOnArrivalRow()
        }
        if (!death && !forced) Section("Block") {
            SwitchRow(
                "Block through walls",
                if (blockEnabled) null else "Disabled: Display mode does not include blocks.",
                a.blockThroughWalls, enabled = blockEnabled,
            ) { v -> changed { a.blockThroughWalls = v } }
        }
    }

    private fun displayModeName(mode: Waypoint.DisplayMode) = when (mode) {
        Waypoint.DisplayMode.BOTH -> "Block + Label"
        Waypoint.DisplayMode.LABEL_ONLY -> "Label only"
        Waypoint.DisplayMode.BLOCK_ONLY -> "Block only"
        else -> "Hidden"
    }

    private fun labelTypeName(type: Waypoint.LabelType) = when (type) {
        Waypoint.LabelType.TEXT -> "Text"
        Waypoint.LabelType.ICON -> "Icon"
        Waypoint.LabelType.INITIAL -> "Initial"
        Waypoint.LabelType.STYLIST -> "Stylist"
        else -> "None"
    }

    @Composable
    private fun SectionScope.IconRow(a: ModConfig.HopliteAppearance) {
        val theme = PolyTheme.current
        val iconId = a.iconId?.takeIf { it.isNotBlank() } ?: "minecraft:grass_block"
        val name = if (iconId.equals("wwaypoints:autopick", true)) "Autopick" else WaypointIcons.displayName(iconId)?.takeIf { it.isNotBlank() } ?: iconId
        Row("Icon", "Only used when Label type is Icon.") {
            TextButton(
                name, ::openIconPicker, Modifier.width(180.dp),
                leading = { ItemIconImage(iconId, Modifier.size(16.dp)) },
            )
        }
    }

    @Composable
    private fun ColorRow(a: ModConfig.HopliteAppearance) {
        val theme = PolyTheme.current
        val rgb = a.fixedColorRgb and 0xFFFFFF
        Row(horizontalArrangement = Arrangement.spacedBy(theme.spacing.s), verticalAlignment = Alignment.CenterVertically) {
            TextButton(String.format(Locale.ROOT, "#%06X", rgb), ::openColorPicker, Modifier.width(120.dp))
            Box(
                Modifier.size(24.dp)
                    .background(Color(0xFF000000.toInt() or rgb), theme.shapes.small)
                    .border(1.dp, theme.borderColor, theme.shapes.small)
                    .clickable(onClick = ::openColorPicker),
            )
        }
    }

    @Composable
    private fun SectionScope.FadeRangeRow(a: ModConfig.HopliteAppearance, enabled: Boolean) {
        val (defStart, defEnd) = fadeDefaults()
        val start = a.labelFadeStartBlocks ?: defStart
        val end = a.labelFadeEndBlocks ?: defEnd
        Row(
            "Label fade range",
            if (enabled) "Delete-on-arrival uses the End value." else "Disabled: Display mode does not include labels.",
            enabled,
        ) {
            Column(Modifier.width(220.dp), verticalArrangement = Arrangement.spacedBy(PolyTheme.current.spacing.xs)) {
                // The native slider orders its values low to high; classic keeps Start (fade begins) >= End.
                RangeSlider(
                    minOf(start, end), maxOf(start, end),
                    { lo, hi -> changed { a.labelFadeStartBlocks = maxOf(lo, hi); a.labelFadeEndBlocks = minOf(lo, hi) } },
                    Modifier.fillMaxWidth(), range = 0f..10f, step = 0.1f, enabled = enabled,
                    valueText = { String.format(Locale.ROOT, "%.1f", it) },
                )
                Muted(String.format(Locale.ROOT, "Start %.1f  End %.1f", start, end))
            }
            if (start != defStart || end != defEnd) {
                TextButton("Default", { changed { a.labelFadeStartBlocks = defStart; a.labelFadeEndBlocks = defEnd } }, enabled = enabled)
            }
        }
    }

    private fun fadeDefaults(): Pair<Float, Float> = when (kind) {
        HopliteAppearanceScreen.Kind.DEATH ->
            WaypointFadeDefaults.DEATH_LABEL_FADE_START_BLOCKS.toFloat() to WaypointFadeDefaults.DEATH_LABEL_FADE_END_BLOCKS.toFloat()
        HopliteAppearanceScreen.Kind.SUPPLY_DROP ->
            WaypointFadeDefaults.HOPLITE_SUPPLY_LABEL_FADE_START_BLOCKS.toFloat() to WaypointFadeDefaults.HOPLITE_SUPPLY_LABEL_FADE_END_BLOCKS.toFloat()
        HopliteAppearanceScreen.Kind.AUTO_PICK ->
            WaypointFadeDefaults.HOPLITE_AUTO_PICK_LABEL_FADE_START_BLOCKS.toFloat() to WaypointFadeDefaults.HOPLITE_AUTO_PICK_LABEL_FADE_END_BLOCKS.toFloat()
    }

    @Composable
    private fun SectionScope.DeathLimitRow() {
        val cfg = WaypointsClient.getConfig()
        val limit = (cfg?.deathWaypointLimit ?: 8).coerceIn(1, 32)
        val set = { v: Int ->
            val config = WaypointsClient.getConfig()
            if (config != null) {
                config.deathWaypointLimit = v.coerceIn(1, 32)
                WaypointsClient.saveConfig()
                WaypointsClient.enforceDeathWaypointLimitNow()
                revision++
            }
        }
        Row("Death waypoint limit", "Maximum number of death waypoints to keep.") {
            Slider(limit.toFloat(), { set(it.toInt()) }, Modifier.width(170.dp), range = 1f..32f, step = 1f, valueText = { it.toInt().toString() })
            NumberField(limit.toFloat(), { set(it.toInt()) }, range = 1f..32f, step = 1f)
            if (limit != 8) TextButton("Default", { set(8) })
        }
    }

    @Composable
    private fun SectionScope.DeleteOnArrivalRow() {
        val cfg = WaypointsClient.getConfig()
        val death = kind == HopliteAppearanceScreen.Kind.DEATH
        val auto = kind == HopliteAppearanceScreen.Kind.AUTO_PICK
        val value: Boolean = when {
            cfg == null -> true
            death -> cfg.deathWaypointDeleteOnArrivalDefault == null || cfg.deathWaypointDeleteOnArrivalDefault
            auto -> cfg.hopliteAutoPickDeleteOnArrivalDefault == null || cfg.hopliteAutoPickDeleteOnArrivalDefault
            else -> cfg.hopliteSupplyDropDeleteOnArrivalDefault == null || cfg.hopliteSupplyDropDeleteOnArrivalDefault
        }
        val description = when {
            death -> "When ON, death waypoints delete automatically when you return."
            auto -> "When ON, auto pick waypoints delete automatically when you arrive."
            else -> "When ON, supply drop waypoints delete automatically when you arrive."
        }
        SwitchRow("Delete on arrival", description, value) { v ->
            val config = WaypointsClient.getConfig() ?: return@SwitchRow
            changed {
                when {
                    death -> config.deathWaypointDeleteOnArrivalDefault = v
                    auto -> config.hopliteAutoPickDeleteOnArrivalDefault = v
                    else -> config.hopliteSupplyDropDeleteOnArrivalDefault = v
                }
            }
        }
    }
}
