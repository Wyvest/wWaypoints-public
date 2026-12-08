package com.wwaypoints.client.screen

import net.minecraft.client.Minecraft

// Native routes for the presets port. Owned by that port; see OneClientRoutes.

internal fun registerPresetRoutes() {
    // Manage Presets from Settings or the classic list. The Settings page embeds its own copy.
    OneClientRoutes.register(PresetLibraryScreen::class.java) { classic ->
        if (classic.embeddedMode) return@register null
        val parent = classic.parent
        // The hidden editor engine is never shown; return to the window that owns it.
        val owner = if (parent is OneClientEditorEngine) Minecraft.getInstance().screen else parent
        OneClientPresetLibraryWindow(owner, (parent as? WaypointListScreen)?.selected?.id)
    }
}
