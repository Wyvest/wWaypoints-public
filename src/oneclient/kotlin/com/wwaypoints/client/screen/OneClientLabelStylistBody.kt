package com.wwaypoints.client.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wwaypoints.WaypointsClient
import com.wwaypoints.client.label.compose.LabelComposition
import net.minecraft.client.Minecraft
import org.polyfrost.design.ui.components.Checkbox
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.SurfaceKind
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.themedSurface
import org.polyfrost.design.ui.components.transparencyCheckerboard
import org.polyfrost.design.ui.theme.PolyTheme
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Places classic layout rectangles inside the virtual stylist canvas. */
internal class StylistGeom(val u: Float, val rcX: Int, val rcY: Int) {
    fun dp(units: Number): Dp = (units.toFloat() * u).dp

    fun Modifier.at(x: Number, y: Number, w: Number, h: Number): Modifier =
        this.absoluteOffset(dp(x.toFloat() - rcX), dp(y.toFloat() - rcY)).size(dp(max(0f, w.toFloat())), dp(max(0f, h.toFloat())))
}

/** A classic-positioned box. */
@Composable
internal fun StylistGeom.Place(x: Number, y: Number, w: Number, h: Number, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.at(x, y, w, h).then(modifier), content = content)
}

/**
 * Draws a design-ui control for looks only: its input goes to the classic widget, which the
 * window forwards Minecraft events to. Hover is fed to the control so it still highlights.
 */
@Composable
internal fun VisualOnly(modifier: Modifier = Modifier, content: @Composable BoxScope.(MutableInteractionSource) -> Unit) {
    val source = remember { MutableInteractionSource() }
    Box(modifier) {
        content(source)
        Box(Modifier.matchParentSize().pointerInput(source) {
            var enter: HoverInteraction.Enter? = null
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    when (event.type) {
                        PointerEventType.Enter -> if (enter == null) {
                            enter = HoverInteraction.Enter().also { source.tryEmit(it) }
                        }
                        PointerEventType.Exit -> enter?.let { source.tryEmit(HoverInteraction.Exit(it)); enter = null }
                        else -> {}
                    }
                }
            }
        })
    }
}

@Composable
internal fun ColumnScope.StylistBody(ui: StylistUiState) {
    ui.frame.intValue
    val c = ui.classic
    val theme = PolyTheme.current
    ui.accentArgb = PolyTheme.accent.toArgb()
    ui.textArgb = theme.textColor.toArgb()
    ui.surfaceArgb = theme.componentBackground.toArgb()
    val rcX = c.composerLayersPanelX - 6
    val rcY = c.contentTop
    val rcW = max(1, c.composerPropsPanelX + c.composerPropsPanelW + 6 - rcX)
    val rcH = max(1, c.contentBottom - rcY)
    val geom = StylistGeom(28f / max(10, c.composerRowH), rcX, rcY)
    val density = LocalDensity.current.density
    val focusManager = LocalFocusManager.current
    ui.clearFocus = { focusManager.clearFocus(true) }
    var placedScale = 1f
    var placedOffX = 0
    var placedOffY = 0
    Box(
        Modifier.weight(1f).fillMaxWidth().onGloballyPositioned { coords ->
            val pos = coords.positionInWindow()
            val root = coords.findRootCoordinates().size
            val gui = Minecraft.getInstance().window.guiScaledWidth
            ui.map.rcX = rcX
            ui.map.rcY = rcY
            ui.map.rcW = rcW
            ui.map.rcH = rcH
            ui.map.k = geom.u * density * placedScale
            ui.map.ox = pos.x + placedOffX
            ui.map.oy = pos.y + placedOffY
            ui.map.pxPerGui = if (gui > 0) root.width.toFloat() / gui else 1f
            ui.map.valid = true
        },
    ) {
        Box(
            Modifier.layout { measurable, constraints ->
                val wPx = (rcW * geom.u * density).roundToInt().coerceAtLeast(1)
                val hPx = (rcH * geom.u * density).roundToInt().coerceAtLeast(1)
                val placeable = measurable.measure(Constraints.fixed(wPx, hPx))
                val maxW = if (constraints.hasBoundedWidth) constraints.maxWidth else wPx
                val maxH = if (constraints.hasBoundedHeight) constraints.maxHeight else hPx
                val s = min(maxW.toFloat() / wPx, maxH.toFloat() / hPx)
                placedScale = s
                if (ui.contentScale.floatValue != s) ui.contentScale.floatValue = s
                placedOffX = ((maxW - wPx * s) / 2f).roundToInt()
                placedOffY = ((maxH - hPx * s) / 2f).roundToInt()
                layout(maxW, maxH) {
                    placeable.placeWithLayer(placedOffX, placedOffY) {
                        scaleX = s
                        scaleY = s
                        transformOrigin = TransformOrigin(0f, 0f)
                    }
                }
            }.clipToBounds(),
        ) {
            val cfg = WaypointsClient.getConfig()
            val comp = cfg?.defaultLabelComposition
            geom.Panels(c)
            if (comp != null) {
                geom.Layers(ui, comp)
                geom.CanvasRegion(ui)
            }
            geom.PropertiesHeader(c)
            geom.RowTexts(c)
            geom.ClassicWidgets(ui)
        }
    }
}

@Composable
private fun StylistGeom.PanelFrame(x: Int, y: Int, w: Int, h: Int, title: String?, left: Int = 2, right: Int = 2) {
    // Leave eight units of the twelve-unit column gap clear, matching the preset bar.
    Place(x - left, y - 2, w + left + right, h + 2, Modifier.themedSurface(SurfaceKind.Card)) {}
    if (!title.isNullOrEmpty()) {
        Place(x - left + 10, y + 4, w - 8, 14) {
            Text(title, style = PolyTheme.typography.smallMedium, color = PolyTheme.current.textColor, maxLines = 1)
        }
    }
}

@Composable
private fun StylistGeom.Panels(c: LabelStylistController) {
    PanelFrame(c.composerLayersPanelX, c.composerLayersPanelY, c.composerLayersPanelW, c.composerLayersPanelH, "Layers", left = 6)
    PanelFrame(c.composerCanvasX, c.composerCanvasY, c.composerCanvasW, c.composerCanvasH, "Canvas")
    PanelFrame(c.composerPropsPanelX, c.composerPropsPanelY, c.composerPropsPanelW, c.composerPropsPanelH, "Properties", right = 6)
}

private fun layerIconName(kind: String): String = when (kind) {
    "icon" -> "star"
    "text" -> "text"
    "distance" -> "move"
    "shape" -> "grid"
    else -> "list"
}

/** The design-ui icon for the classic Properties title icon, or null when classic draws none. */
private fun titleIconName(c: LabelStylistController): String? {
    val icon = c.composerPropsTitleIcon ?: return null
    if (icon == SettingsScreen.NAV_GLOBAL_ICON) return OneClientIcons.DIMENSION
    val kind = listOf("icon", "text", "distance", "shape").firstOrNull { c.composerLayerIcon(it) == icon } ?: return null
    return layerIconName(kind)
}

/** The Layers panel, laid out exactly like `SettingsComposerLayerListRenderer`. */
@Composable
private fun StylistGeom.Layers(ui: StylistUiState, comp: LabelComposition) {
    val c = ui.classic
    val theme = PolyTheme.current
    val accent = PolyTheme.accent
    val panelX = c.composerLayersPanelX
    val baseY = c.composerLayersPanelY + 30
    val rowH = max(26, c.composerRowH + 6)
    val stride = rowH + 8
    val rowLeft = panelX + 2
    val rowRight = panelX + c.composerLayersPanelW - 2
    val handleX = panelX + 8
    val labelX = handleX + 22
    val checkSize = 14
    val checkX = rowRight - checkSize - 8
    val kinds = c.composerKinds(comp)
    val n = kinds.size
    val mx = ui.mouseLayoutX
    val my = ui.mouseLayoutY
    for (disp in 0 until n) {
        val kind = kinds[n - 1 - disp]
        val y = baseY + disp * stride
        val selected = c.composerSelectionContains(kind)
        val hovered = mx >= rowLeft && mx <= rowRight && my >= y - 2 && my <= y + rowH + 2
        val dragging = c.composerLayerDragActive && kind == c.composerLayerDragKind
        val visible = c.composerIsVisible(comp, kind)
        val fill = when {
            dragging -> theme.textColor.copy(alpha = 0.12f)
            selected -> accent.copy(alpha = 0.22f)
            hovered -> theme.textColor.copy(alpha = 0.07f)
            else -> Color.Transparent
        }
        Place(rowLeft, y - 2, rowRight - rowLeft, rowH + 4, Modifier.background(fill, theme.buttonShape)
            .then(if (dragging) Modifier.border(1.dp, accent, theme.buttonShape) else Modifier)) {}
        if (selected && !dragging) Place(rowLeft, y - 2, 2, rowH + 4, Modifier.background(accent)) {}
        val labelColor = if (visible) theme.textColor else theme.textColorSecondary.copy(alpha = 0.6f)
        Place(handleX, y + (rowH - 16) / 2, 16, 16) {
            Icon(layerIconName(kind), null, Modifier.fillMaxSize(), tint = labelColor)
        }
        Place(labelX, y, checkX - labelX - 4, rowH) {
            Text(c.composerKindLabel(kind), Modifier.align(Alignment.CenterStart), color = labelColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Place(checkX, y + (rowH - checkSize) / 2, checkSize, checkSize) {
            VisualOnly(Modifier.align(Alignment.Center)) { Checkbox(visible, null) }
        }
    }
    if (SettingsComposerLayerActions.blockRenderAvailable(c)) {
        val y = SettingsComposerLayerActions.blockRenderRowY(c, comp)
        Place(rowLeft + 2, y, rowRight - rowLeft - 2, rowH) {
            VisualOnly(Modifier.fillMaxSize()) { source ->
                TextButton(
                    "Block properties", {}, Modifier.fillMaxSize(), size = ControlSize.Compact, interactionSource = source, sound = null,
                    leading = { Icon("paintbrush", null, Modifier.size(16.dp)) },
                )
            }
        }
    }
    if (c.composerLayerDragActive && c.composerLayerDragMoved && !c.composerLayerDragKind.isNullOrEmpty()) {
        val gy = (c.composerLayerDragCurY - c.composerLayerDragAnchorOffY).roundToInt().coerceIn(baseY - 8, baseY + n * stride)
        Place(rowLeft, gy - 1, rowRight - rowLeft, rowH + 2, Modifier.border(1.dp, accent, theme.buttonShape)) {}
    }
}

/** Canvas background, zoom badge and frame; the label and its outlines are drawn after Compose. */
@Composable
private fun StylistGeom.CanvasRegion(ui: StylistUiState) {
    val c = ui.classic
    val theme = PolyTheme.current
    val x = c.composerCanvasX + 10
    val y = c.composerCanvasY + 26
    val w = max(1, c.composerCanvasW - 20)
    val h = max(1, c.composerCanvasH - 34)
    val surface = if (c.composerCheckerboard) {
        Modifier.transparencyCheckerboard(dp(max(1, c.composerCheckerTileSize(w, h))))
    } else {
        Modifier.background(theme.textColor.copy(alpha = 0.06f))
    }
    Place(x, y, w, h, surface.border(1.dp, theme.borderColor)) {}
    val badge = c.composerZoomBadgeRect
    if (badge[2] > 0) {
        val zoomed = Math.abs(c.composerCanvasZoom - 1f) > 1.0E-4f
        val hovered = ui.mouseLayoutX >= badge[0] && ui.mouseLayoutX <= badge[0] + badge[2] &&
            ui.mouseLayoutY >= badge[1] && ui.mouseLayoutY <= badge[1] + badge[3]
        val bg = when {
            hovered -> theme.textColor.copy(alpha = 0.14f)
            zoomed -> theme.textColor.copy(alpha = 0.08f)
            else -> Color.Transparent
        }
        Place(badge[0], badge[1], badge[2], badge[3], Modifier.background(bg, theme.buttonShape)) {
            Text(
                "${Math.round(c.composerCanvasZoom * 100f)}%", Modifier.align(Alignment.Center),
                style = PolyTheme.typography.small, maxLines = 1,
                color = if (zoomed) PolyTheme.accent else if (hovered) theme.textColor else theme.textColorSecondary,
            )
        }
    }
}

/** Properties title ("Global", a layer name, ...) and its scrollbar. */
@Composable
private fun StylistGeom.PropertiesHeader(c: LabelStylistController) {
    val theme = PolyTheme.current
    val title = c.composerPropsTitle
    if (!title.isNullOrEmpty()) {
        val sectionX = c.composerPropsPanelX + 4
        val sectionY = c.composerPropsTitleY - 6
        // Classic draws the title's 16-unit icon (the globe for Global, the layer icon otherwise) 22 units before it.
        val icon = titleIconName(c)
        val iconX = sectionX + 4
        if (icon != null) {
            Place(iconX, sectionY + (34 - 16) / 2, 16, 16) {
                Icon(icon, null, Modifier.fillMaxSize(), tint = theme.textColor)
            }
        }
        val titleX = if (icon != null) iconX + 22 else iconX
        Place(titleX, sectionY, c.composerPropsPanelX + c.composerPropsPanelW - 4 - titleX, 34) {
            Text(title, Modifier.align(Alignment.CenterStart), style = PolyTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        val viewportH = max(1, c.composerPropsScrollBottom - c.composerPropsScrollTop)
        val contentH = max(0, c.composerPropsScrollContentBottom - c.composerPropsScrollTop)
        if (contentH > viewportH) {
            val thumb = UiListViewport.scrollbarThumb(c.composerPropsScrollTop, viewportH, viewportH, contentH, c.composerPropsScroll, 18)
            val trackX = c.composerPropsPanelX + c.composerPropsPanelW + 2
            Place(trackX, c.composerPropsScrollTop, 2, viewportH, Modifier.background(theme.borderColor)) {}
            if (thumb != null) Place(trackX, thumb.y(), 2, thumb.height(), Modifier.background(PolyTheme.accent)) {}
        }
    }
}

/** Row labels: the Properties rows (scrolled and clipped like classic) and the fixed rows. */
@Composable
private fun StylistGeom.RowTexts(c: LabelStylistController) {
    val scroll = c.composerPropsScroll
    for (row in c.composerPropRowTexts) {
        val yy = Math.round(row.y - scroll).toInt()
        if (yy + row.boxHeight < c.composerPropsScrollTop || yy > c.composerPropsScrollBottom) continue
        var clipTop = c.composerPropsScrollTop
        var clipBottom = c.composerPropsScrollBottom
        val key = c.composerPropsDisclosureKeyByRow[row]
        if (key != null) {
            val clip = c.composerDisclosureClips[key] ?: continue
            clipTop = max(clipTop, Math.round(clip.startY - scroll).toInt())
            clipBottom = min(clipBottom, Math.round(clip.animatedBottom - scroll).toInt())
            if (clipBottom <= clipTop || yy >= clipBottom || yy + row.boxHeight <= clipTop) continue
        }
        ClipRegion(c.composerPropsPanelX, clipTop, c.composerPropsPanelW, clipBottom - clipTop) {
            RowLabel(row, row.x, yy)
        }
    }
    for (row in c.rowTexts) {
        val yy = row.y - c.contentScroll
        if (yy + row.boxHeight < c.contentTop || yy > c.contentBottom) continue
        RowLabel(row, row.x, yy)
    }
}

@Composable
private fun StylistGeom.RowLabel(row: RowText, x: Int, y: Int) {
    val enabled = row.enabledSupplier?.asBoolean ?: true
    val text = row.labelComponent?.string ?: row.label ?: ""
    Place(x, y, row.w, max(row.boxHeight, 10)) {
        Text(
            text, Modifier.align(Alignment.CenterStart), maxLines = 1, overflow = TextOverflow.Ellipsis,
            color = if (enabled) PolyTheme.current.textColor else PolyTheme.current.textColorSecondary,
        )
    }
}

/** A clipped window onto the virtual canvas; children still use absolute classic coordinates. */
@Composable
internal fun StylistGeom.ClipRegion(x: Int, y: Int, w: Int, h: Int, content: @Composable StylistGeom.() -> Unit) {
    if (w <= 0 || h <= 0) return
    val inner = StylistGeom(u, x, y)
    Place(x, y, w, h, Modifier.clipToBounds()) { inner.content() }
}
