package com.wwaypoints.client.screen

import com.wwaypoints.client.compat.ClientScreenCompat
import com.wwaypoints.WaypointsClient
import com.wwaypoints.client.Waypoint
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.MouseButtonEvent

/**
 * The classic Label Stylist, kept headless behind the native window.
 *
 * It is the same `SettingsScreen` composer popup classic opens (`popupLabelEditor` on the
 * `WAYPOINTS_LABEL_STYLIST` page), so every edit, undo step, preset rule and save runs through
 * the classic Java code. It never draws: the native window draws its state with design-ui and
 * forwards input to it. When a classic sub-screen (custom icon picker, preset library, block
 * properties) closes back to it, it hands the screen straight back to the native window.
 */
internal class LabelStylistController(parent: Screen?) : SettingsScreen(parent, false) {
    /** The native window that shows this controller; set right after construction. */
    var window: Screen? = null

    init {
        // Before 1.21.11 Minecraft sets these only when a screen is shown, which this one never is.
        //? if <1.21.11 {
        /*minecraft = Minecraft.getInstance()
        font = Minecraft.getInstance().font
        *///?}
        popupLabelEditor = true
        page = Page.WAYPOINTS_LABEL_STYLIST
        lastPage = Page.WAYPOINTS_LABEL_STYLIST
        stylistOpenAnimStartMs = 0L
    }

    override fun nativeComposerLayout() = true

    override fun init() {
        super.init()
        val mc = Minecraft.getInstance()
        val target = window
        if (target != null && ClientScreenCompat.screen(mc) === this) {
            mc.execute { if (ClientScreenCompat.screen(mc) === this) ClientScreenCompat.show(mc, target) }
        }
    }

    override fun render(guiGraphics: GameGraphics, mouseX: Int, mouseY: Int, delta: Float) {}

    /** Rebuilds the classic widgets exactly as classic does after a change. */
    fun rebuild() = init()

    /** Classic `mouseClicked` with an event in classic raw (pre-`screenScale`) coordinates. */
    fun click(x: Double, y: Double, event: MouseButtonEvent, doubleClick: Boolean): Boolean =
        mouseClicked(MouseButtonEvent(x, y, event.buttonInfo()), doubleClick)

    fun release(x: Double, y: Double, event: MouseButtonEvent): Boolean =
        mouseReleased(MouseButtonEvent(x, y, event.buttonInfo()))

    fun drag(x: Double, y: Double, event: MouseButtonEvent, dx: Double, dy: Double): Boolean =
        mouseDragged(MouseButtonEvent(x, y, event.buttonInfo()), dx, dy)

    /** Copies the mode of another classic stylist (for example a nested special-waypoint stylist). */
    fun copyModeFrom(source: SettingsScreen) {
        forceComposerStylist = source.forceComposerStylist
        detachedStylistWaypoint = source.detachedStylistWaypoint
        detachedStylistOnSave = source.detachedStylistOnSave
        specialStylistKind = source.specialStylistKind
        // Classic binds a special stylist's save to its own screen; keep it on this controller.
        if (specialStylistKind != null) detachedStylistOnSave = Runnable { persistSpecialStylistWaypointFromLifecycle() }
    }

    /**
     * Classic `SettingsScreenLifecycle.close` without its navigation: center-when-done and the
     * detached (per-waypoint) save and config restore. Safe to run more than once.
     */
    fun finishWithoutNavigation() {
        val config = WaypointsClient.getConfig()
        SettingsDetachedStylistState.takeOthersChanges(this, config)
        if (config != null && config.defaultLabelComposition != null && config.labelStylistCenterWhenDone) {
            val comp = config.defaultLabelComposition
            if (SettingsComposerTransformModel.centerCompositionBounds(
                    comp, { composerLayout(config, comp) }, true, true,
                    { SettingsComposerCanvasViewport.computeElementRects(this, config, comp) },
                )
            ) {
                SettingsComposerChangeCoordinator.save(this, config, comp)
            }
        }
        if (detachedStylistActive()) {
            SettingsStylistPreviewColorController.maybeSavePreviewColor(this, true)
            restoreDetachedStylistConfig()
            detachedStylistWaypoint = null
        }
    }

    companion object {
        /** Global stylist: edits the active label preset, like `SettingsScreen.labelPresetStylist(parent, null)`. */
        fun global(parent: Screen?) = LabelStylistController(parent).apply { forceComposerStylist = true }

        /** Per-waypoint stylist, like `SettingsScreen.waypointLabelStylist`. */
        fun waypoint(parent: Screen?, waypoint: Waypoint, onSave: Runnable) = LabelStylistController(parent).apply {
            detachedStylistWaypoint = waypoint
            detachedStylistOnSave = onSave
        }
    }
}

/**
 * Maps between the classic layout space of the controller and the native window.
 *
 * The native body holds a virtual canvas of `rc` layout units, scaled uniformly to fit; [k] is
 * window pixels per layout unit and ([ox], [oy]) the window pixel of `rc`'s top-left corner.
 * Classic input coordinates are layout units times the classic `screenScale`.
 */
internal class StylistMapping {
    var rcX = 0
    var rcY = 0
    var rcW = 1
    var rcH = 1
    var ox = 0f
    var oy = 0f
    var k = 1f
    /** Window pixels per Minecraft GUI unit. */
    var pxPerGui = 1f
    var valid = false

    fun layoutX(guiX: Double): Double = rcX + (guiX * pxPerGui - ox) / k
    fun layoutY(guiY: Double): Double = rcY + (guiY * pxPerGui - oy) / k
    fun windowX(layoutX: Double): Float = (ox + (layoutX - rcX) * k).toFloat()
    fun windowY(layoutY: Double): Float = (oy + (layoutY - rcY) * k).toFloat()
}
