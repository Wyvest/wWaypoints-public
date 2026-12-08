package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.wwaypoints.WaypointsClient
import com.wwaypoints.client.UiScale
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import java.nio.file.Path
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// Native Preset Library and block-properties windows. Owned by the Presets port.

/** Whether the OneClient theme preference asks for native windows (the classic screens otherwise). */
internal fun nativeWindowsEnabled(): Boolean =
    runCatching { WaypointsClient.getConfig().matchOneClientTheme && OneClientPages.available() }.getOrDefault(false)

private fun show(window: Screen) {
    val client = Minecraft.getInstance()
    client.execute { client.setScreen(window) }
}

/**
 * Opens the OneClient-native Preset Library; [waypointId] is the waypoint whose preset is being
 * managed, if any. Returns false when unavailable, so the caller opens the classic screen.
 */
internal fun openNativePresetLibrary(parent: Screen?, waypointId: String?): Boolean {
    if (!nativeWindowsEnabled()) return false
    show(OneClientPresetLibraryWindow(parent, waypointId))
    return true
}

/**
 * Opens the OneClient-native block properties editor for [waypointId].
 * Returns false when unavailable, so the caller opens the classic screen.
 */
internal fun openNativeBlockProperties(parent: Screen?, waypointId: String): Boolean {
    if (!nativeWindowsEnabled()) return false
    if (WaypointsClient.waypointManager?.getById(waypointId) == null) return false
    show(OneClientWaypointBlockPropertiesWindow(parent, waypointId))
    return true
}

/** Opens the native block properties editor for a label preset (the classic `PresetBlockPropertiesScreen`). */
internal fun openNativePresetBlockProperties(parent: Screen?, presetId: String): Boolean {
    if (!nativeWindowsEnabled()) return false
    if (com.wwaypoints.client.label.preset.LabelPresetStore.findById(presetId) == null) return false
    show(OneClientPresetBlockPropertiesWindow(parent, presetId))
    return true
}

/** Opens the native "Send preset" window for [presetId]; false when classic should open instead. */
internal fun openNativePresetSend(parent: Screen?, presetId: String): Boolean {
    if (!nativeWindowsEnabled()) return false
    val preset = com.wwaypoints.client.label.preset.LabelPresetStore.findById(presetId) ?: return false
    show(OneClientPresetSendWindow(parent, preset))
    return true
}

/**
 * Window size of a classic screen drawn at [classicScale] (classic layout units per GUI unit),
 * expressed in the layout units [OneClientWindowScreen] uses, so both occupy the same pixels.
 */
internal fun classicWindowUnits(panelWidth: Int, panelHeight: Int, classicScale: Float): Pair<Int, Int> {
    val mc = Minecraft.getInstance()
    val cfg = WaypointsClient.getConfig()
    val guiW = mc.window.guiScaledWidth
    val guiH = mc.window.guiScaledHeight
    val menuScale = UiMenuFrameLayout.scale(mc, cfg, guiW, guiH).coerceAtLeast(0.25f)
    return (panelWidth * classicScale / menuScale).roundToInt() to (panelHeight * classicScale / menuScale).roundToInt()
}

/** The classic Preset Library panel: up to 720x520 layout units at its own fit-to-760x560 scale. */
internal fun classicLibraryUnits(): Pair<Int, Int> {
    val mc = Minecraft.getInstance()
    val cfg = WaypointsClient.getConfig()
    val guiW = mc.window.guiScaledWidth
    val guiH = mc.window.guiScaledHeight
    val base = UiScale.menuScaleFactor(mc, cfg)
    val fit = min(1f, min(guiW / 760f, guiH / 560f))
    var scale = min(base, fit).coerceIn(0.25f, base)
    val guiScale = mc.window.guiScale.toDouble() // an Int in 1.21.11: integer division snapped the scale to 0
    if (guiScale > 0.0) {
        val snapped = (max(1, floor(scale * guiScale).toInt()) / guiScale).toFloat()
        if (snapped <= scale) scale = snapped
    }
    val layoutW = (guiW / scale).roundToInt()
    val layoutH = (guiH / scale).roundToInt()
    val panelW = min(720, max(560, layoutW - 56))
    val panelH = min(520, max(320, layoutH - 56))
    return classicWindowUnits(panelW, panelH, scale)
}

/** The Preset Library as its own window, at the classic panel size. */
internal class OneClientPresetLibraryWindow(
    private val parentScreen: Screen?,
    private val waypointId: String?,
) : OneClientWindowScreen("Waypoint Presets", parentScreen) {
    private var ui: PresetLibraryUi? = null

    override fun classicSize(layoutWidth: Int, layoutHeight: Int): Pair<Int, Int> = classicLibraryUnits()

    /** Classic proportions at the main window's 1.3 dp per unit; small classic panels shrink the content to fit. */
    override fun dpPerClassicUnit(classicWidth: Int, classicHeight: Int): Float = libraryDpPerUnit(classicWidth, classicHeight)

    @Composable
    override fun subtitle(): String = "Manage, reorder, and share your waypoint presets."

    @Composable
    override fun RowScope.HeaderActions() {}

    @Composable
    override fun ColumnScope.Body() {
        PresetLibraryBody(parentScreen, waypointId, ::dismiss, Modifier.weight(1f)) { ui = it }
    }

    override fun onFilesDrop(paths: List<Path>) {
        ui?.say("Preset files are no longer imported. Ask the sender to share a preset to your Minecraft account, or restore a complete backup in Data.")
    }

    override fun removed() {
        ui?.finishEdits()
        super.removed()
    }
}

/** Native dp per classic layout unit in the Preset Library, matching the Waypoints window. */
internal const val LIBRARY_DP_PER_UNIT = 1.3f

/**
 * Content scale of the library-sized windows (Presets and Templates share the classic panel):
 * classic proportions at [LIBRARY_DP_PER_UNIT], shrinking the content when the panel is small.
 */
internal fun libraryDpPerUnit(classicWidth: Int, classicHeight: Int): Float =
    maxOf(LIBRARY_DP_PER_UNIT, 560f * LIBRARY_DP_PER_UNIT / classicWidth.coerceAtLeast(1), 320f * LIBRARY_DP_PER_UNIT / classicHeight.coerceAtLeast(1))
