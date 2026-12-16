package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.wwaypoints.WaypointsClient
import com.wwaypoints.client.UiScale
import com.wwaypoints.client.sharing.PresetInvitations
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import org.lwjgl.glfw.GLFW
import org.polyfrost.design.ui.components.Badge
import org.polyfrost.design.ui.components.BadgeTone
import org.polyfrost.design.ui.components.Divider
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TooltipPlacement
import org.polyfrost.design.ui.theme.PolyTheme

/**
 * The wWaypoints menu as its own window in the active OneClient theme, at the classic menu's
 * size and in the classic arrangement: a title bar with settings and close, the waypoint list
 * on the left and the details panel on the right. The list is driven by a hidden classic
 * [WaypointListScreen] (see [OneClientWaypointListBackend]) so every list rule matches.
 */
internal class OneClientWaypointScreen(parent: Screen?, create: WaypointListScreen? = null) : OneClientWindowScreen("Waypoints", parent, "list") {
    private val backend = OneClientWaypointListBackend(this, create)

    override val showHeader: Boolean get() = false

    /**
     * Scales with the classic menu so the list and details keep the classic proportions. The
     * compact classic layouts (large UI scale on a small screen) pack the same rows into fewer
     * units, so the native content shrinks just enough to still fit without scrolling.
     */
    override fun dpPerClassicUnit(classicWidth: Int, classicHeight: Int): Float =
        maxOf(DP_PER_CLASSIC_UNIT, MIN_WINDOW_DP_WIDTH / classicWidth.coerceAtLeast(1), MIN_WINDOW_DP_HEIGHT / classicHeight.coerceAtLeast(1))

    override fun classicSize(layoutWidth: Int, layoutHeight: Int): Pair<Int, Int> {
        val frame = WaypointListInitLayout.frame(
            layoutWidth, layoutHeight, 1f,
            UiScale.usesLargeMenuLayout(Minecraft.getInstance(), WaypointsClient.getConfig()),
        )
        return frame.windowWidth() to frame.windowHeight()
    }

    override fun init() {
        super.init()
        backend.init()
    }

    override fun tick() {
        super.tick()
        backend.tick()
    }

    /**
     * Focused text fields get every key first, as a focused EditBox does in the classic menu, so
     * Delete and Ctrl+A/C/X/V/Z edit the text instead of the list. The list shortcuts run only
     * for keys no OneClient control used.
     */
    override fun keyPressed(event: KeyEvent): Boolean {
        if (super.keyPressed(event)) return true
        return event.key() != GLFW.GLFW_KEY_ESCAPE && backend.keyPressed(event.key(), event.modifiers())
    }

    /**
     * Reached for Escape only after OneClient's own menus and popups passed on it. Like the
     * classic menu, an unfinished create draft then asks before the window closes.
     */
    override fun handleKeyPressed(key: Int, modifiers: Int): Boolean {
        if (key == GLFW.GLFW_KEY_ESCAPE && backend.escape(modifiers)) return true
        return super.handleKeyPressed(key, modifiers)
    }

    override fun keyReleased(event: KeyEvent): Boolean {
        backend.keyReleased(event.key(), event.modifiers())
        return super.keyReleased(event)
    }

    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean {
        // Mouse back/forward buttons walk the folder navigation, as in the classic menu.
        val button = event.button()
        if ((button == GLFW.GLFW_MOUSE_BUTTON_4 || button == GLFW.GLFW_MOUSE_BUTTON_5) && backend.navigationButton(button)) return true
        return super.mouseClicked(event, doubleClick)
    }

    override fun removed() {
        backend.persist()
        super.removed()
    }

    override fun onClosed() {
        super.onClosed()
        backend.closeIfLeft()
    }

    @Composable
    override fun ColumnScope.Body() {
        TitleBar()
        Divider()
        OneClientWaypointsMenu(backend, Modifier.weight(1f))
    }

    /** Classic title bar: centred "wWaypoints", settings (with preset invitation badge) and close. */
    @Composable
    private fun TitleBar() {
        val theme = PolyTheme.current
        val invites = live { PresetInvitations.get().count() }
        Box(Modifier.fillMaxWidth()) {
            Text(
                "wWaypoints",
                Modifier.align(Alignment.Center),
                color = theme.textColor,
                style = PolyTheme.typography.titleSmall,
                maxLines = 1,
                legacyFormatting = false,
            )
            Row(
                Modifier.align(Alignment.CenterEnd),
                horizontalArrangement = Arrangement.spacedBy(theme.spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    // At the window's right edge a centred tooltip would hang past it.
                    IconButton("settings", "Settings", ::openSettings, tooltipPlacement = TooltipPlacement.BelowEnd)
                    if (invites > 0) {
                        Badge(invites.toString(), Modifier.align(Alignment.TopStart).offset(x = (-4).dp, y = (-2).dp), tone = BadgeTone.Danger)
                    }
                }
                IconButton("close", "Close wWaypoints", ::dismiss, tooltipPlacement = TooltipPlacement.BelowEnd)
            }
        }
    }

    private fun openSettings() {
        if (backend.ready()) WaypointListTickController.flushPendingEdits(backend.screen)
        // The gear's badge means an invitation is waiting; land where it can be reviewed.
        OneClientPages.open(if (PresetInvitations.get().count() > 0) OneClientPages.PRESETS else OneClientPages.GENERAL)
    }
}

/** Native controls (28 to 32 dp tall) then occupy about the classic 20-unit control row. */
private const val DP_PER_CLASSIC_UNIT = 1.3f

/** The native content needs about this much room: the full classic window (920 x 560) at 1.3 dp per unit. */
private const val MIN_WINDOW_DP_WIDTH = 920f * DP_PER_CLASSIC_UNIT
private const val MIN_WINDOW_DP_HEIGHT = 560f * DP_PER_CLASSIC_UNIT
