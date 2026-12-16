package com.wwaypoints.client.screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.wwaypoints.WaypointsClient
import com.wwaypoints.client.LabelPresetColorService
import com.wwaypoints.client.PercentAlpha
import com.wwaypoints.client.Waypoint
import com.wwaypoints.client.WaypointIcons
import com.wwaypoints.client.label.CustomIcons
import com.wwaypoints.client.label.compose.DistanceElement
import com.wwaypoints.client.label.compose.ElementStyle
import com.wwaypoints.client.label.compose.IconElement
import com.wwaypoints.client.label.compose.LabelComposition
import com.wwaypoints.client.label.compose.ShapeElement
import com.wwaypoints.client.label.compose.TextElement
import com.wwaypoints.client.label.preset.LabelGlobals
import com.wwaypoints.client.label.preset.LabelPreset
import com.wwaypoints.client.label.preset.LabelPresetStore
import com.wwaypoints.render.LabelCompositionRenderer
import net.minecraft.client.Minecraft
import net.minecraft.core.BlockPos
import org.polyfrost.compose.backend.asComposeImageBitmap
import org.polyfrost.compose.minecraft.mc.McItemIcon
import org.polyfrost.compose.render.PolyBitmap
import org.polyfrost.design.ui.components.rememberImageBitmap
import org.polyfrost.design.ui.theme.PolyTheme
import java.nio.file.Path as FilePath
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// Label and block previews for the OneClient preset windows. The geometry comes from the same
// layout engine the in-world label and the classic library use; only the painting is Compose.

private const val BASE_ICON_PX = 16f

/**
 * The classic preview tile background: a quiet two-tone dark checker (classic's own tones), not
 * design-ui's high-contrast transparency grid. It stays dark in light themes because it is a
 * canvas standing in for the world behind a label: white label text must read as it does in game.
 */
@Composable
internal fun Modifier.previewTile(cell: Dp = 8.dp): Modifier {
    val theme = PolyTheme.current
    val shape = theme.shapes.small
    val alt = PREVIEW_CANVAS_ALT
    return clip(shape).background(PREVIEW_CANVAS).drawBehind {
        val side = cell.toPx()
        if (side <= 0f) return@drawBehind
        var row = 0
        var y = 0f
        while (y < size.height) {
            var x = if (row % 2 == 0) 0f else side
            while (x < size.width) {
                drawRect(alt, Offset(x, y), Size(min(side, size.width - x), min(side, size.height - y)))
                x += side * 2
            }
            y += side
            row++
        }
    }.border(1.dp, theme.borderColor, shape)
}

// Classic's checker tones (0x2C343C / 0x363F47) laid over its dark panel.
private val PREVIEW_CANVAS = Color(0xFF1E2329)
private val PREVIEW_CANVAS_ALT = Color(0xFF262C33)

/** A preview tile with the preset's label (or block box) fitted inside, inset like the classic card. */
@Composable
internal fun PresetPreviewBox(preset: LabelPreset?, modifier: Modifier = Modifier, unit: Float = 50f) {
    BoxWithConstraints(modifier.previewTile().clipToBounds(), contentAlignment = Alignment.Center) {
        if (preset == null) return@BoxWithConstraints
        // Classic insets the label 5 and the block 3 layout units inside a 60-unit tile.
        val side = min(maxWidth.value, maxHeight.value)
        if (LabelPresetStore.isBlockOnlyPreset(preset)) BlockOnlyPreview(preset, Modifier.fillMaxSize().padding((side * 3f / 60f).dp))
        else GameLabelPreview(preset.composition, preset.globals, preset, Modifier.fillMaxSize().padding((side * 5f / 60f).dp), unit)
    }
}

/** The sample waypoint the classic library previews use ("wWaypoint", 50 blocks away). */
private val PREVIEW_WAYPOINT = Waypoint("preset_create_preview", BlockPos.ZERO, "w", 0x4CAEFF, "minecraft:grass_block", false, Waypoint.Type.NORMAL)

/**
 * A preset's label drawn by the game exactly as the classic library draws it (the in-world
 * renderer and the Minecraft font), falling back to Compose drawing outside wWaypoints windows.
 */
@Composable
internal fun GameLabelPreview(
    composition: LabelComposition?,
    globals: LabelGlobals?,
    preset: LabelPreset?,
    modifier: Modifier = Modifier,
    unit: Float = 50f,
    detail: Boolean = false,
) {
    McPreviewBox(
        modifier,
        { g, x, y, w, h ->
            if (composition == null) return@McPreviewBox
            // Detail cards (Send) fit the label once, without the distance shrink, as classic does.
            if (detail) LabelPresetPreviewRenderer.renderDetail(g, composition, globals, preset, PREVIEW_WAYPOINT, x, y, w, h, unit.toInt())
            else LabelPresetPreviewRenderer.render(g, composition, globals, preset, PREVIEW_WAYPOINT, x, y, w, h, 50)
        },
    ) {
        LabelPresetPreview(composition, globals, LabelPresetColorService.previewRgb(preset), Modifier.fillMaxSize(), unit)
    }
}

/** The block-only preset's isometric cube, rasterized by the classic code at display resolution. */
@Composable
internal fun BlockOnlyPreview(preset: LabelPreset, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier) {
        val w = constraints.maxWidth.coerceIn(8, 512)
        val h = constraints.maxHeight.coerceIn(8, 512)
        val style = PresetLibraryBlockPreviewRenderer.style(preset, WaypointsClient.getConfig())
        val image = remember(w, h, style) {
            runCatching {
                PolyBitmap.fromAwt(PresetLibraryBlockPreviewRaster.draw(w, h, style)).asComposeImageBitmap()
            }.getOrNull()
        }
        if (image != null) Image(BitmapPainter(image, filterQuality = FilterQuality.Medium), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
    }
}

/** One measured element of a label ready to paint. */
private class Fitted(val layout: LabelCompositionRenderer.CompositionElementLayout, val style: ElementStyle?)

private class PreviewPlan(
    val elements: List<Fitted>,
    val centerX: Float,
    val centerY: Float,
    val boundsW: Float,
    val boundsH: Float,
    val rgb: Int,
    val shadow: Float,
)

private fun styleOf(element: Any?): ElementStyle? = when (element) {
    is IconElement -> element.style
    is TextElement -> element.style
    is DistanceElement -> element.style
    is ShapeElement -> element.style
    else -> null
}

/** Measures [composition] with the classic layout engine; null when it has nothing visible. */
private fun planFor(composition: LabelComposition?, globals: LabelGlobals?, rgb: Int, distance: Int): PreviewPlan? {
    val config = WaypointsClient.getConfig() ?: return null
    if (composition == null) return null
    val waypoint = Waypoint("preset_preview", BlockPos.ZERO, "wWaypoint", rgb and 0xFFFFFF, "minecraft:grass_block", false, Waypoint.Type.NORMAL)
    waypoint.setLabelType(Waypoint.LabelType.STYLIST)
    waypoint.setIconLabelMode(Waypoint.IconLabelMode.BLOCK)
    waypoint.setLabelGlobals(globals)
    val layout = LabelCompositionRenderer.layoutLabelComposition(Minecraft.getInstance().font, config, composition, waypoint, distance)
        ?: return null
    var minX = Float.POSITIVE_INFINITY
    var minY = Float.POSITIVE_INFINITY
    var maxX = Float.NEGATIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY
    for (element in layout.elements) {
        if (element == null) continue
        for (rect in listOfNotNull(element.bgRect, element.contentRect)) {
            minX = min(minX, rect.x); minY = min(minY, rect.y)
            maxX = max(maxX, rect.right()); maxY = max(maxY, rect.bottom())
        }
    }
    if (!minX.isFinite() || !minY.isFinite() || !maxX.isFinite() || !maxY.isFinite()) {
        minX = -12f; minY = -12f; maxX = 12f; maxY = 12f
    }
    val shadow = globals?.textShadowOpacityPercent?.toFloat() ?: 70f
    return PreviewPlan(
        layout.elements.filterNotNull().map { Fitted(it, styleOf(it.element)) },
        (minX + maxX) / 2f, (minY + maxY) / 2f, max(1f, maxX - minX), max(1f, maxY - minY), rgb and 0xFFFFFF, shadow,
    )
}

/**
 * A waypoint label drawn from a composition, fitted to the box like the classic library cards.
 * [unit] is the classic box size in layout units, used to scale the fit limits.
 */
@Composable
internal fun LabelPresetPreview(
    composition: LabelComposition?,
    globals: LabelGlobals?,
    rgb: Int,
    modifier: Modifier = Modifier,
    unit: Float = 50f,
    distance: Int = 50,
) {
    val revision = OneClientPages.revision.intValue
    val plan = remember(composition, globals, rgb, distance, revision) {
        runCatching { planFor(composition, globals, rgb, distance) }.getOrNull()
    } ?: return
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier) {
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()
        if (widthPx <= 0f || heightPx <= 0f) return@BoxWithConstraints
        val u = min(widthPx, heightPx) / unit
        val fit = min(widthPx / plan.boundsW, heightPx / plan.boundsH).coerceIn(0.22f * u, 3f * u)
        val originX = widthPx / 2f - plan.centerX * fit
        val originY = heightPx / 2f - plan.centerY * fit
        Canvas(Modifier.fillMaxSize()) {
            for (item in plan.elements) paintElement(item, plan, fit, originX, originY, measurer, density)
        }
        for (item in plan.elements) {
            val layout = item.layout
            val icon = layout.element as? IconElement ?: continue
            if (!layout.blockIcon || !icon.visible) continue
            BlockIcon(icon, layout, fit, originX, originY)
        }
    }
}

@Composable
private fun BlockIcon(
    icon: IconElement,
    layout: LabelCompositionRenderer.CompositionElementLayout,
    fit: Float,
    originX: Float,
    originY: Float,
) {
    val density = LocalDensity.current
    val sizePx = BASE_ICON_PX * layout.contentScale * fit
    val x = originX + layout.drawX * fit
    val y = originY + layout.drawY * fit
    val place = Modifier.offset { IntOffset(x.roundToInt(), y.roundToInt()) }.size(with(density) { sizePx.toDp() })
    if (icon.source == IconElement.Source.CUSTOM) {
        CustomIconImage(icon.customIconFile, place)
        return
    }
    val iconId = icon.iconId?.takeIf { it.isNotBlank() } ?: "minecraft:grass_block"
    val stack = remember(iconId) { runCatching { WaypointIcons.stack(iconId) }.getOrNull() }
    if (stack != null && !stack.isEmpty) McItemIcon(stack, place, size = with(density) { sizePx.toDp() })
}

@Composable
private fun CustomIconImage(file: String?, modifier: Modifier) {
    val path: FilePath? = remember(file) {
        runCatching { if (file.isNullOrBlank()) null else com.wwaypoints.client.ModPaths.customIconsDir().resolve(file) }.getOrNull()
    }
    val bitmap: ImageBitmap? = if (path != null) rememberImageBitmap(path, 128) else null
    if (bitmap != null) Image(BitmapPainter(bitmap, filterQuality = FilterQuality.None), null, modifier, contentScale = ContentScale.Fit)
}

private fun argb(rgb: Int, alpha: Float): Color =
    Color(((rgb shr 16) and 255) / 255f, ((rgb shr 8) and 255) / 255f, (rgb and 255) / 255f, alpha.coerceIn(0f, 1f))

private fun percentAlpha(percent: Int): Float = PercentAlpha.toAlpha(percent, 255) / 255f

private fun outlineUnits(style: ElementStyle?, scale: Float): Float {
    if (style == null || !style.outlineEnabled) return 0f
    val percent = (style.outlineThicknessPercent / 100f).coerceIn(0f, 1f)
    return max(0f, percent * 0.2f * BASE_ICON_PX * scale.coerceIn(0.1f, 8f))
}

private fun DrawScope.paintElement(
    item: Fitted,
    plan: PreviewPlan,
    fit: Float,
    originX: Float,
    originY: Float,
    measurer: TextMeasurer,
    density: Density,
) {
    val layout = item.layout
    val element = layout.element
    val visible = when (element) {
        is IconElement -> element.visible
        is TextElement -> element.visible
        is DistanceElement -> element.visible
        is ShapeElement -> element.visible
        else -> true
    }
    if (!visible) return
    if (element is ShapeElement) {
        paintShape(element, layout, plan.rgb, fit, originX, originY)
        return
    }
    val style = item.style
    val bg = layout.bgRect
    val outline = outlineUnits(style, layout.contentScale)
    if (outline > 0f) {
        val color = argb(if (style!!.coloredOutline) plan.rgb else 0xFFFFFF, 1f)
        val x = originX + bg.x * fit
        val y = originY + bg.y * fit
        val w = bg.w * fit
        val h = bg.h * fit
        val tx = min(outline * fit, w / 2f)
        val ty = min(outline * fit, h / 2f)
        drawRect(color, Offset(x, y), Size(w, ty))
        drawRect(color, Offset(x, y + h - ty), Size(w, ty))
        drawRect(color, Offset(x, y + ty), Size(tx, h - ty * 2f))
        drawRect(color, Offset(x + w - tx, y + ty), Size(tx, h - ty * 2f))
    }
    if (style == null || style.backgroundEnabled) {
        val rgb = if (style != null && style.coloredFill) plan.rgb else if (style != null && style.backgroundColorMode == 1) style.backgroundColorRgb else 0
        val alpha = percentAlpha(style?.opacityPercent ?: 50)
        val inset = min(outline, min(bg.w, bg.h) / 2f)
        if (alpha > 0f) drawRect(
            argb(rgb, alpha),
            Offset(originX + (bg.x + inset) * fit, originY + (bg.y + inset) * fit),
            Size(max(0.5f, (bg.w - inset * 2f) * fit), max(0.5f, (bg.h - inset * 2f) * fit)),
        )
    }
    val text = layout.text
    if (layout.blockIcon || text.isNullOrEmpty()) return
    // Same transform chain as the classic draw: translate, content scale, optional fit-in-cell.
    val scale = layout.contentScale * (if (layout.fitInsideCell) layout.fitScale else 1f)
    val baseX = layout.drawX + if (layout.fitInsideCell) layout.fitTranslateX * layout.contentScale else 0f
    val baseY = layout.drawY + if (layout.fitInsideCell) layout.fitTranslateY * layout.contentScale else 0f
    val left = originX + (baseX + layout.textDrawX * scale) * fit
    val top = originY + (baseY + layout.textDrawY * scale) * fit
    val fontPx = 8f * scale * fit
    if (fontPx < 1f) return
    val shadowOn = style == null || (style.shadowEnabled && style.shadowOpacityPercent > 0)
    val textStyle = TextStyle(
        color = Color.White,
        fontSize = with(density) { fontPx.toSp() },
        shadow = if (shadowOn) Shadow(Color.Black.copy(alpha = (style?.shadowOpacityPercent ?: 70) / 100f), Offset(fontPx / 8f, fontPx / 8f)) else null,
    )
    drawText(measurer, text, Offset(left, top), textStyle, softWrap = false)
}

private fun DrawScope.paintShape(
    shape: ShapeElement,
    layout: LabelCompositionRenderer.CompositionElementLayout,
    waypointRgb: Int,
    fit: Float,
    originX: Float,
    originY: Float,
) {
    val bg = layout.bgRect
    val rotation = ((shape.rotationDeg % 360) + 360) % 360
    val swap = rotation == 90 || rotation == 270
    val fillW = if (swap) layout.contentRect.h else layout.contentRect.w
    val fillH = if (swap) layout.contentRect.w else layout.contentRect.h
    val thickness = if (!shape.outlineEnabled || shape.outlineThicknessPercent <= 0) 0f
    else (shape.outlineThicknessPercent / 100f).coerceIn(0f, 1f) * 0.2f * min(max(0f, fillW), max(0f, fillH))
    val outerW = fillW + thickness * 2f
    val outerH = fillH + thickness * 2f
    val fillColor = argb(if (shape.coloredFill) waypointRgb else 0, percentAlpha(shape.fillOpacityPercent))
    val outlineColor = argb(if (shape.coloredOutline) waypointRgb else shape.outlineRgb, percentAlpha(shape.outlineOpacityPercent))
    val cx = originX + (bg.x + bg.w / 2f) * fit
    val cy = originY + (bg.y + bg.h / 2f) * fit
    rotate(shape.rotationDeg.toFloat(), Offset(cx, cy)) {
        if (thickness > 0f && shape.outlineEnabled) {
            val outerPath = shapePath(shape.type, cx, cy, outerW * fit, outerH * fit)
            val innerPath = shapePath(shape.type, cx, cy, fillW * fit, fillH * fit)
            drawPath(Path().apply { op(outerPath, innerPath, androidx.compose.ui.graphics.PathOperation.Difference) }, outlineColor)
        }
        if (fillW > 0f && fillH > 0f) drawPath(shapePath(shape.type, cx, cy, fillW * fit, fillH * fit), fillColor)
    }
}

private fun shapePath(type: ShapeElement.Type, cx: Float, cy: Float, w: Float, h: Float): Path {
    val left = cx - w / 2f
    val top = cy - h / 2f
    return Path().apply {
        when (type) {
            ShapeElement.Type.SQUARE -> addRect(androidx.compose.ui.geometry.Rect(left, top, left + w, top + h))
            ShapeElement.Type.CIRCLE -> addOval(androidx.compose.ui.geometry.Rect(left, top, left + w, top + h))
            ShapeElement.Type.DIAMOND -> {
                moveTo(cx, top); lineTo(left + w, cy); lineTo(cx, top + h); lineTo(left, cy); close()
            }
            ShapeElement.Type.TRIANGLE -> {
                moveTo(cx, top); lineTo(left + w, top + h); lineTo(left, top + h); close()
            }
        }
    }
}

/** True when [a] and [b] describe the same preview content (cheap guard for callers that cache). */
internal fun samePreviewSize(a: Float, b: Float) = abs(a - b) < 0.01f
