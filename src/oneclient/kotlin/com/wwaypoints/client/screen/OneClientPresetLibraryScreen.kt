package com.wwaypoints.client.screen

import net.minecraft.client.gui.screens.Screen

// Native Preset Library and block-properties windows. Owned by the Presets port.

/**
 * Opens the OneClient-native Preset Library; [waypointId] is the waypoint whose preset is being
 * managed, if any. Returns false when unavailable, so the caller opens the classic screen.
 */
internal fun openNativePresetLibrary(parent: Screen?, waypointId: String?): Boolean = false

/**
 * Opens the OneClient-native block properties editor for [waypointId].
 * Returns false when unavailable, so the caller opens the classic screen.
 */
internal fun openNativeBlockProperties(parent: Screen?, waypointId: String): Boolean = false
