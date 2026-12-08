package com.wwaypoints.client.screen

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.v2.ScrollbarAdapter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isTertiaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.wwaypoints.WaypointsClient
import com.wwaypoints.client.Waypoint
import com.wwaypoints.client.WaypointColors
import com.wwaypoints.client.sharing.PartyNewWaypointPlacement
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import net.minecraft.client.Minecraft
import org.polyfrost.design.ui.components.ContextMenu
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.MenuAction
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.popupSurface
import org.polyfrost.design.ui.components.themedScrollbarStyle
import org.polyfrost.design.ui.theme.PolyTheme
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// The waypoint tree of the OneClient Waypoints window. Rows, drop feedback and every pointer
// rule come from the classic list (see OneClientWaypointListBackend); this file only draws them.

/** The list viewport: rows, drag and drop feedback, marquee, context menu and scrollbar. */
@Composable
internal fun WaypointListViewport(backend: OneClientWaypointListBackend, modifier: Modifier = Modifier) {
    backend.observe()
    LaunchedEffect(backend) {
        while (isActive) {
            val animating = backend.frame(System.currentTimeMillis())
            if (animating) {
                backend.bump()
                delay(16L)
            } else {
                // Idle: poll slowly, but wake at once after input so a fold animation starts on the next frame.
                backend.awaitInput(100L)
            }
        }
    }
    val revision = backend.revision.intValue
    val theme = PolyTheme.current
    Box(
        modifier.fillMaxSize().clipToBounds()
            .background(theme.textColor.copy(alpha = 0.03f), theme.shapes.small)
            .border(1.dp, theme.borderColor, theme.shapes.small),
    ) {
        Box(
            Modifier.fillMaxSize()
                .onGloballyPositioned {
                    backend.viewportSize = it.size
                    backend.viewportOrigin = it.positionInWindow()
                }
                .listPointerInput(backend),
        ) {
            if (backend.ready()) ListContent(backend, revision)
        }
        if (backend.ready()) {
            val adapter = remember(backend) { ListScrollbarAdapter(backend) }
            VerticalScrollbar(
                adapter,
                Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(vertical = 2.dp, horizontal = 1.dp),
                style = themedScrollbarStyle(),
            )
            ListContextMenu(backend, revision)
        }
    }
}

/** Forwards presses, drags, releases and wheel turns to the classic list, in viewport pixels. */
private fun Modifier.listPointerInput(backend: OneClientWaypointListBackend): Modifier = pointerInput(backend) {
    awaitPointerEventScope {
        val down = BooleanArray(3)
        var last = Offset.Zero
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull() ?: continue
            val pos = change.position
            when (event.type) {
                PointerEventType.Scroll -> {
                    backend.scroll(pos, -change.scrollDelta.y)
                    change.consume()
                }
                PointerEventType.Exit -> {
                    backend.hover = null
                    backend.bump()
                }
                else -> {
                    val inside = pos.x >= 0f && pos.y >= 0f && pos.x < size.width && pos.y < size.height
                    backend.hover = if (inside) pos else null
                    val buttons = event.buttons
                    val now = booleanArrayOf(buttons.isPrimaryPressed, buttons.isSecondaryPressed, buttons.isTertiaryPressed)
                    var pressed = false
                    for (button in 0 until 3) {
                        if (now[button] && !down[button]) {
                            backend.press(pos, button)
                            pressed = true
                        } else if (!now[button] && down[button]) {
                            backend.release(pos, button)
                        }
                    }
                    val held = (0 until 3).firstOrNull { now[it] && down[it] }
                    if (!pressed && held != null && pos != last) backend.drag(pos, held, pos - last)
                    if (held == null && !pressed) backend.bump()
                    now.copyInto(down)
                    last = pos
                    if (now.any { it }) change.consume()
                }
            }
        }
    }
}

@Composable
private fun BoxScope.ListContent(backend: OneClientWaypointListBackend, revision: Int) {
    backend.observe()
    val screen = backend.screen
    val theme = PolyTheme.current
    val now = System.currentTimeMillis()
    val entries = screen.listEntries
    val rowTops = screen.layoutRowTops
    if (entries.isEmpty() || rowTops == null) {
        Text(
            "No waypoints yet",
            Modifier.offset(x = backend.dp(8), y = backend.dp(6)),
            color = theme.mutedText,
            legacyFormatting = false,
        )
        return
    }
    val multiDragging = backend.multiDragging()
    val resolved = screen.currentDropTarget
    val feedback = WaypointListDropFeedbackModel.renderState(resolved, screen.isCustomSortOrder, screen.dragSelectionHasFolder, screen.isRootScope)
    if (feedback.blockHighlightActive()) ContainerBlockHighlight(backend, feedback.blockTargetEntry(), feedback.blockInvalid())
    val hover = backend.hover
    val mouseX = hover?.let { backend.classicX(it.x) } ?: -1.0
    val mouseY = hover?.let { backend.classicY(it.y) } ?: -1.0
    val overList = hover != null && screen.isMouseOverList(mouseX, mouseY)
    val listTop = screen.listTop
    val listBottom = screen.listTop + screen.listHeight
    for (i in entries.indices) {
        val entry = entries[i] ?: continue
        if (i >= rowTops.size) break
        val baseY = rowTops[i]
        if (baseY + screen.listRowHeight < listTop || baseY > listBottom) continue
        val entryAnim = screen.layoutRowReveal?.takeIf { i < it.size }?.get(i) ?: 1f
        if (!entry.folderHeader && !entry.groupHeader && entryAnim <= 0f) continue
        val marqueeY = (baseY - ((1f - entryAnim) * 6f).roundToInt()).roundToInt()
        val state = WaypointListRowRenderState.create(
            entry, baseY, entryAnim, screen.listRowHeight, screen.listLeft, screen.listWidth,
            mouseY.toInt(), overList, feedback.blockHighlightActive(),
            screen.selected?.id, screen.passiveSelectedId, screen.multiSelectedIds,
            screen.draggingActive, screen.draggingEntry, multiDragging, feedback.dropTargetEntry(),
            feedback.showInvalid(), feedback.showDropInto(),
            screen.marqueeDragging && WaypointListMarqueeController.rowIntersects(screen, marqueeY),
            now, screen.lastDropSuccessAtMs, screen.lastDropSuccessIds, screen.lastDropRejectedAtMs,
            screen.lastDropRejectedIds, screen.lastDimConvertHighlightId, screen.lastDimConvertHighlightAtMs,
        )
        val clipTop = max(screen.layoutRowClipTops?.takeIf { i < it.size }?.get(i) ?: listTop.toDouble(), listTop.toDouble())
        val clipBottom = min(screen.layoutRowClipBottoms?.takeIf { i < it.size }?.get(i) ?: listBottom.toDouble(), listBottom.toDouble())
        if (clipBottom <= clipTop) continue
        val inClip = mouseY >= clipTop && mouseY < clipBottom
        val distance = WaypointListHoverDistance.label(screen, entry.waypoint, state.hovered() && inClip && !screen.draggingActive)
        key(entry.waypoint.id, entry.folderHeader, entry.groupHeader) {
            Box(
                Modifier.offset(y = backend.dp(clipTop - listTop)).fillMaxWidth()
                    .height(backend.dp(clipBottom - clipTop)).clipToBounds(),
            ) {
                Box(Modifier.offset(y = backend.dp(state.drawY() - clipTop))) {
                    WaypointListRowView(backend, entry, state, feedback, entryAnim, distance, now, revision)
                }
            }
        }
    }
    if (feedback.showInsertionLine()) InsertionLine(backend, resolved, feedback.showMoveIntoLine())
    if (screen.marqueeDragging) Marquee(backend)
    if (screen.draggingActive && screen.draggingEntry?.waypoint != null) DragPreview(backend, multiDragging, feedback.showInvalid())
}

/** Tints a container and its visible children while a drag would drop into it. */
@Composable
private fun ContainerBlockHighlight(backend: OneClientWaypointListBackend, target: ListEntry?, invalid: Boolean) {
    backend.observe()
    val screen = backend.screen
    val tops = screen.layoutRowTops ?: return
    val start = screen.listEntries.indexOf(target)
    if (target == null || start < 0 || start >= tops.size) return
    var end = start
    for (i in start + 1 until screen.listEntries.size) {
        val entry = screen.listEntries[i]
        if (entry == null || entry.indent <= target.indent || i >= tops.size) break
        end = i
    }
    val top = max(tops[start], screen.listTop.toDouble())
    val bottom = min(tops[end] + screen.listRowHeight, (screen.listTop + screen.listHeight).toDouble())
    if (bottom <= top) return
    val theme = PolyTheme.current
    val tone = if (invalid) theme.error else theme.success
    Box(
        Modifier.offset(x = backend.dp(1), y = backend.dp(top - screen.listTop))
            .size(backend.dp(screen.listWidth - 2), backend.dp(bottom - top))
            .background(tone.copy(alpha = 0.16f), theme.shapes.small),
    )
}

/** The classic insertion line between rows, or under a container when moving into it. */
@Composable
private fun InsertionLine(backend: OneClientWaypointListBackend, resolved: ResolvedDropTarget?, moveIntoLine: Boolean) {
    backend.observe()
    val screen = backend.screen
    val target = resolved?.target ?: return
    var lineY = if (target.dropAfter) resolved.rowY + screen.listRowHeight else resolved.rowY
    val tops = screen.layoutRowTops
    val entry = target.entry
    if (moveIntoLine && entry != null && (entry.folderHeader || entry.groupHeader) && tops != null) {
        val start = screen.listEntries.indexOf(entry)
        if (start >= 0) {
            var end = start
            for (i in start + 1 until screen.listEntries.size) {
                val next = screen.listEntries[i]
                if (next == null || next.indent <= entry.indent || i >= tops.size) break
                end = i
            }
            lineY = (tops[end] + screen.listRowHeight).roundToInt()
        }
    }
    Box(
        Modifier.offset(x = backend.dp(6), y = backend.dp(lineY - screen.listTop - 1))
            .size(backend.dp(screen.listWidth - 12), backend.dp(2)).background(PolyTheme.accent, CircleShape),
    )
}

@Composable
private fun Marquee(backend: OneClientWaypointListBackend) {
    backend.observe()
    val screen = backend.screen
    val left = max(min(screen.marqueeStartX, screen.marqueeEndX), screen.listLeft)
    val right = min(max(screen.marqueeStartX, screen.marqueeEndX), screen.listLeft + screen.listWidth)
    val top = max(min(screen.marqueeStartY, screen.marqueeEndY), screen.listTop)
    val bottom = min(max(screen.marqueeStartY, screen.marqueeEndY), screen.listTop + screen.listHeight)
    if (right <= left || bottom <= top) return
    val accent = PolyTheme.accent
    Box(
        Modifier.offset(x = backend.dp(left - screen.listLeft), y = backend.dp(top - screen.listTop))
            .size(backend.dp(right - left), backend.dp(bottom - top))
            .background(accent.copy(alpha = 0.15f)).border(1.dp, accent.copy(alpha = 0.8f)),
    )
}

/** The row (or "xN" badge for a multi-drag) that follows the pointer while dragging. */
@Composable
private fun DragPreview(backend: OneClientWaypointListBackend, multiDragging: Boolean, invalid: Boolean) {
    backend.observe()
    val screen = backend.screen
    val entry = screen.draggingEntry ?: return
    val pointer = backend.dragPointer
    val theme = PolyTheme.current
    if (multiDragging) {
        val count = if (screen.dragSelectionIds.isEmpty()) screen.multiSelectedIds.size else screen.dragSelectionIds.size
        val badge = backend.dp(22)
        Box(
            Modifier.offset { IntOffset((pointer.x - backend.px(11)).roundToInt(), (pointer.y - backend.px(11)).roundToInt()) }
                .size(badge).popupSurface(theme.shapes.small)
                .then(if (invalid) Modifier.background(theme.error.copy(alpha = 0.35f), theme.shapes.small) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Text("x$count", style = PolyTheme.typography.small, maxLines = 1, legacyFormatting = false)
        }
        return
    }
    val offsetX = min(screen.dragClickOffsetX, 74)
    Box(
        Modifier.offset { IntOffset((pointer.x - backend.px(offsetX)).roundToInt(), (pointer.y - backend.px(screen.dragClickOffsetY)).roundToInt()) }
            .width(backend.dp(min(screen.listWidth, 240))).height(backend.dp(screen.listRowHeight))
            .popupSurface(theme.shapes.small)
            .then(if (invalid) Modifier.background(theme.error.copy(alpha = 0.3f), theme.shapes.small) else Modifier),
    ) {
        Box(
            Modifier.offset(x = backend.dp(2 + entry.indent * 14), y = backend.dp(4))
                .size(backend.dp(2), backend.dp(screen.listRowHeight - 8)).background(waypointColor(entry.waypoint.color)),
        )
        DragPreviewContent(backend, entry)
    }
}

@Composable
private fun ListContextMenu(backend: OneClientWaypointListBackend, @Suppress("UNUSED_PARAMETER") revision: Int) {
    backend.observe()
    val screen = backend.screen
    val anchor = backend.menuAnchor.value
    if (anchor == null || !screen.contextMenuOpen) return
    val actions = screen.contextMenuActions.toList()
    if (actions.isEmpty()) return
    ContextMenu(
        expanded = true,
        offset = IntOffset(anchor.x.roundToInt(), anchor.y.roundToInt()),
        onDismiss = backend::dismissMenu,
        entries = actions.map { action -> MenuAction(action.label, { backend.runMenuAction(action) }, danger = action.destructive) },
    )
}

/** Scrollbar over the classic scroll offset; sizes are in viewport pixels. */
// The classic fields are plain Java, so each getter reads [OneClientWaypointListBackend.revision]:
// the scrollbar then re-measures when rows fold or unfold instead of keeping the old thumb.
private class ListScrollbarAdapter(private val backend: OneClientWaypointListBackend) : ScrollbarAdapter {
    override val scrollOffset: Double
        get() = backend.revision.intValue.let { backend.screen.listScroll * backend.unit }
    override val contentSize: Double
        get() = backend.revision.intValue.let { (backend.screen.layoutContentHeight + backend.screen.listScrollPadding) * backend.unit }
    override val viewportSize: Double
        get() = backend.revision.intValue.let { backend.screen.listHeight * backend.unit.toDouble() }

    override suspend fun scrollTo(scrollOffset: Double) {
        backend.scrollTo(scrollOffset)
    }
}

/** "Delete All Unlocked Waypoints": hold for a second, exactly like the classic button. */
@Composable
internal fun DeleteUnlockedButton(backend: OneClientWaypointListBackend, modifier: Modifier = Modifier) {
    backend.observe()
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    var progress by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(pressed) {
        if (!pressed) {
            progress = 0f
            return@LaunchedEffect
        }
        val start = System.currentTimeMillis()
        while (isActive) {
            progress = ((System.currentTimeMillis() - start) / HOLD_TO_CONFIRM_MS.toFloat()).coerceIn(0f, 1f)
            if (progress >= 1f) {
                WaypointListDeleteActions.clearUnlockedNow(backend.screen)
                backend.changed()
                progress = 0f
                break
            }
            delay(16L)
        }
    }
    val theme = PolyTheme.current
    Box(modifier) {
        TextButton(
            "Delete All Unlocked Waypoints",
            {},
            Modifier.fillMaxWidth(),
            style = ControlStyle.Danger,
            interactionSource = interaction,
            contentDescription = "Hold to delete all unlocked waypoints",
        )
        if (progress > 0f) {
            Box(
                Modifier.matchParentSize().padding(end = 0.dp).clipToBounds(),
            ) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(progress).background(theme.error.copy(alpha = 0.3f), theme.shapes.small))
            }
        }
    }
}

private const val HOLD_TO_CONFIRM_MS = 1000L

@Composable
internal fun ColorDot(rgb: Int, modifier: Modifier = Modifier) {
    Box(modifier.size(10.dp).background(Color(0xFF000000.toInt() or (rgb and 0xFFFFFF)), CircleShape))
}

internal fun deleteAllUnlocked() {
    openPopup {
        StyledConfirmPopupScreen(
            it, net.minecraft.network.chat.Component.literal("Delete all unlocked waypoints?"),
            net.minecraft.network.chat.Component.literal("This cannot be undone."),
            { confirmed ->
                if (confirmed) {
                    manager.clearUnlocked()
                    WaypointsClient.saveWaypoints()
                    if (selectedId.value?.let(manager::getById) == null) selectedId.value = null
                    OneClientPages.changed()
                }
            },
            net.minecraft.network.chat.Component.literal("Delete"), net.minecraft.network.chat.Component.literal("Cancel"),
        )
    }
}

internal fun createAtPlayer() {
    val client = Minecraft.getInstance()
    val player = client.player ?: return
    val pos = WaypointsClient.standingWaypointPos(player)
    manager.getWaypointAt(pos)?.let {
        selectedId.value = it.id
        return
    }
    val created = manager.createWaypoint(pos, "", WaypointColors.cycle(false).rgb(), WaypointListScreen.DEFAULT_ICON_ID, false, Waypoint.Type.NORMAL)
    PartyNewWaypointPlacement.placeCurrent(manager, config(), created)
    OneClientWaypointListBackend.current?.screen?.let { it.maybeAddWaypointToActiveScope(created) }
    WaypointsClient.saveWaypoints()
    selectedId.value = created.id
    OneClientWaypointListBackend.current?.let {
        it.screen.requestRefresh()
        it.changed()
    } ?: OneClientPages.changed()
}
