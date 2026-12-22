package com.wwaypoints.client.screen

import com.wwaypoints.client.compat.InputCompat
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Rect
import com.wwaypoints.WaypointsClient
import com.wwaypoints.client.compat.ClientScreenCompat
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import org.lwjgl.glfw.GLFW
import org.polyfrost.oneconfig.api.ui.v1.platform.OneConfigComposeScreen

// Native Label Stylist window. Owned by the Label Stylist port.

/**
 * Opens the OneClient-native Label Stylist for [waypointId] (null opens the global stylist).
 * Returns false when the native window is unavailable, so the caller opens the classic one.
 */
internal fun openNativeLabelStylist(parent: Screen?, waypointId: String?): Boolean {
    if (!OneConfigSettingsEntry.nativeUi()) return false
    val controller = if (waypointId == null) {
        LabelStylistController.global(parent)
    } else {
        val waypoint = WaypointsClient.waypointManager.getById(waypointId) ?: return false
        LabelStylistController.waypoint(parent, waypoint) {
            WaypointsClient.saveWaypoints()
            OneClientPages.changed()
        }
    }
    val client = Minecraft.getInstance()
    client.execute { ClientScreenCompat.show(client, OneClientLabelStylistScreen(parent, controller)) }
    return true
}

/**
 * Opens the native stylist on the label preset [presetId], as classic `labelPresetStylist` does:
 * the preset becomes the active one and the global stylist edits it. False when unavailable.
 */
internal fun openNativePresetStylist(parent: Screen?, presetId: String): Boolean {
    if (!OneConfigSettingsEntry.nativeUi()) return false
    WaypointsClient.getConfig()?.let {
        it.activeLabelPresetId = presetId
        WaypointsClient.saveConfig()
    }
    return openNativeLabelStylist(parent, null)
}

/**
 * Opens the native stylist for a death or Hoplite special waypoint, as classic
 * `specialLabelStylist` does. False when unavailable, so the caller opens the classic one.
 */
internal fun openNativeSpecialStylist(parent: Screen?, kind: HopliteAppearanceScreen.Kind): Boolean {
    if (!OneConfigSettingsEntry.nativeUi()) return false
    val controller = LabelStylistController(parent)
    controller.copyModeFrom(SettingsScreen.specialLabelStylist(parent, kind))
    val client = Minecraft.getInstance()
    client.execute { ClientScreenCompat.show(client, OneClientLabelStylistScreen(parent, controller)) }
    return true
}

/** A picker the classic stylist asked for, shown natively over the window. */
internal sealed interface StylistPicker {
    class Color(val screen: HsvColorPickerScreen) : StylistPicker
    class Icon(val screen: IconPickerScreen) : StylistPicker
}

/** UI state shared by the window, its body and its overlays. */
internal class StylistUiState(val classic: LabelStylistController) {
    /** Bumped every frame: the classic state lives in plain Java fields Compose cannot observe. */
    val frame = mutableIntStateOf(0)
    val map = StylistMapping()
    /** Window-pixel rectangles of native controls whose input stays in Compose. */
    val nativeZones = HashMap<Any, Rect>()
    /** Window-pixel rectangles of open native popups drawn over the canvas. */
    val occluders = HashMap<Any, Rect>()
    val openDropdown = mutableStateOf<Any?>(null)
    val picker = mutableStateOf<StylistPicker?>(null)
    /** Scale the classic-sized body is drawn at; popups opened from it use it so they match the controls. */
    val contentScale = mutableFloatStateOf(1f)
    var textFieldFocused = false
    /** Clears Compose focus; classic blurs its text boxes when a click lands elsewhere. */
    var clearFocus: () -> Unit = {}
    var mouseLayoutX = -99999.0
    var mouseLayoutY = -99999.0
    /** Theme colors (ARGB) for the canvas outlines drawn over the Minecraft label. */
    var accentArgb = 0xFF4C9AFF.toInt()
    var textArgb = -1
    var surfaceArgb = 0xFF202020.toInt()

    fun inlineEditing(): NativeInlineEdit? =
        classic.children().firstOrNull { it is NativeInlineEdit && it.nativeInlineEditing() } as NativeInlineEdit?

    fun contextMenuOpen(): Boolean = classic.composerContextMenuOpen && !classic.composerContextMenuClosing

    /** True while a modal native layer owns all input. */
    fun modalOpen(): Boolean = picker.value != null

    fun inNativeZone(windowX: Float, windowY: Float): Boolean =
        nativeZones.values.any { it.contains(androidx.compose.ui.geometry.Offset(windowX, windowY)) } ||
            occluders.values.any { it.contains(androidx.compose.ui.geometry.Offset(windowX, windowY)) }
}

/**
 * The OneClient-native Label Stylist window (per-waypoint and global modes).
 *
 * The classic composer runs headless in [LabelStylistController]; this window lays out its
 * Layers, Canvas and Properties regions in the classic places with design-ui components and
 * forwards mouse and keyboard input to it, so every interaction keeps classic behavior. The
 * label preview is the real wWaypoints renderer, drawn into the canvas region after Compose.
 */
internal class OneClientLabelStylistScreen(
    private val parentScreen: Screen?,
    val controller: LabelStylistController,
) : OneClientWindowScreen("Label Editor", parentScreen, "paintbrush") {
    val ui = StylistUiState(controller)
    private var libraryRequested = false
    private var closing = false

    init {
        controller.window = this
    }

    override val retainsScene: Boolean get() = !closing

    // Match the header and outer padding to the popup's scale, including when the
    // main waypoint window has snapped to a different scale than the composer.
    private var popupDensityRatio = 1f
    override fun dpPerClassicUnit(classicWidth: Int, classicHeight: Int): Float = 1.3f * popupDensityRatio

    override fun classicSize(layoutWidth: Int, layoutHeight: Int): Pair<Int, Int> {
        val mc = Minecraft.getInstance()
        val popup = SettingsFrameLayout.scale(mc, true, true)
        val frame = SettingsFrameLayout.labelEditorFrame(popup.width(), popup.height(), 8)
        val guiW = mc.window.guiScaledWidth
        val guiH = mc.window.guiScaledHeight
        val menuScale = UiMenuFrameLayout.scale(mc, WaypointsClient.getConfig(), guiW, guiH).coerceAtLeast(0.25f)
        popupDensityRatio = menuScale / popup.screenScale()
        val w = (frame.frameRight() - frame.frameLeft() + 8) * popup.screenScale() / menuScale
        val h = (frame.frameBottom() - frame.frameTop() + 8) * popup.screenScale() / menuScale
        return w.toInt() to h.toInt()
    }

    @Composable
    override fun subtitle(): String? = controller.detachedStylistWaypoint?.name?.let { "Waypoint: $it" }

    @Composable
    override fun ColumnScope.Body() {
        StylistBody(ui)
        StylistOverlays(ui)
    }

    override fun added() {
        super.added()
        closing = false
        if (libraryRequested) {
            libraryRequested = false
            controller.onPresetLibraryClosed()
        }
        controller.rebuild()
    }

    override fun tick() {
        super.tick()
        controller.tick()
        interceptClassicScreens()
    }

    override fun render(guiGraphics: GameGraphics, mouseX: Int, mouseY: Int, delta: Float) {
        prepareClassicFrame()
        ui.frame.intValue++
        if (ui.map.valid) {
            ui.mouseLayoutX = ui.map.layoutX(mouseX.toDouble())
            ui.mouseLayoutY = ui.map.layoutY(mouseY.toDouble())
        }
        super.render(guiGraphics, mouseX, mouseY, delta)
        if (ui.map.valid && ui.picker.value == null) {
            drawOver(guiGraphics) { renderStylistCanvasOverlay(ui, it) }
        }
    }

    /** The per-frame work classic render does before drawing (animations, rects, scroll). */
    private fun prepareClassicFrame() {
        val cfg = WaypointsClient.getConfig() ?: return
        if (controller.updateComposerDisclosureAnimations()) controller.rebuild()
        // Classic finishes the context menu's close animation while drawing it.
        if (controller.composerContextMenuClosing) SettingsComposerContextMenu.closeImmediate(controller)
        cfg.ensureLabelComposition()
        val comp = cfg.defaultLabelComposition ?: return
        SettingsStylistPreviewColorController.restoreFromConfig(controller, cfg)
        SettingsComposerCanvasViewport.computeElementRects(controller, cfg, comp)
        SettingsContentRows.applyContentScroll(controller)
        updateZoomBadgeRect()
    }

    /** Classic computes the zoom badge rect while drawing it; input needs it every frame. */
    private fun updateZoomBadgeRect() {
        val font = Minecraft.getInstance().font
        val text = "${Math.round(controller.composerCanvasZoom * 100f)}%"
        val badgeW = font.width(text) + 10
        controller.composerZoomBadgeRect[0] = controller.composerCanvasX + controller.composerCanvasW - badgeW - 6
        controller.composerZoomBadgeRect[1] = controller.composerCanvasY + 3
        controller.composerZoomBadgeRect[2] = badgeW
        controller.composerZoomBadgeRect[3] = 14
    }

    /**
     * Classic widgets starting inline number entry focus themselves on the current screen. They
     * belong to the controller, so the window never takes them as its own focus.
     */
    override fun setFocused(listener: net.minecraft.client.gui.components.events.GuiEventListener?) {
        if (listener != null && listener !in children()) return
        super.setFocused(listener)
    }

    // ---- input forwarding -------------------------------------------------------------------

    private fun windowPx(gui: Double) = (gui * ui.map.pxPerGui).toFloat()

    private fun forwardable(event: MouseButtonEvent): Boolean {
        if (!ui.map.valid || ui.modalOpen() || ui.openDropdown.value != null) return false
        val wx = windowPx(event.x())
        val wy = windowPx(event.y())
        if (ui.inNativeZone(wx, wy)) return false
        val lx = ui.map.layoutX(event.x())
        val ly = ui.map.layoutY(event.y())
        return lx >= ui.map.rcX && ly >= ui.map.rcY && lx <= ui.map.rcX + ui.map.rcW && ly <= ui.map.rcY + ui.map.rcH
    }

    private fun rawX(event: MouseButtonEvent) = ui.map.layoutX(event.x()) * controller.screenScale
    private fun rawY(event: MouseButtonEvent) = ui.map.layoutY(event.y()) * controller.screenScale

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        // Classic commits a typed slider value when a click lands off the slider (it moves focus);
        // clicks on the slider itself go to it, which commits outside its value box.
        val editing = ui.inlineEditing()
        if (editing is AbstractWidget && ui.map.valid && !ui.modalOpen() &&
            !editing.isMouseOver(ui.map.layoutX(event.x()), ui.map.layoutY(event.y()))
        ) {
            editing.nativeCommitInline(editing.nativeInlineText())
        }
        var handled = false
        if (forwardable(event)) {
            if (event.button() == 0 && ui.textFieldFocused) ui.clearFocus()
            handled = controller.click(rawX(event), rawY(event), event, doubleClick)
            interceptClassicScreens()
        } else if (ui.map.valid && !ui.modalOpen() && controller.composerPresetRenameActive) {
            // Classic commits a preset rename when the click lands outside the name field.
            val box = controller.composerPresetRenameBox
            val lx = ui.map.layoutX(event.x())
            val ly = ui.map.layoutY(event.y())
            if (box == null || !SettingsComposerPanelGeometry.contains(box.x, box.y, box.width, box.height, lx, ly)) {
                controller.composerExitPresetRename(true)
            }
        }
        if (ClientScreenCompat.screen(minecraft) !== this) return true
        return super.mouseClicked(event, doubleClick) || handled
    }

    override fun mouseReleased(event: MouseButtonEvent): Boolean {
        if (ui.map.valid && !ui.modalOpen()) {
            controller.release(rawX(event), rawY(event), event)
            interceptClassicScreens()
        }
        return super.mouseReleased(event)
    }

    override fun mouseDragged(event: MouseButtonEvent, dragX: Double, dragY: Double): Boolean {
        if (ui.map.valid && !ui.modalOpen()) {
            val perGui = ui.map.pxPerGui / ui.map.k * controller.screenScale
            controller.drag(rawX(event), rawY(event), event, dragX * perGui, dragY * perGui)
        }
        return super.mouseDragged(event, dragX, dragY)
    }

    override fun mouseScrolled(mouseX: Double, mouseY: Double, deltaX: Double, deltaY: Double): Boolean {
        val fake = InputCompat.mouseEvent(mouseX, mouseY, 0, 0)
        if (forwardable(fake)) {
            val x = ui.map.layoutX(mouseX) * controller.screenScale
            val y = ui.map.layoutY(mouseY) * controller.screenScale
            if (controller.mouseScrolled(x, y, deltaX, deltaY)) return true
        }
        return super.mouseScrolled(mouseX, mouseY, deltaX, deltaY)
    }

    override fun keyPressed(event: KeyEvent): Boolean {
        val key = event.key()
        if (ui.picker.value != null && key == GLFW.GLFW_KEY_ESCAPE) {
            ui.picker.value = null
            return true
        }
        // Typing a slider value: the slider takes every key (digits, Enter, Escape, arrows), as in classic.
        val editing = ui.inlineEditing()
        if (editing is AbstractWidget && !ui.modalOpen()) {
            InputCompat.keyPressed(editing, event)
            return true
        }
        val renameKey = controller.composerPresetRenameActive &&
            (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == GLFW.GLFW_KEY_ESCAPE)
        val classicOwnsKeys = !ui.textFieldFocused && !ui.modalOpen() && ui.openDropdown.value == null
        if ((renameKey || classicOwnsKeys) && ui.map.valid) {
            if (controller.keyPressed(event)) {
                interceptClassicScreens()
                return true
            }
        }
        return super.keyPressed(event)
    }

    // ---- classic sub-screens ----------------------------------------------------------------

    /**
     * Classic opens pickers and nested stylists as `ScreenPopupHost` popups over the controller.
     * Pickers and nested stylists are shown natively; other classic screens (custom icon
     * picker, preset library, block properties) stay classic and return to this window.
     */
    private fun interceptClassicScreens() {
        val mc = Minecraft.getInstance()
        // Closing a waypoint's stylist also clears the state this checks, so ignore it once closed.
        if (ClientScreenCompat.screen(mc) === this && SettingsPageRouter.showingEmbeddedPresetLibrary(controller)) {
            // Classic "Back to List" turns its popup into the embedded preset list. The window
            // only draws the composer, so show the native Preset Library in the stylist's place.
            controller.forceComposerStylist = true
            if (openNativePresetLibrary(parentScreen, null)) return
        }
        val current = ClientScreenCompat.screen(mc)
        if (current === this || current !is ScreenPopupHost) return
        val content = ScreenPopupHost.activeContent(current)
        when {
            content is HsvColorPickerScreen -> {
                ui.picker.value = StylistPicker.Color(content)
                ClientScreenCompat.show(mc, this)
            }
            content is IconPickerScreen -> {
                ui.picker.value = StylistPicker.Icon(content)
                ClientScreenCompat.show(mc, this)
            }
            content is SettingsScreen && content !is LabelStylistController && content.popupLabelEditor -> {
                val nested = LabelStylistController(this)
                nested.copyModeFrom(content)
                ClientScreenCompat.show(mc, OneClientLabelStylistScreen(this, nested))
            }
            content is PresetLibraryScreen && !libraryRequested -> {
                // The native Preset Library (when ported) replaces the classic one.
                if (openNativePresetLibrary(this, controller.detachedStylistWaypoint?.id)) libraryRequested = true
            }
        }
    }

    // ---- closing ----------------------------------------------------------------------------

    override fun onClosed() {
        super.onClosed()
        val mc = Minecraft.getInstance()
        mc.execute {
            val current = ClientScreenCompat.screen(mc)
            if (current === this || current === controller || isOurChild(current)) return@execute
            closing = true
            controller.finishWithoutNavigation()
            disposeRetainedScene()
        }
    }

    /** Screens opened over the stylist that return to it (classic popups, nested windows). */
    private fun isOurChild(screen: Screen?): Boolean {
        if (screen == null) return false
        val visual = ScreenPopupHost.visualParent(screen)
        if (visual === controller || visual === this) return true
        return screen is OneConfigComposeScreen && screen.previous === this
    }

    /** Header close: classic close (center-when-done, detached save) then back to the parent. */
    fun closeLikeClassic() {
        controller.closeScreen()
    }
}
