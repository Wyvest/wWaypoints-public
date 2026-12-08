package com.wwaypoints.client.screen

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wwaypoints.WaypointsClient
import net.minecraft.client.Minecraft

// Pickers shared by the OneClient Waypoints window and later ported editors.
// These signatures are the contract the editor calls; the pickers port fills them in.

/**
 * The waypoint list's HSV color picker shown over the window, with its quick swatches.
 * [onPick] receives an RGB color (no alpha); [onDismiss] closes it. The classic "eyedropper"
 * button only toggles the expanded picker (it never samples the screen), so the picker itself
 * is the dialog: S/V square, hue rail, hex field and editable quick swatches.
 */
@Composable
internal fun ColorPickerPopup(initialRgb: Int, folder: Boolean, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    OneClientColorPicker(initialRgb, folder, onPick, onDismiss)
}

/**
 * Classic `HsvColorPickerScreen` (stylist, preset and Hoplite colors): square, hue rail, hex,
 * Cancel and Done only. It has no quick colors, so it never changes the global quick colors.
 */
@Composable
internal fun HsvPickerPopup(classic: HsvColorPickerScreen, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    OneClientColorPicker(classic.nativeInitialRgb(), false, onPick, onDismiss, quickColors = false, title = classic.title.string)
}

/**
 * The waypoint icon picker (built-in and custom icons) shown over the window.
 * [onPick] receives the chosen icon id; [onDismiss] closes it.
 */
@Composable
internal fun IconPickerPopup(currentIconId: String?, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    OneClientIconPicker(currentIconId, onPick, onDismiss)
}

/** Converts a length in classic layout units to dp so pickers match the classic physical size. */
@Composable
internal fun classicDp(units: Float): Dp {
    val mc = Minecraft.getInstance()
    val gui = mc.window.guiScale.toFloat().coerceAtLeast(1f)
    val guiWidth = (mc.window.width / gui).toInt()
    val guiHeight = (mc.window.height / gui).toInt()
    val menuScale = UiMenuFrameLayout.scale(mc, WaypointsClient.getConfig(), guiWidth, guiHeight).coerceAtLeast(0.25f)
    val density = LocalDensity.current.density
    return (units * menuScale * gui / density).dp
}

@Composable
internal fun classicDp(units: Int): Dp = classicDp(units.toFloat())

/** The physical window width in dp, to cap pickers on small screens. */
@Composable
internal fun windowDp(): Dp = (Minecraft.getInstance().window.width / LocalDensity.current.density).dp
