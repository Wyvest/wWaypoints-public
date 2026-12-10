package com.wwaypoints.client.screen

import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import com.mojang.blaze3d.platform.InputConstants
import com.wwaypoints.WaypointsClient
import com.wwaypoints.client.Waypoint
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.client.input.MouseButtonInfo
import org.lwjgl.glfw.GLFW
import org.polyfrost.oneconfig.api.ui.v1.platform.OneConfigComposeScreen
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeoutOrNull
import java.lang.ref.WeakReference
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The classic waypoint list, kept off screen and driven by the OneClient window.
 *
 * Every list rule (tree building, folding, selection, marquee, drag and drop, context menu
 * entries, shortcuts, undo, deletion and creation) stays in the classic Java controllers.
 * The OneClient list only draws [screen]'s state with design-ui components and forwards
 * pointer and key input to it in classic layout units. The list viewport maps linearly onto
 * the classic list rectangle ([unit] physical pixels per classic unit), so hit tests such as
 * fold controls, drop zones and drag-out-of-container behave exactly as in the classic menu.
 */
internal class OneClientWaypointListBackend(front: Screen) {
    private val frontRef = WeakReference(front)
    /** Shared with the editor through [OneClientEditor.engine]. */
    val screen: WaypointListScreen = OneClientEditorEngine(front, OneClientEditor.contextKey(), selectedId.value)

    /** Bumped whenever the list must re-read the classic state. */
    val revision = mutableIntStateOf(0)

    /** Context menu anchor in viewport pixels while the classic menu is open. */
    val menuAnchor = mutableStateOf<Offset?>(null)

    /** Search text owned by the OneClient field; re-applied when the classic list re-initialises. */
    var query = ""
        private set

    /** Physical pixels per classic layout unit. */
    var unit = 1f
        private set
    var viewportSize = IntSize.Zero
        private set
    var viewportOrigin = Offset.Zero
        private set

    /** Last pointer position over the list, in viewport pixels; null when outside. */
    var hover: Offset? = null
    /** Pointer position of the active press or drag, in viewport pixels. */
    var dragPointer = Offset.Zero
        private set
    private var syncedSelection: String? = selectedId.value
    private var lastPressMs = 0L
    private var lastPressButton = -1
    private var lastPressAt = Offset.Zero
    private var initialized = false
    private var closed = false

    fun init() {
        val front = frontRef.get() ?: return
        // Re-init (returning from a child window, or a resize) must keep the current selection.
        // Without this the classic init reselects initialSelectedId, the item selected when the
        // window first opened, so the list jumps there and the editor shows its fields.
        val multi = if (initialized) screen.multiSelectedIds.toList() else emptyList()
        if (initialized) screen.prepareResumeAfterChild(screen.selected == null, screen.selected?.id)
        screen.init(front.width, front.height)
        if (multi.size > 1) {
            screen.multiSelectedIds.clear()
            screen.multiSelectedIds.addAll(multi.filter { WaypointsClient.waypointManager.getById(it) != null })
            screen.updateActionButtons()
        }
        initialized = true
        closed = false
        if (query.isNotEmpty() && screen.searchBox != null && screen.searchBox.value != query) screen.searchBox.value = query
        if (screen.isAnyTextInputFocused) screen.clearTextInputFocus()
        current = this
        ScreenPopupHost.setParentRedirect { target -> if (target === screen) frontRef.get() ?: target else target }
        applyGeometry()
        changed()
    }

    fun ready(): Boolean = initialized && screen.searchBox != null

    /**
     * Runs the classic menu's close work once the window is really gone. The front screen is
     * also "removed" while one of its popups or child windows is shown; those keep the list
     * alive, so the check runs after Minecraft has switched screens.
     */
    fun closeIfLeft() {
        val mc = Minecraft.getInstance()
        mc.execute {
            val front = frontRef.get()
            if (front != null && ownedBy(mc.screen, front)) return@execute
            close()
        }
    }

    private fun close() {
        if (!initialized || closed) return
        closed = true
        WaypointListDeleteActions.flushPendingDeleteAnimation(screen)
        WaypointListTickController.flushPendingConfig(screen)
        WaypointListTickController.persistUndoHistoryForCurrentContext(screen)
        WaypointsClient.onWaypointMenuClosed(Minecraft.getInstance())
        if (current === this) {
            current = null
            ScreenPopupHost.setParentRedirect(null)
        }
    }

    fun persist() {
        if (initialized) WaypointListTickController.persistUndoHistoryForCurrentContext(screen)
    }

    /** The [viewStamp] the list last redrew for. */
    private var drawnStamp = Long.MIN_VALUE

    /**
     * Classic periodic work, then a redraw only if something the list shows changed: a rebuild
     * (live refresh, deferred delete), selection, invitations, a toast, or the hovered row's
     * distance while the player moves. An idle window no longer redraws every tick.
     */
    fun tick() {
        if (!ready()) return
        val pendingDelete = screen.pendingDeleteCommitAtMs > 0L
        screen.tick()
        // A committed delete animation removes waypoints; the editor must drop them at once.
        if (pendingDelete && screen.pendingDeleteCommitAtMs == 0L) OneClientPages.changed()
        val stamp = viewStamp()
        if (stamp != drawnStamp) {
            drawnStamp = stamp
            bump()
        }
        OneClientEditor.afterTick(screen)
    }

    private fun viewStamp(): Long {
        val pointer = hover
        val hovered = if (pointer != null && !screen.draggingActive) screen.entryAt(classicX(pointer.x), classicY(pointer.y)) else null
        val distance = hovered?.let { WaypointListHoverDistance.label(screen, it.waypoint, true) } ?: ""
        val toggle = screen.folderToggleButton
        return WaypointListViewStamp.of(
            WaypointListViewStamp.entries(screen.listEntries),
            screen.liveRefreshHash, WaypointListViewStamp.markers(screen.listEntries, WaypointListViewStamp::marker), distance, screen.selected?.id, screen.passiveSelectedId, screen.multiSelectedIds.toSet(),
            screen.renderedInvitationCount, screen.renderedIncomingInvitationCount, screen.invitationButton?.visible,
            screen.pendingDeleteCommitAtMs, toggle?.visible, toggle?.active,
            // The toast must disappear when it expires, after the frame loop has gone idle.
            screen.statusToastText?.takeIf { System.currentTimeMillis() <= screen.statusToastUntilMs },
        )
    }

    fun bump() {
        revision.intValue++
    }

    /** List and editor both re-read state after a user action. */
    fun changed() {
        syncSelection()
        bump()
        wakeFrames()
        OneClientPages.changed()
    }

    /** Wakes the list's frame loop, which only polls every 100 ms while nothing animates. */
    private val inputSignal = Channel<Unit>(Channel.CONFLATED)

    fun wakeFrames() {
        inputSignal.trySend(Unit)
    }

    suspend fun awaitInput(timeoutMs: Long) {
        withTimeoutOrNull(timeoutMs) { inputSignal.receive() }
    }

    /**
     * The classic fold animation advances by the time since its last update. Classic updates every
     * frame; the idle list polls only every 100 ms, so without this a fold started between polls
     * would skip most of its 140 ms in the first frame. Bring the clock to now before the input.
     */
    private fun syncFoldClock() {
        if (ready()) screen.updateFoldAnimations()
    }

    /** The header's expand/collapse-all button. */
    fun toggleAllFolders() {
        if (!ready()) return
        syncFoldClock()
        screen.toggleAllFoldersFolded()
        changed()
    }

    fun search(text: String) {
        query = text
        if (!ready()) return
        if (screen.searchBox.value != text) screen.searchBox.value = text
        changed()
    }

    /** Keeps the shared [selectedId] and the classic primary selection in step, both ways. */
    fun syncSelection() {
        if (!ready()) return
        val external = selectedId.value
        if (external != syncedSelection) {
            val target = external?.let { WaypointsClient.waypointManager.getById(it) }
            screen.clearMultiSelection()
            if (target != null || screen.selected != null) screen.selectWaypoint(target)
            syncedSelection = external
        }
        val ownId = screen.selected?.id
        if (ownId != selectedId.value) selectedId.value = ownId
        syncedSelection = ownId
        val multi = screen.multiSelectedIds.toSet()
        if (multi != selectedIds.value) selectedIds.value = multi
    }

    /** Per-frame upkeep the classic renderer performs; returns true while something animates. */
    fun frame(now: Long): Boolean {
        if (!ready()) return false
        syncSelection()
        applyGeometry()
        screen.updateFoldAnimations()
        screen.updateFolderToggleButtonState()
        screen.ensureLayoutCache()
        val clamped = screen.clampListScroll(screen.listScroll, screen.layoutContentHeight.roundToInt())
        if (clamped != screen.listScroll) {
            screen.listScroll = clamped
            screen.ensureLayoutCache()
        }
        screen.currentDropTarget = if (screen.draggingActive) {
            screen.computeDropTarget(classicX(dragPointer.x), classicY(dragPointer.y), multiDragging())
        } else {
            null
        }
        if (!screen.contextMenuOpen && menuAnchor.value != null) menuAnchor.value = null
        redrawIfLayoutChanged()
        return screen.draggingActive || screen.marqueeActive || screen.pendingListBlankClick
            || screen.folderAnimTargets.isNotEmpty() || screen.groupAnimTargets.isNotEmpty()
            || screen.pendingDeleteCommitAtMs > 0L
            || now - screen.lastDropSuccessAtMs < 300L || now - screen.lastDropRejectedAtMs < 320L
            || now - screen.lastDimConvertHighlightAtMs < 2000L
            || (screen.statusToastText != null && now <= screen.statusToastUntilMs)
    }

    /** The [layoutStamp] the list last redrew for. */
    private var drawnLayout = Long.MIN_VALUE

    /**
     * The scale and row positions are worked out here, after the list has been measured and the
     * classic rows rebuilt, so the pass that drew the rows may have used an older scale or no rows
     * at all (the window opening, a resize, a rebuild between ticks). Redraw once they settle.
     */
    private fun redrawIfLayoutChanged() {
        val stamp = layoutStamp()
        if (stamp == drawnLayout) return
        drawnLayout = stamp
        bump()
    }

    private fun layoutStamp(): Long = WaypointListViewStamp.of(
        unit.toRawBits().toLong(), screen.listHeight, screen.listScroll, screen.layoutContentHeight,
        screen.layoutRowTops, screen.layoutRowClipTops, screen.layoutRowClipBottoms,
    )

    /** Records the measured viewport; a new size is picked up by the next [frame] at once. */
    fun measured(size: IntSize, origin: Offset) {
        viewportOrigin = origin
        if (size == viewportSize) return
        viewportSize = size
        wakeFrames()
    }

    fun multiDragging(): Boolean = screen.draggingActive && screen.draggingEntry?.waypoint != null && screen.dragSelectionIds.size > 1

    private fun applyGeometry() {
        if (viewportSize.width <= 0 || screen.listWidth <= 0) return
        unit = viewportSize.width / screen.listWidth.toFloat()
        screen.listHeight = max(0, (viewportSize.height / unit).toInt())
    }

    fun classicX(localX: Float): Double = screen.listLeft + localX / unit.toDouble()
    fun classicY(localY: Float): Double = screen.listTop + localY / unit.toDouble()
    fun localY(classicY: Double): Float = ((classicY - screen.listTop) * unit).toFloat()
    fun px(units: Number): Float = units.toFloat() * unit

    /** Moves a classic header widget onto its OneClient counterpart so drop targets line up. */
    fun alignWidget(widget: AbstractWidget?, windowRect: Rect) {
        if (widget == null || unit <= 0f || !ready()) return
        val x = screen.listLeft + ((windowRect.left - viewportOrigin.x) / unit).roundToInt()
        val y = screen.listTop + ((windowRect.top - viewportOrigin.y) / unit).roundToInt()
        widget.setRectangle(max(1, (windowRect.width / unit).roundToInt()), max(1, (windowRect.height / unit).roundToInt()), x, y)
    }

    fun press(local: Offset, button: Int): Boolean {
        if (!ready()) return false
        applyGeometry()
        val now = System.currentTimeMillis()
        val doubleClick = button == lastPressButton && now - lastPressMs < DOUBLE_CLICK_MS
            && abs(local.x - lastPressAt.x) < px(4) && abs(local.y - lastPressAt.y) < px(4)
        lastPressMs = if (doubleClick) 0L else now
        lastPressButton = button
        lastPressAt = local
        dragPointer = local
        if (screen.isAnyTextInputFocused) screen.clearTextInputFocus()
        syncFoldClock()
        val handled = screen.mouseClicked(event(local, button), doubleClick)
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && screen.contextMenuOpen) menuAnchor.value = local
        changed()
        return handled
    }

    fun drag(local: Offset, button: Int, delta: Offset) {
        if (!ready()) return
        dragPointer = local
        val scale = screen.screenScale.toDouble()
        // Starting a folder drag folds it; keep that animation on the frame clock too.
        syncFoldClock()
        screen.mouseDragged(event(local, button), delta.x / unit * scale, delta.y / unit * scale)
        bump()
        wakeFrames()
    }

    fun release(local: Offset, button: Int) {
        if (!ready()) return
        dragPointer = local
        syncFoldClock()
        screen.mouseReleased(event(local, button))
        screen.currentDropTarget = null
        changed()
    }

    fun scroll(local: Offset, notches: Float) {
        if (!ready() || notches == 0f) return
        applyGeometry()
        val scale = screen.screenScale.toDouble()
        screen.mouseScrolled(classicX(local.x) * scale, classicY(local.y) * scale, 0.0, notches.toDouble())
        // Row positions are cached per scroll offset and the idle frame loop no longer redraws,
        // so lay the rows out for the new offset before this redraw.
        screen.ensureLayoutCache()
        bump()
    }

    fun scrollTo(offsetPx: Double) {
        if (!ready()) return
        screen.listScroll = screen.clampListScroll(offsetPx / unit, screen.layoutContentHeight.roundToInt())
        screen.ensureLayoutCache()
        bump()
    }

    /** Runs one classic context menu entry, as the classic menu does on click. */
    fun runMenuAction(action: ContextAction) {
        action.action.run()
        screen.closeContextMenu()
        menuAnchor.value = null
        changed()
    }

    fun dismissMenu() {
        if (screen.contextMenuOpen) screen.closeContextMenu()
        menuAnchor.value = null
        bump()
    }

    /** Classic list shortcuts for a key no focused OneClient control consumed. */
    fun keyPressed(key: Int, modifiers: Int): Boolean {
        if (!ready() || key == GLFW.GLFW_KEY_ESCAPE) return false
        val listShortcut = UiInputUtil.isCtrlDown() && key in LIST_CTRL_KEYS
        if (!listShortcut && key != GLFW.GLFW_KEY_DELETE) return false
        // No OneClient text field took the key, so a field the engine still marks focused is stale.
        if (screen.isAnyTextInputFocused) screen.clearTextInputFocus()
        val handled = WaypointListKeyHandler.keyPressed(screen, Minecraft.getInstance(), KeyEvent(key, 0, modifiers)) { false }
        if (handled) changed()
        return handled
    }

    /**
     * Classic Escape order before the window closes: an open classic menu closes first, then an
     * unfinished create draft opens the "Waypoint not created" confirmation.
     */
    fun escape(modifiers: Int): Boolean {
        if (!ready()) return false
        val handled = WaypointListKeyHandler.keyPressed(screen, Minecraft.getInstance(), KeyEvent(GLFW.GLFW_KEY_ESCAPE, 0, modifiers)) { false }
        if (handled) changed()
        return handled
    }

    fun keyReleased(key: Int, modifiers: Int) {
        if (ready()) screen.keyReleased(KeyEvent(key, 0, modifiers))
    }

    fun navigationButton(button: Int): Boolean {
        if (!ready()) return false
        val handled = WaypointListNavigationActions.handleMouseNavigationButton(screen, button)
        if (handled) changed()
        return handled
    }

    /** Called by [edit] before the editor changes a waypoint: one undo step per field session. */
    fun beforeEdit() {
        if (ready()) screen.pushUndoStateForEditIfNeeded("oneclient:" + (selectedId.value ?: "create"))
    }

    /** Called by [edit] afterwards: sharing, party colour memory and the list order update as in the classic editor. */
    fun afterEdit() {
        if (!ready()) return
        screen.markDirty()
        screen.requestRefresh()
        bump()
    }

    /**
     * Classic input handlers divide event coordinates by `screenScale` (they expect GUI units),
     * so layout-unit positions are scaled up here; otherwise every hit test misses the list.
     */
    private fun event(local: Offset, button: Int): MouseButtonEvent {
        val scale = screen.screenScale.toDouble()
        return MouseButtonEvent(classicX(local.x) * scale, classicY(local.y) * scale, MouseButtonInfo(button, modifiers()))
    }

    companion object {
        private const val DOUBLE_CLICK_MS = 250L

        /** Whether [screen] is [front] itself or a popup or child window opened over it. */
        private fun ownedBy(screen: Screen?, front: Screen): Boolean {
            var current = screen
            repeat(16) {
                if (current == null) return false
                if (current === front) return true
                val next = when (val s = current) {
                    is ScreenPopupHost -> ScreenPopupHost.visualParent(s)
                    is OneConfigComposeScreen -> s.previous
                    else -> null
                }
                if (next === current) return false
                current = next
            }
            return false
        }
        private val LIST_CTRL_KEYS = setOf(GLFW.GLFW_KEY_A, GLFW.GLFW_KEY_C, GLFW.GLFW_KEY_X, GLFW.GLFW_KEY_V, GLFW.GLFW_KEY_Z)

        /** The open Waypoints window's backend, if any. */
        var current: OneClientWaypointListBackend? = null
            private set

        fun modifiers(): Int {
            val window = Minecraft.getInstance().window
            var mods = 0
            if (InputConstants.isKeyDown(window, GLFW.GLFW_KEY_LEFT_SHIFT) || InputConstants.isKeyDown(window, GLFW.GLFW_KEY_RIGHT_SHIFT)) mods = mods or GLFW.GLFW_MOD_SHIFT
            if (UiInputUtil.isCtrlDown()) mods = mods or GLFW.GLFW_MOD_CONTROL
            if (InputConstants.isKeyDown(window, GLFW.GLFW_KEY_LEFT_ALT) || InputConstants.isKeyDown(window, GLFW.GLFW_KEY_RIGHT_ALT)) mods = mods or GLFW.GLFW_MOD_ALT
            return mods
        }
    }
}

/** Ids of every waypoint in the list's multi-selection (empty for a single selection). */
internal val selectedIds = mutableStateOf<Set<String>>(emptySet())

/** The classic list's current primary waypoint, if the window is open. */
internal fun listSelectedWaypoint(): Waypoint? = OneClientWaypointListBackend.current?.screen?.selected
