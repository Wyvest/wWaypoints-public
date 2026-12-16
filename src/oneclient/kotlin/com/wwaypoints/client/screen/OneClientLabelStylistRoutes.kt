package com.wwaypoints.client.screen

// Native routes for the stylist port. Owned by that port; see OneClientRoutes.

internal fun registerStylistRoutes() {
    OneClientRoutes.register(SettingsScreen::class.java) { popup ->
        // Drafts have no manager ID. Keep the original waypoint and save callback,
        // but return to the visible menu instead of its hidden list controller.
        val engine = popup.parent as? OneClientEditorEngine ?: return@register null
        if (!popup.popupLabelEditor) return@register null
        val controller = LabelStylistController(engine.window)
        controller.copyModeFrom(popup)
        OneClientLabelStylistScreen(engine.window, controller)
    }
}
