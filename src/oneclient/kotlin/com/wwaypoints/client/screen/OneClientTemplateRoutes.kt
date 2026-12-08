package com.wwaypoints.client.screen

import com.wwaypoints.WaypointsClient
import com.wwaypoints.client.UiScale
import com.wwaypoints.client.compat.ClientScreenCompat
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// Native routes for the templates port. Owned by that port; see OneClientRoutes.

internal fun registerTemplateRoutes() {
    OneClientRoutes.register(TemplateEditorScreen::class.java) { classic ->
        // Opening Templates over Templates replaces it instead of stacking, so one close always leaves.
        val back = returnTo(classic.nativeParent()).let { if (it is OneClientTemplateEditorWindow) it.previous else it }
        OneClientTemplateEditorWindow(back, classic.nativeParent(), classic.nativeOnApplied(), classic.nativeInitialSelection())
    }
    OneClientRoutes.register(TemplatePickerScreen::class.java) { classic ->
        OneClientTemplatePickerWindow(returnTo(classic.nativeParent()), classic.nativeParent(), classic.nativeOnApplied())
    }
    OneClientRoutes.register(TemplateGroupSettingsScreen::class.java) { classic ->
        val name = classic.nativeTemplateName()
        val template = com.wwaypoints.client.WaypointTemplates.getByName(name)
        // The classic screen closes itself at once when the template has no group; so does this route.
        if (template?.group == null) null
        else OneClientTemplateGroupSettingsWindow(returnTo(classic.nativeParent()), name, classic.nativeOnClose())
    }
    OneClientRoutes.register(TemplateCreateScreen::class.java) { classic ->
        OneClientTemplateNameWindow(
            returnTo(classic.nativeParent()), TemplateNameDialog.CREATE,
            classic.nativeDefaultName() ?: "", classic.nativeOnSave(),
        )
    }
    OneClientRoutes.register(TemplateRenameScreen::class.java) { classic ->
        OneClientTemplateNameWindow(
            returnTo(classic.nativeParent()), TemplateNameDialog.RENAME,
            classic.nativeCurrentName() ?: "", classic.nativeOnRename(),
        )
    }
}

/**
 * The screen a native template window returns to. A classic popup opens over (and returns to)
 * whatever is visible, which for the native Waypoints window is that window rather than its hidden
 * classic list, so the window that is showing while the route runs is the one to restore.
 */
private fun returnTo(classicParent: Screen?): Screen? =
    ClientScreenCompat.screen(Minecraft.getInstance()) ?: classicParent

/** Classic layout space of a screen drawn at [scale] GUI units per layout unit. */
private fun classicLayout(scale: Float): Pair<Int, Int> {
    val window = Minecraft.getInstance().window
    return max(1, (window.guiScaledWidth / scale).roundToInt()) to max(1, (window.guiScaledHeight / scale).roundToInt())
}

/**
 * A classic panel drawn at [classicScale], expressed in the layout units [OneClientWindowScreen]
 * uses, so the native window covers the same pixels.
 */
private fun templateWindowUnits(panelWidth: Int, panelHeight: Int, classicScale: Float): Pair<Int, Int> {
    val mc = Minecraft.getInstance()
    val menuScale = UiMenuFrameLayout.scale(mc, WaypointsClient.getConfig(), mc.window.guiScaledWidth, mc.window.guiScaledHeight)
        .coerceAtLeast(0.25f)
    return (panelWidth * classicScale / menuScale).roundToInt() to (panelHeight * classicScale / menuScale).roundToInt()
}

private fun menuScale(): Float = UiScale.menuScaleFactor(Minecraft.getInstance(), WaypointsClient.getConfig())

/** `TemplateEditorScreen`: the 720x520 library panel at its own fit-to-760x560, pixel-snapped scale. */
internal fun templateEditorUnits(): Pair<Int, Int> {
    val mc = Minecraft.getInstance()
    val guiW = mc.window.guiScaledWidth
    val guiH = mc.window.guiScaledHeight
    val base = menuScale()
    val fit = min(1f, min(guiW / 760f, guiH / 560f))
    var scale = min(base, fit).coerceIn(0.25f, max(0.25f, base))
    val guiScale = mc.window.guiScale.toDouble() // an Int in 1.21.11: integer division snapped the scale to 0
    if (guiScale > 0.0) {
        val snapped = (max(1, floor(scale * guiScale).toInt()) / guiScale).toFloat()
        if (snapped <= scale) scale = snapped
    }
    val (w, h) = classicLayout(scale)
    return templateWindowUnits(min(720, max(560, w - 56)), min(520, max(320, h - 56)), scale)
}

/** `TemplatePickerScreen`: 420x280, at least 220x180, inset 24 from the screen. */
internal fun templatePickerUnits(): Pair<Int, Int> {
    val scale = menuScale()
    val (w, h) = classicLayout(scale)
    return templateWindowUnits(min(420, max(220, w - 24)), min(280, max(180, h - 24)), scale)
}

/** `TemplateGroupSettingsScreen`: 460x260, at least 260x210, inset 24 from the screen. */
internal fun templateGroupSettingsUnits(): Pair<Int, Int> {
    val scale = menuScale()
    val (w, h) = classicLayout(scale)
    return templateWindowUnits(min(460, max(260, w - 24)), min(260, max(210, h - 24)), scale)
}

/** `ScaledModalScreen` panels (create 360x160, rename 360x140; minimum height 140). */
internal fun templateModalUnits(preferredWidth: Int, preferredHeight: Int, minimumHeight: Int): Pair<Int, Int> {
    val scale = menuScale()
    val (w, h) = classicLayout(scale)
    return templateWindowUnits(min(preferredWidth, max(220, w - 24)), min(preferredHeight, max(minimumHeight, h - 24)), scale)
}
