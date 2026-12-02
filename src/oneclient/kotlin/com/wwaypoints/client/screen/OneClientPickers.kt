package com.wwaypoints.client.screen

import androidx.compose.runtime.Composable

// Pickers shared by the OneClient Waypoints window and later ported editors.
// These signatures are the contract the editor calls; the pickers port fills them in.

/**
 * The HSV color picker shown over the window, with the eyedropper and the quick swatches
 * of the classic picker. [onPick] receives an RGB color (no alpha); [onDismiss] closes it.
 */
@Composable
internal fun ColorPickerPopup(initialRgb: Int, folder: Boolean, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
}

/**
 * The waypoint icon picker (built-in and custom icons) shown over the window.
 * [onPick] receives the chosen icon id; [onDismiss] closes it.
 */
@Composable
internal fun IconPickerPopup(currentIconId: String?, onPick: (String) -> Unit, onDismiss: () -> Unit) {
}
