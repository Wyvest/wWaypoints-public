package com.wwaypoints.client.screen

import net.minecraft.client.gui.screens.Screen

/**
 * Classic screen class -> native window factory. Installed into [NativeScreenRoutes], so any
 * classic wWaypoints screen opened through `Minecraft.setScreen` (popups, list actions, settings
 * buttons) shows its native window instead while the theme follows OneClient.
 *
 * Each port registers its own screens from its own `register*Routes()` function, called below.
 * A factory gets the fully constructed classic screen (read its fields for the arguments) and
 * returns the native window, or null to keep the classic screen.
 */
internal object OneClientRoutes {
    private val factories = HashMap<Class<*>, (Screen) -> Screen?>()

    fun <T : Screen> register(type: Class<T>, factory: (T) -> Screen?) {
        @Suppress("UNCHECKED_CAST")
        factories[type] = { screen -> factory(screen as T) }
    }

    fun install() {
        // Block targeting and chat supply a prefilled create screen. Preserve the request,
        // leaving embedded map editors and already initialized screens with their owners.
        register(WaypointListScreen::class.java) { list ->
            if (list.mapEditorOnly || list.width != 0 ||
                (list.initialCreatePos == null && list.initialCreatePreset == null)) null
            else OneClientWaypointScreen(null, list)
        }
        registerTemplateRoutes()
        registerShareRoutes()
        registerPartyRoutes()
        registerDialogRoutes()
        registerPresetRoutes()
        registerStylistRoutes()
        registerPickerRoutes()
        NativeScreenRoutes.install { screen ->
            factories[screen.javaClass]?.invoke(screen)
                // Classic popups arrive wrapped in ScreenPopupHost; route the popup itself.
                ?: (screen as? ScreenPopupHost)?.let { host ->
                    val popup = ScreenPopupHost.activeContent(host)
                    if (popup === host) null else factories[popup.javaClass]?.invoke(popup)
                }
        }
    }
}
