package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Previews drawn by the game itself (Minecraft font, the in-world label renderer) on top of a
 * Compose window, so labels look exactly as they do in game. Each slot records where its
 * Compose box sits; the window draws every slot after Compose, clipped to the part of the box
 * that is visible (scroll areas cut it off like any other content).
 *
 * Compose popups and dialogs draw into the same surface, so game-drawn content would sit on top
 * of them. Content opened over the window is wrapped in [McPreviewLayer]: while one is open, only
 * slots inside the topmost layer are drawn.
 */
internal class McPreviewOverlay {
    fun interface Draw {
        /** Draws into the box at [x], [y] of size [w] x [h] in GUI units. */
        fun draw(g: GuiGraphics, x: Int, y: Int, w: Int, h: Int)
    }

    private class Slot(val layer: Int) {
        var x = 0f
        var y = 0f
        var w = 0f
        var h = 0f
        var clipLeft = 0f
        var clipTop = 0f
        var clipRight = 0f
        var clipBottom = 0f
        var pxPerGui = 1f
        var draw: Draw? = null
    }

    private val slots = LinkedHashMap<Any, Slot>()
    private val layers = HashMap<Any, Int>()

    internal fun place(key: Any, layer: Int, draw: Draw, x: Float, y: Float, w: Float, h: Float, clip: androidx.compose.ui.geometry.Rect, pxPerGui: Float) {
        val slot = slots[key]?.takeIf { it.layer == layer } ?: Slot(layer).also { slots[key] = it }
        slot.x = x
        slot.y = y
        slot.w = w
        slot.h = h
        slot.clipLeft = clip.left
        slot.clipTop = clip.top
        slot.clipRight = clip.right
        slot.clipBottom = clip.bottom
        slot.pxPerGui = pxPerGui
        slot.draw = draw
    }

    internal fun remove(key: Any) {
        slots.remove(key)
    }

    internal fun openLayer(key: Any, layer: Int) {
        layers[key] = layer
    }

    internal fun closeLayer(key: Any) {
        layers.remove(key)
    }

    /** Draws every visible slot of the topmost open layer; call after the Compose surface. */
    fun render(g: GuiGraphics) {
        if (slots.isEmpty()) return
        val top = layers.values.maxOrNull() ?: 0
        var started = false
        for (slot in slots.values) {
            if (slot.layer < top) continue
            val draw = slot.draw ?: continue
            val p = slot.pxPerGui.coerceAtLeast(0.01f)
            // Round the clip inwards so game pixels never bleed past the visible Compose edge.
            val left = ceil(slot.clipLeft / p).toInt()
            val top2 = ceil(slot.clipTop / p).toInt()
            val right = floor(slot.clipRight / p).toInt()
            val bottom = floor(slot.clipBottom / p).toInt()
            if (right <= left || bottom <= top2 || slot.w <= 0f || slot.h <= 0f) continue
            if (!started) {
                g.nextStratum()
                started = true
            }
            val gx = slot.x / p
            val gy = slot.y / p
            val gw = slot.w / p
            val gh = slot.h / p
            // Draw at whole-unit size, scaled onto the exact fractional box.
            val wi = max(1, gw.roundToInt())
            val hi = max(1, gh.roundToInt())
            g.enableScissor(left, top2, right, bottom)
            val pose = g.pose()
            pose.pushMatrix()
            try {
                pose.translate(gx, gy)
                pose.scale(gw / wi, gh / hi)
                draw.draw(g, 0, 0, wi, hi)
            } finally {
                pose.popMatrix()
                g.disableScissor()
            }
        }
    }
}

/** The overlay of the window being composed; null outside wWaypoints windows. */
internal val LocalMcPreviews = staticCompositionLocalOf<McPreviewOverlay?> { null }

/** The layer of content being composed: 0 for the window body, higher for content opened over it. */
internal val LocalMcPreviewLayer = compositionLocalOf { 0 }

/**
 * Content shown over the window (a dialog or popup). While [open], game-drawn previews below
 * it are hidden so they never draw over it; previews inside it still draw.
 */
@Composable
internal fun McPreviewLayer(open: Boolean, content: @Composable () -> Unit) {
    val overlay = LocalMcPreviews.current
    val layer = LocalMcPreviewLayer.current + 1
    val key = remember { Any() }
    DisposableEffect(overlay, open, layer) {
        if (open) overlay?.openLayer(key, layer)
        onDispose { overlay?.closeLayer(key) }
    }
    CompositionLocalProvider(LocalMcPreviewLayer provides layer) { content() }
}

/** Whether game-drawn previews are available here; callers fall back to Compose drawing when not. */
@Composable
internal fun mcPreviewsAvailable(): Boolean = LocalMcPreviews.current != null

/** Marks this box to be drawn by the game with [draw]. */
internal fun Modifier.mcPreview(draw: McPreviewOverlay.Draw): Modifier = composed {
    val overlay = LocalMcPreviews.current ?: return@composed this
    val layer = LocalMcPreviewLayer.current
    val key = remember { Any() }
    val latest = rememberUpdatedState(draw)
    val forward = remember { McPreviewOverlay.Draw { g, x, y, w, h -> latest.value.draw(g, x, y, w, h) } }
    DisposableEffect(overlay, layer) { onDispose { overlay.remove(key) } }
    onGloballyPositioned { coords ->
        val pos = coords.positionInWindow()
        val gui = Minecraft.getInstance().window.guiScaledWidth
        val root = coords.findRootCoordinates().size
        val pxPerGui = if (gui > 0) root.width.toFloat() / gui else 1f
        overlay.place(key, layer, forward, pos.x, pos.y, coords.size.width.toFloat(), coords.size.height.toFloat(), coords.boundsInWindow(), pxPerGui)
    }
}

/** A box drawn by the game when available, otherwise by [fallback]. */
@Composable
internal fun McPreviewBox(modifier: Modifier, draw: McPreviewOverlay.Draw, fallback: @Composable () -> Unit) {
    if (mcPreviewsAvailable()) Box(modifier.mcPreview(draw)) else Box(modifier) { fallback() }
}
