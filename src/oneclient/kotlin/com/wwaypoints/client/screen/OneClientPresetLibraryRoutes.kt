package com.wwaypoints.client.screen

import com.wwaypoints.client.compat.ClientScreenCompat
import com.wwaypoints.client.label.preset.LabelPresetStore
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
    // Block Properties from a Label Stylist layer: the same native editor the Preset Library uses.
    // It returns to the visible window (the native stylist), not the headless classic controller.
    OneClientRoutes.register(PresetBlockPropertiesScreen::class.java) { classic ->
        val id = classic.nativePresetId()
        // A missing preset keeps the classic screen, which closes itself at once.
        if (id == null || LabelPresetStore.findById(id) == null) return@register null
        OneClientPresetBlockPropertiesWindow(ClientScreenCompat.screen(Minecraft.getInstance()), id)
    }
}
