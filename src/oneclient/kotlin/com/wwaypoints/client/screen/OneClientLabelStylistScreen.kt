package com.wwaypoints.client.screen

import net.minecraft.client.gui.screens.Screen

// Native Label Stylist window. Owned by the Label Stylist port.

/**
 * Opens the OneClient-native Label Stylist for [waypointId] (null opens the global stylist).
 * Returns false when the native window is unavailable, so the caller opens the classic one.
 */
internal fun openNativeLabelStylist(parent: Screen?, waypointId: String?): Boolean = false
