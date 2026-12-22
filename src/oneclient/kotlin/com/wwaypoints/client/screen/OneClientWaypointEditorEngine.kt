package com.wwaypoints.client.screen

import com.wwaypoints.WaypointsClient
import com.wwaypoints.client.compat.ClientScreenCompat
import com.wwaypoints.client.compat.GuiCompat
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import com.wwaypoints.client.sharing.PartySyncService
import com.wwaypoints.client.sharing.PartyWarpService
import com.wwaypoints.client.sharing.PresetInvitations
import com.wwaypoints.client.sharing.SharingAvailability
import net.minecraft.client.gui.components.EditBox
import org.polyfrost.design.ui.components.Toasts

/**
 * The classic details panel, kept alive off screen so the native editor runs every edit through
 * the exact Java code the classic panel uses: validation, undo capture, saves, sharing sync,
 * create-draft styling and the visibility rules of [WaypointDetailsActionUpdater].
 *
 * It is never shown. Classic popups opened over it (confirmations, Send, Invite, the classic
 * stylist) draw the native [window] behind them, and when they return here the engine hands the
 * screen straight back to [window].
 */
internal class OneClientEditorEngine(val window: Screen, val contextKey: String, initialSelectedId: String? = null,
    create: WaypointListScreen? = null,
) : WaypointListScreen(initialSelectedId, create?.initialCreatePos, create?.initialCreatePreset) {
    override fun render(guiGraphics: GameGraphics, mouseX: Int, mouseY: Int, delta: Float) {
        GuiCompat.renderScreen(window, guiGraphics, mouseX, mouseY, delta)
    }

    override fun added() {
        super.added()
        val client = Minecraft.getInstance()
        // A classic popup closed back to the engine; return to the native window next frame.
        ClientScreenCompat.runLater(client) { if (ClientScreenCompat.screen(client) === this) ClientScreenCompat.show(client, window) }
    }

    override fun isPauseScreen(): Boolean = window.isPauseScreen
}

/** Owns the engine of the open Waypoints window and keeps it in step with the native selection. */
internal object OneClientEditor {
    private var engine: OneClientEditorEngine? = null

    /** The selection last applied to or reported by the engine, to tell who changed it. */
    private var boundId: String? = null
    private var boundMulti: Set<String> = emptySet()

    /** The engine for the open window, created on first use and replaced when the world changes. */
    fun engine(): OneClientEditorEngine? {
        // The open window's list already runs the classic screen; edit through that same instance
        // so selection, undo and drag state are shared instead of kept in two copies.
        val shared = OneClientWaypointListBackend.current?.takeIf { it.ready() }?.screen as? OneClientEditorEngine
        if (shared != null) {
            if (engine !== shared) {
                engine = shared
                boundId = null
                boundMulti = emptySet()
            }
            return shared
        }
        val client = Minecraft.getInstance()
        if (client.level == null || WaypointsClient.waypointManager == null) return null
        val key = contextKey()
        val current = engine
        val window = currentWindow(current) ?: return null
        if (current != null && current.window === window && current.contextKey == key) return current
        current?.let(::flush)
        val created = OneClientEditorEngine(window, key)
        ClientScreenCompat.initHidden(client, created, client.window.guiScaledWidth, client.window.guiScaledHeight)
        engine = created
        boundId = null
        boundMulti = emptySet()
        return created
    }

    private fun currentWindow(current: OneClientEditorEngine?): Screen? {
        var screen = ScreenPopupHost.visualParent(ClientScreenCompat.screen(Minecraft.getInstance()))
        if (screen is OneClientEditorEngine) screen = screen.window
        if (screen is OneClientWaypointScreen) return screen
        return current?.window ?: screen
    }

    fun contextKey(): String = "${WaypointsClient.getCurrentWorldId()}|${WaypointsClient.getActiveDimensionId()}"

    /** Edits one waypoint, or the create draft when [id] is null, like a click in the classic list. */
    fun bindSingle(e: OneClientEditorEngine, id: String?) {
        if (id == null) {
            if (e.selected != null || e.multiSelectedIds.size > 1 || boundId != null || boundMulti.isNotEmpty()) {
                WaypointListTickController.flushPendingEdits(e)
                e.enterCreateMode(true)
            }
            boundId = null
            boundMulti = emptySet()
            return
        }
        if (e.multiSelectedIds.size > 1) e.clearMultiSelection()
        if (e.selected?.id != id || boundId != id) {
            val waypoint = manager.getById(id) ?: return
            WaypointListTickController.flushPendingEdits(e)
            e.selectWaypoint(waypoint)
        }
        boundId = id
        boundMulti = emptySet()
    }

    /** Edits several items together, the classic bulk editor. */
    fun bindMulti(e: OneClientEditorEngine, ids: Set<String>) {
        if (ids.size <= 1) return bindSingle(e, ids.firstOrNull())
        if (boundMulti == ids && e.multiSelectedIds == ids) return
        WaypointListTickController.flushPendingEdits(e)
        val primary = ids.firstNotNullOfOrNull { manager.getById(it) } ?: return
        if (e.selected?.id != primary.id) e.selectWaypoint(primary)
        e.multiSelectedIds.clear()
        e.multiSelectedIds.addAll(ids)
        e.updateActionButtons()
        boundMulti = ids
        boundId = primary.id
    }

    /** Runs one classic action, sharing undo history with every other wWaypoints editor. */
    fun act(action: (OneClientEditorEngine) -> Unit) {
        val e = engine ?: return
        action(e)
        if (engine === e) e.updateActionButtons()
        report(e)
        OneClientPages.changed()
    }

    /** Drag steps use the shared undo store. Refresh the controls only at the end. */
    fun dragStep(action: (OneClientEditorEngine) -> Unit) {
        val e = engine ?: return
        action(e)
        report(e)
        OneClientPages.changed()
    }

    /** Classic periodic work for an engine the waypoint list does not tick. */
    fun tick() {
        val e = engine ?: return
        e.tick()
        afterTick(e)
    }

    private var ticks = 0
    private var slowStamp = 0L
    private var drawnStamp = Long.MIN_VALUE

    /**
     * After the classic tick: passes on toasts and selection, and redraws the panel only when
     * something it shows changed. Coordinate hints and waypoint data are checked every tick (the
     * create hints follow the player); the classic visibility rules and the sharing, party and
     * invitation state that arrive from the network are re-read every [REFRESH_TICKS] ticks.
     */
    fun afterTick(screen: WaypointListScreen) {
        val e = engine?.takeIf { it === screen } ?: return
        report(e)
        if (++ticks % REFRESH_TICKS == 0) {
            e.updateActionButtons()
            slowStamp = slowStamp(e)
        }
        val stamp = WaypointListViewStamp.of(
            slowStamp, e.createHintsActive, e.createHintX, e.createHintY, e.createHintZ,
            e.liveRefreshHash, e.selected?.id, e.pendingEdit != null,
        )
        if (stamp != drawnStamp) {
            drawnStamp = stamp
            OneClientPages.changed()
        }
    }

    private fun slowStamp(e: OneClientEditorEngine): Long {
        val parts = ArrayList<Any?>()
        val widgets = e.detailsScrollState.widgets() + listOf(
            e.nameField, e.xField, e.yField, e.zField, e.copyCoordsButton, e.waypointVisibleToggle,
            e.createButton, e.deleteButton, e.shareButton, e.closeButton,
        )
        for (widget in widgets) {
            if (widget == null) continue
            parts += widget.shown
            parts += widget.active
            parts += if (widget is EditBox) widget.value else widget.message.string
        }
        parts += SharingAvailability.blocked()
        parts += PartySyncService.get().snapshot()
        parts += PartyMembershipPrompt.visible()
        parts += PartyWarpService.get().disabledReason()
        parts += PresetInvitations.get().count()
        parts += OneClientEditorSharing.attribution(e)
        val folder = e.selected
        if (folder != null && e.sharedFolderEditor?.active() == true) {
            val now = System.currentTimeMillis()
            for (row in FolderPeoplePreview.rows(folder)) {
                parts += row
                parts += PartyMemberPresence.offlineLabel(row.offlineUntilMs(), now)
            }
        }
        return WaypointListViewStamp.of(0L, *parts.toTypedArray())
    }

    /** Flushes pending edits; the engine stays usable for popups that still point at it. */
    fun flush(e: OneClientEditorEngine? = engine) {
        if (e == null) return
        WaypointListDeleteActions.flushPendingDeleteAnimation(e)
        WaypointListTickController.flushPendingEdits(e)
    }

    /**
     * The create menu's "Create Waypoint": opens the classic create draft, as
     * [WaypointCreateMenuScreen] does, so Create applies the creation style, scope checks and undo.
     */
    fun enterCreateDraft() {
        engine() ?: return
        act {
            WaypointListTickController.flushPendingEdits(it)
            it.enterCreateMode(true)
        }
    }

    fun undo() = act { it.undo() }

    fun redo() = act { it.redo() }

    /** Shows engine toasts and passes selection changes made by classic code to the native list. */
    private fun report(e: OneClientEditorEngine) {
        e.statusToastText?.let {
            e.statusToastText = null
            Toasts.show(it)
        }
        val multi = e.multiSelectedIds.size > 1
        if (multi) return
        val id = e.selected?.id
        if (id != boundId || boundMulti.isNotEmpty()) {
            boundId = id
            boundMulti = emptySet()
            if (selectedId.value != id) selectedId.value = id
            OneClientPages.changed()
        }
    }

}

/** Ticks between re-reads of the classic visibility rules and network-driven state (500 ms). */
private const val REFRESH_TICKS = 10
