package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.IntOffset
import com.wwaypoints.WaypointsClient
import com.wwaypoints.client.label.compose.ShapeElement
import com.wwaypoints.render.LabelCompositionRenderer
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import org.polyfrost.design.ui.components.ContextMenu
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.DialogTitle
import org.polyfrost.design.ui.components.MenuAction
import org.polyfrost.design.ui.components.ModalDialog
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.theme.PolyTheme
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Native layers over the stylist: inline number entry, the composer context menu, pickers. */
@Composable
internal fun StylistOverlays(ui: StylistUiState) {
    ui.frame.intValue
    InlineEditDialog(ui)
    StylistContextMenu(ui)
    StylistPickers(ui)
}

/**
 * Classic sliders take a typed value on double-click (and range sliders per handle). The
 * native window shows that entry as a dialog; the value still commits through the slider.
 */
@Composable
private fun InlineEditDialog(ui: StylistUiState) {
    // The classic state is plain Java fields; strong skipping would otherwise never rerun this.
    ui.frame.intValue
    val target = ui.inlineEditing() ?: return
    var text by remember(target) { mutableStateOf(target.nativeInlineText() ?: "") }
    val focus = remember(target) { FocusRequester() }
    val title = when (target) {
        is UiRangeSlider -> if (target.nativeEditingStart() == true) "Start value" else "End value"
        is net.minecraft.client.gui.components.AbstractWidget -> target.message.string.substringBefore(':').ifBlank { "Value" }
        else -> "Value"
    }
    val valid = text.trim().toFloatOrNull()?.isFinite() == true
    fun finish(commit: Boolean) {
        if (commit) target.nativeCommitInline(text) else target.nativeCancelInline()
    }
    // Classic types straight into the slider after the double-click. The dialog's field is not
    // attached yet when an effect first runs, so focus it once it has been laid out.
    var focused by remember(target) { mutableStateOf(false) }
    ModalDialog(
        onDismiss = { finish(false) },
        title = { DialogTitle(title) },
        buttons = {
            TextButton("Cancel", { finish(false) }, style = ControlStyle.Secondary)
            TextButton("Apply", { finish(true) }, style = ControlStyle.Primary, enabled = valid)
        },
    ) {
        TextField(
            text, { text = it },
            Modifier.fillMaxWidth().focusRequester(focus).onGloballyPositioned {
                if (!focused) focused = runCatching { focus.requestFocus() }.isSuccess
            },
            invalid = !valid, onSubmit = { if (valid) finish(true) },
        )
    }
}

/** The classic composer context menu (layer actions, canvas actions, zoom presets). */
@Composable
private fun StylistContextMenu(ui: StylistUiState) {
    // Read the per-frame tick: the menu state lives in classic fields Compose cannot observe.
    ui.frame.intValue
    val c = ui.classic
    if (!ui.contextMenuOpen() || !ui.map.valid) return
    val x = ui.map.windowX(c.composerContextMenuX.toDouble()).roundToInt()
    val y = ui.map.windowY(c.composerContextMenuY.toDouble()).roundToInt()
    val zoom = Regex("^\\W*?(\\d+%)$")
    val entries = c.composerContextMenuActions.map { action ->
        val match = zoom.find(action.label.trim())
        val checked = if (match != null) !action.label.startsWith("   ") else null
        MenuAction(
            match?.groupValues?.get(1) ?: action.label.trim(),
            {
                if (action.enabled) action.action?.run()
                SettingsComposerContextMenu.closeImmediate(c)
            },
            enabled = action.enabled,
            danger = action.destructive,
            checked = checked,
        )
    }
    DisposableEffect(Unit) { onDispose { ui.occluders.remove("context") } }
    // ContextMenu places its point relative to its own layout position (the end of the window
    // column), so anchor it with a zero-size box and subtract that box's window position.
    var origin by remember { mutableStateOf<androidx.compose.ui.geometry.Offset?>(null) }
    androidx.compose.foundation.layout.Box(Modifier.onGloballyPositioned { origin = it.positionInWindow() }) {
        val at = origin ?: return@Box
        ContextMenu(
            true, IntOffset(x - at.x.roundToInt(), y - at.y.roundToInt()), { SettingsComposerContextMenu.closeImmediate(c) }, entries,
            Modifier.onGloballyPositioned { ui.occluders["context"] = it.boundsInWindow() },
        )
    }
}

/** Color and icon pickers the classic composer opened, shown with the OneClient pickers. */
@Composable
private fun StylistPickers(ui: StylistUiState) {
    when (val picker = ui.picker.value) {
        is StylistPicker.Color -> ColorPickerPopup(picker.screen.nativeInitialRgb(), false, { rgb ->
            ui.picker.value = null
            picker.screen.nativeAccept(rgb)
            ui.classic.rebuild()
        }, { ui.picker.value = null })
        is StylistPicker.Icon -> IconPickerPopup(picker.screen.nativeSelectedId(), { id ->
            ui.picker.value = null
            picker.screen.nativeAccept(id)
            ui.classic.rebuild()
        }, { ui.picker.value = null })
        null -> {}
    }
}

// ---- label preview and canvas outlines (drawn with Minecraft after Compose) ---------------------

private fun withAlpha(argb: Int, alpha: Float): Int = ((alpha.coerceIn(0f, 1f) * 255).roundToInt() shl 24) or (argb and 0xFFFFFF)

/**
 * Draws the live label preview with the real classic renderer (`LabelCompositionRenderer`, the
 * same call classic makes) into the canvas region, then the guides, selection outlines,
 * handles and marquee on top of it, in theme colors. The pose maps classic layout units onto
 * the native canvas. Open native popups over the canvas are cut out so they stay on top.
 */
internal fun renderStylistCanvasOverlay(ui: StylistUiState, g: GuiGraphics) {
    val c = ui.classic
    val cfg = WaypointsClient.getConfig() ?: return
    val comp = cfg.defaultLabelComposition ?: return
    val map = ui.map
    val p = map.pxPerGui
    val x = c.composerCanvasX + 10
    val y = c.composerCanvasY + 26
    val w = max(1, c.composerCanvasW - 20)
    val h = max(1, c.composerCanvasH - 34)
    val regions = visibleRegions(ui, x, y, w, h)
    if (regions.isEmpty()) return
    val pose = g.pose()
    pose.pushMatrix()
    pose.translate(map.ox / p - map.rcX * map.k / p, map.oy / p - map.rcY * map.k / p)
    pose.scale(map.k / p, map.k / p)
    try {
        val mc = Minecraft.getInstance()
        c.composerConfigurePreviewWaypoint(cfg, comp)
        for (r in regions) {
            g.enableScissor(r[0], r[1], r[0] + r[2], r[1] + r[3])
            drawGuides(ui, g, x, y, w, h)
            LabelCompositionRenderer.drawLabelComposition(
                g, mc.font, mc, cfg, comp, c.stylistPreviewWaypoint, c.composerPreviewDistanceBlocks().toDouble(),
                1.0f, c.composerCanvasScale,
                SettingsComposerCanvasViewport.canvasViewCenterX(c),
                SettingsComposerCanvasViewport.canvasViewCenterY(c, cfg),
                c.composerCanvasZoom * SettingsScreen.STYLIST_CANVAS_BOOST, 1.0f, true,
            )
            drawSelection(ui, g, comp, x, y, w, h)
            g.disableScissor()
        }
    } finally {
        pose.popMatrix()
    }
}

/** The canvas rectangle minus at most one open popup; empty when several overlap it. */
private fun visibleRegions(ui: StylistUiState, x: Int, y: Int, w: Int, h: Int): List<IntArray> {
    val map = ui.map
    val covers = ui.occluders.values.map { r ->
        val l = map.layoutXFromWindow(r.left)
        val t = map.layoutYFromWindow(r.top)
        intArrayOf(kotlin.math.floor(l).toInt(), kotlin.math.floor(t).toInt(),
            kotlin.math.ceil(map.layoutXFromWindow(r.right)).toInt(), kotlin.math.ceil(map.layoutYFromWindow(r.bottom)).toInt())
    }.filter { it[2] > x && it[0] < x + w && it[3] > y && it[1] < y + h }
    if (covers.isEmpty()) return listOf(intArrayOf(x, y, w, h))
    if (covers.size > 1) return emptyList()
    val o = covers[0]
    val out = ArrayList<IntArray>()
    val right = x + w
    val bottom = y + h
    if (o[1] > y) out += intArrayOf(x, y, w, o[1] - y)
    if (o[3] < bottom) out += intArrayOf(x, o[3], w, bottom - o[3])
    val midTop = max(y, o[1])
    val midBottom = min(bottom, o[3])
    if (midBottom > midTop) {
        if (o[0] > x) out += intArrayOf(x, midTop, o[0] - x, midBottom - midTop)
        if (o[2] < right) out += intArrayOf(o[2], midTop, right - o[2], midBottom - midTop)
    }
    return out.filter { it[2] > 0 && it[3] > 0 }
}

private fun StylistMapping.layoutXFromWindow(px: Float): Double = rcX + (px - ox) / k.toDouble()
private fun StylistMapping.layoutYFromWindow(px: Float): Double = rcY + (px - oy) / k.toDouble()

private fun drawGuides(ui: StylistUiState, g: GuiGraphics, x: Int, y: Int, w: Int, h: Int) {
    val c = ui.classic
    val cfg = WaypointsClient.getConfig() ?: return
    if (c.composerCenterGuides) {
        val color = withAlpha(ui.textArgb, 0.55f)
        val cx = Math.round(SettingsComposerCanvasViewport.canvasViewCenterX(c))
        val gy = Math.round(SettingsComposerCanvasViewport.labelHeightGuideY(c, cfg))
        if (cx in x..x + w) g.fill(cx - 1, y, cx + 1, y + h, color)
        if (gy in y..y + h) g.fill(x, gy - 1, x + w, gy + 1, color)
    }
    val snap = withAlpha(ui.accentArgb, 0.8f)
    if (c.composerSnapGX.isFinite()) {
        val sx = Math.round(c.composerSnapGX)
        g.fill(sx, y + 4, sx + 1, y + h - 4, snap)
    }
    if (c.composerSnapGY.isFinite()) {
        val sy = Math.round(c.composerSnapGY)
        g.fill(x + 4, sy, x + w - 4, sy + 1, snap)
    }
}

/** Selection, hover and marquee outlines with handles, as `SettingsStylistRenderCoordinator` draws them. */
private fun drawSelection(ui: StylistUiState, g: GuiGraphics, comp: com.wwaypoints.client.label.compose.LabelComposition, cx: Int, cy: Int, cw: Int, ch: Int) {
    val c = ui.classic
    val mx = ui.mouseLayoutX
    val my = ui.mouseLayoutY
    var hoverKind = ""
    if (!c.composerDragActive && !c.composerResizeActive && !c.composerMarqueeActive && c.composerCanvasInnerContains(mx, my)) {
        hoverKind = c.composerHitElement(mx, my, comp)
    }
    val marquee = c.composerMarqueeRect()
    val candidates = SettingsStylistRenderCoordinator.composerMarqueeCandidates(c, marquee)
    val accent = ui.accentArgb
    for (kind in c.composerKinds(comp)) {
        val idx = c.composerKindIndex(kind)
        if (idx < 0 || c.composerElScreenW[idx] <= 0 || c.composerElScreenH[idx] <= 0) continue
        val x = c.composerElScreenX[idx]
        val y = c.composerElScreenY[idx]
        val w = c.composerElScreenW[idx]
        val h = c.composerElScreenH[idx]
        if (!SettingsComposerCanvasModel.rectsOverlapInterior(x.toFloat(), y.toFloat(), w.toFloat(), h.toFloat(), cx.toFloat(), cy.toFloat(), cw.toFloat(), ch.toFloat())) continue
        val selected = c.composerSelectionContains(kind)
        val primary = kind == c.composerSelectedKind
        val el = c.composerElementForKind(comp, kind)
        val type = (el as? ShapeElement)?.type
        val rot = (el as? ShapeElement)?.rotationDeg ?: 0
        when {
            selected -> {
                SettingsComposerCanvasRenderer.renderElementOutline(g, x - 1, y - 1, w + 2, h + 2, type, rot, withAlpha(accent, 0.25f))
                SettingsComposerCanvasRenderer.renderElementOutline(g, x, y, w, h, type, rot, withAlpha(accent, 1f))
            }
            kind == hoverKind -> SettingsComposerCanvasRenderer.renderElementOutline(g, x, y, w, h, type, rot, withAlpha(accent, 0.4f))
            kind in candidates -> SettingsComposerCanvasRenderer.renderElementOutline(g, x, y, w, h, type, rot, withAlpha(accent, 0.66f))
            !c.composerCheckerboard -> SettingsComposerCanvasRenderer.renderElementOutline(g, x, y, w, h, type, rot, withAlpha(ui.textArgb, 0.3f))
        }
        if (selected && primary && c.composerSelectionSize() == 1) drawHandles(ui, g, x, y, w, h)
    }
    if (c.composerSelectionSize() >= 2) {
        val b = c.composerSelectionBounds()
        if (b != null) {
            com.wwaypoints.client.compat.GuiCompat.renderOutline(g, b[0] - 2, b[1] - 2, b[2] + 4, b[3] + 4, withAlpha(accent, 1f))
            drawHandles(ui, g, b[0] - 2, b[1] - 2, b[2] + 4, b[3] + 4)
        }
    }
    if (marquee != null) {
        g.fill(marquee[0], marquee[1], marquee[0] + marquee[2], marquee[1] + marquee[3], withAlpha(accent, 0.13f))
        com.wwaypoints.client.compat.GuiCompat.renderOutline(g, marquee[0], marquee[1], marquee[2], marquee[3], withAlpha(accent, 0.8f))
    }
}

private fun drawHandles(ui: StylistUiState, g: GuiGraphics, x: Int, y: Int, w: Int, h: Int) {
    val c = ui.classic
    val handle = SettingsComposerCanvasViewport.handleDraw(c)
    val centers = SettingsComposerCanvasViewport.handleCenters(c, x, y, w, h) ?: return
    var i = 0
    while (i + 1 < centers.size) {
        val hx = centers[i]
        val hy = centers[i + 1]
        com.wwaypoints.client.compat.GuiCompat.renderOutline(g, hx - handle - 1, hy - handle - 1, handle * 2 + 3, handle * 2 + 3, withAlpha(ui.surfaceArgb, 1f))
        g.fill(hx - handle, hy - handle, hx + handle + 1, hy + handle + 1, withAlpha(ui.textArgb, 1f))
        com.wwaypoints.client.compat.GuiCompat.renderOutline(g, hx - handle, hy - handle, handle * 2 + 1, handle * 2 + 1, withAlpha(ui.accentArgb, 1f))
        i += 2
    }
}
