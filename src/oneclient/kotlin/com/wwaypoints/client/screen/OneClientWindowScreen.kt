package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.wwaypoints.WaypointsClient
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphics
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import org.polyfrost.design.ui.components.Divider
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.SurfaceKind
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.themedSurface
import org.polyfrost.oneconfig.api.ui.v1.platform.OneConfigComposeScreen
import org.polyfrost.design.ui.theme.PolyTheme

/**
 * Shared shell for every OneClient-native wWaypoints window.
 *
 * The window occupies the same physical size as its classic counterpart: [classicSize]
 * receives the classic layout space (GUI units divided by the classic menu scale) and
 * returns the classic window size in those units. The shell converts that back to
 * physical pixels, so a ported window never feels smaller than the classic one. Every
 * surface comes from the OneConfig UI kit and therefore follows the active OneClient theme.
 */
internal abstract class OneClientWindowScreen(
    private val windowTitle: String,
    parent: Screen?,
    private val icon: String? = null,
) : OneConfigComposeScreen(Component.literal(windowTitle), parent, RenderMode.OnDemand) {

    override val pausesGame: Boolean get() = false

    /** Previews the game draws over this window (labels in the Minecraft font). */
    internal val mcPreviews = McPreviewOverlay()

    override fun render(guiGraphics: GuiGraphics, mouseX: Int, mouseY: Int, delta: Float) {
        super.render(guiGraphics, mouseX, mouseY, delta)
        mcPreviews.render(guiGraphics)
    }

    /** Classic window size in classic layout units; defaults to the main menu frame. */
    open fun classicSize(layoutWidth: Int, layoutHeight: Int): Pair<Int, Int> {
        val bounds = UiMenuFrameLayout.bounds(layoutWidth, layoutHeight, false)
        return bounds.width() to bounds.height()
    }

    /**
     * Bumped by every [init] (window resize, GUI scale or wWaypoints UI scale change), so the
     * window size, which is plain arithmetic on game state, is recomputed.
     */
    private val layoutGeneration = mutableIntStateOf(0)

    override fun init() {
        super.init()
        layoutGeneration.intValue++
    }

    /** Muted line under the title; null hides it. */
    @Composable
    open fun subtitle(): String? = null

    /** Extra header buttons placed before the close button. */
    @Composable
    open fun RowScope.HeaderActions() {}

    /**
     * Density-independent pixels per classic layout unit, or null to keep the host density.
     * When set, the window's content scales with the classic menu (GUI scale, wWaypoints UI
     * scale and window size) instead of the OneClient default, so a port that copies the
     * classic arrangement keeps the classic proportions at every size.
     */
    open fun dpPerClassicUnit(classicWidth: Int, classicHeight: Int): Float? = null

    /** Whether to draw the title row; dialogs with their own heading can turn it off. */
    open val showHeader: Boolean get() = true

    @Composable
    abstract fun ColumnScope.Body()

    @Composable
    override fun Content() {
        val hostDensity = LocalDensity.current
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            layoutGeneration.intValue
            val (widthPx, heightPx) = classicPixels(constraints.maxWidth, constraints.maxHeight)
            val perUnit = dpPerClassicUnit(classicWidth, classicHeight)
            val windowDensity = if (perUnit != null && perUnit > 0f) {
                Density((pixelsPerUnit / perUnit).coerceAtLeast(0.3f), hostDensity.fontScale)
            } else {
                hostDensity
            }
            CompositionLocalProvider(LocalDensity provides windowDensity, LocalMcPreviews provides mcPreviews) {
                WindowFrame(widthPx / windowDensity.density, heightPx / windowDensity.density)
            }
        }
    }

    @Composable
    private fun WindowFrame(widthDp: Float, heightDp: Float) {
        val theme = PolyTheme.current
        val spacing = theme.spacing
        Column(
            Modifier.size(widthDp.dp, heightDp.dp)
                .themedSurface(SurfaceKind.Panel, shape = theme.backgroundShape)
                .padding(spacing.l),
            verticalArrangement = Arrangement.spacedBy(spacing.m),
        ) {
            if (showHeader) {
                Header()
                Divider()
            }
            Body()
        }
    }

    /** Physical pixels per classic layout unit, updated by [classicPixels]. */
    private var pixelsPerUnit = 1f
    private var classicWidth = 0
    private var classicHeight = 0

    /** Physical pixel size of the classic window for a screen of the given physical size. */
    private fun classicPixels(screenWidth: Int, screenHeight: Int): Pair<Float, Float> {
        val mc = Minecraft.getInstance()
        val guiScale = mc.window.guiScale.toFloat().coerceAtLeast(1f)
        // Round up like Minecraft's scaled size; flooring can snap the classic menu scale a step lower.
        val guiWidth = kotlin.math.ceil(screenWidth / guiScale).toInt()
        val guiHeight = kotlin.math.ceil(screenHeight / guiScale).toInt()
        val menuScale = UiMenuFrameLayout.scale(mc, WaypointsClient.getConfig(), guiWidth, guiHeight)
            .coerceAtLeast(0.25f)
        val (w, h) = classicSize(Math.round(guiWidth / menuScale), Math.round(guiHeight / menuScale))
        val factor = menuScale * guiScale
        pixelsPerUnit = factor
        classicWidth = w
        classicHeight = h
        return (w * factor).coerceAtMost(screenWidth.toFloat()) to (h * factor).coerceAtMost(screenHeight.toFloat())
    }

    @Composable
    private fun Header() {
        val spacing = PolyTheme.current.spacing
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) Icon(icon, null, Modifier.size(20.dp).padding(end = 0.dp), tint = PolyTheme.accent)
            Column(Modifier.weight(1f).padding(start = if (icon != null) spacing.m else 0.dp)) {
                Text(windowTitle, style = PolyTheme.typography.titleLarge)
                subtitle()?.let { Muted(it) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.s), verticalAlignment = Alignment.CenterVertically) {
                HeaderActions()
                IconButton("close", "Close", ::dismiss)
            }
        }
    }
}
