package com.wwaypoints.client.screen

import com.wwaypoints.client.compat.ClientScreenCompat
import net.minecraft.client.Minecraft

// Native routes for the presets port. Owned by that port; see OneClientRoutes.

internal fun registerPresetRoutes() {
    // Manage Presets from Settings or the classic list. The Settings page embeds its own copy.
    OneClientRoutes.register(PresetLibraryScreen::class.java) { classic ->
        if (classic.embeddedMode) return@register null
        val parent = classic.parent
        // Return to the window that is showing, as the other native routes do: the classic parent
        // may be the hidden list or editor engine behind the native Waypoints window.
        val owner = ClientScreenCompat.screen(Minecraft.getInstance()) ?: parent
        OneClientPresetLibraryWindow(owner, (parent as? WaypointListScreen)?.selected?.id)
    }
}
