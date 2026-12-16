package com.wwaypoints.client.screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wwaypoints.client.ColorUtil
import com.wwaypoints.client.WaypointColors
import net.minecraft.client.Minecraft
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.IconButtonStyle
import org.polyfrost.design.ui.components.MenuAction
import org.polyfrost.design.ui.components.ModalDialog
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.components.TooltipBox
import org.polyfrost.design.ui.components.contextMenu
import org.polyfrost.design.ui.theme.PolyTheme

private const val QUICK_SWATCHES = 9
private val HUE_STOPS = listOf(0xFFFF0000, 0xFFFFFF00, 0xFF00FF00, 0xFF00FFFF, 0xFF0000FF, 0xFFFF00FF, 0xFFFF0000).map { Color(it) }

private fun rgbColor(rgb: Int) = Color(0xFF000000.toInt() or (rgb and 0xFFFFFF))

/**
 * Classic HSV picker (square, hue rail, hex) as a design-ui dialog. [quickColors] adds the waypoint
 * list picker's editable quick-color swatches, which change the global quick colors; the standalone
 * classic `HsvColorPickerScreen` has none and writes nothing but its own result.
 */
@Composable
internal fun OneClientColorPicker(
    initialRgb: Int,
    folder: Boolean,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
    quickColors: Boolean = true,
    title: String? = null,
) {
    val theme = PolyTheme.current
    val start = remember { ColorUtil.rgbToHsv(initialRgb and 0xFFFFFF) }
    var hue by remember { mutableFloatStateOf(start[0]) }
    var sat by remember { mutableFloatStateOf(start[1]) }
    var value by remember { mutableFloatStateOf(start[2]) }
    var hexText by remember { mutableStateOf(HexColorText.format(initialRgb)) }
    var editSlot by remember { mutableIntStateOf(-1) }
    var swatchTick by remember { mutableIntStateOf(0) }
    var returnHsv by remember { mutableStateOf(floatArrayOf(start[0], start[1], start[2])) }
    var beforeTap by remember { mutableStateOf(start) }
    var original by remember { mutableIntStateOf(initialRgb) }

    val rgb = ColorUtil.hsvToRgb(hue, sat, value) and 0xFFFFFF

    // Palette writes replace a JSON file. Keep drag feedback local and flush the
    // last value before changing slots, dismissing, or after input goes quiet.
    var pending by remember(folder) { mutableStateOf<Int?>(null) }
    fun flushSlot() {
        val next = pending ?: return
        if (editSlot >= 0 && WaypointColors.presetRgb(folder, editSlot) != next) {
            WaypointColors.setPresetRgb(folder, editSlot, next)
            swatchTick++
        }
        pending = null
    }
    DisposableEffect(folder) { onDispose { flushSlot() } }
    LaunchedEffect(pending, editSlot) {
        if (pending != null) {
            kotlinx.coroutines.delay(180)
            flushSlot()
        }
    }

    fun applyHsv(h: Float, s: Float, v: Float) {
        hue = h
        sat = s.coerceIn(0f, 1f)
        value = v.coerceIn(0f, 1f)
        val next = ColorUtil.hsvToRgb(hue, sat, value) and 0xFFFFFF
        hexText = HexColorText.format(next)
        if (editSlot >= 0) pending = next
    }

    fun applyRgb(next: Int) {
        val hsv = ColorUtil.rgbToHsv(next and 0xFFFFFF)
        applyHsv(hsv[0], hsv[1], hsv[2])
    }

    fun endEdit() {
        if (editSlot < 0) return
        flushSlot()
        original = initialRgb
        editSlot = -1
        hue = returnHsv[0]
        sat = returnHsv[1]
        value = returnHsv[2]
        hexText = HexColorText.format(ColorUtil.hsvToRgb(hue, sat, value))
    }

    fun beginEdit(slot: Int) {
        flushSlot()
        if (editSlot < 0) returnHsv = floatArrayOf(hue, sat, value)
        original = WaypointColors.presetRgb(folder, slot)
        editSlot = slot
        val hsv = ColorUtil.rgbToHsv(WaypointColors.presetRgb(folder, slot))
        hue = hsv[0]; sat = hsv[1]; value = hsv[2]
        hexText = HexColorText.format(WaypointColors.presetRgb(folder, slot))
    }

    val dialogWidth = classicDp(340).coerceIn(360.dp, 456.dp)

    ModalDialog(
        onDismiss = onDismiss,
        width = dialogWidth,
        title = { Text(if (editSlot >= 0) "Edit quick color ${editSlot + 1}" else title ?: if (folder) "Folder Color" else "Pick Color", style = PolyTheme.typography.titleLarge) },
        scrollBody = false,
        buttons = {
            TextButton("Cancel", { if (editSlot >= 0) endEdit(); onDismiss() }, style = ControlStyle.Secondary)
            TextButton(
                if (editSlot >= 0) "Done editing" else "Done",
                { if (editSlot >= 0) endEdit() else { onPick(rgb); onDismiss() } },
                style = ControlStyle.Primary,
            )
        },
    ) {
        val spacing = theme.spacing
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val side = (maxWidth * 0.46f).coerceIn(130.dp, 194.dp)
            Row(Modifier.fillMaxWidth().height(side), horizontalArrangement = Arrangement.spacedBy(spacing.l)) {
                SaturationValueSquare(hue, sat, value, side) { s, v -> applyHsv(hue, s, v) }
                HueRail(hue, side) { h -> applyHsv(h, sat, value) }
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(spacing.m)) {
                    Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.s)) {
                        PreviewTile("Original", original, Modifier.weight(1f)) { applyRgb(original) }
                        PreviewTile("New", rgb, Modifier.weight(1f))
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                        Caption("Hex")
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.s),
                            verticalAlignment = Alignment.CenterVertically) {
                            TextField(
                                hexText,
                                { text ->
                                    HexColorText.parseFlexible(text)?.let { applyRgb(it) }
                                    hexText = text
                                },
                                Modifier.weight(1f),
                                placeholder = "#RRGGBB",
                                maxLength = 64,
                                onSubmit = { if (editSlot < 0) { onPick(rgb); onDismiss() } },
                            )
                            IconButton("copy", "Copy hex color", {
                                Minecraft.getInstance().keyboardHandler.setClipboard(HexColorText.format(rgb))
                            }, style = IconButtonStyle.Framed)
                        }
                    }
                }
            }
        }
        if (!quickColors) return@ModalDialog
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(spacing.m)) {
            Text("Quick colors", Modifier.weight(1f), style = PolyTheme.typography.bodyMedium)
            Caption(if (editSlot >= 0) "Changes save automatically" else "Double-click or right-click to edit")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.s), modifier = Modifier.fillMaxWidth()) {
            for (i in 0 until QUICK_SWATCHES) {
                val swatch = if (editSlot == i) rgb else remember(swatchTick, i, folder) { WaypointColors.presetRgb(folder, i) and 0xFFFFFF }
                QuickSwatch(
                    modifier = Modifier.weight(1f),
                    color = swatch,
                    selected = if (editSlot >= 0) editSlot == i else swatch == rgb,
                    editing = editSlot == i,
                    onClick = {
                        if (editSlot >= 0) beginEdit(i) else {
                            beforeTap = floatArrayOf(hue, sat, value)
                            applyRgb(swatch)
                        }
                    },
                    onDoubleClick = {
                        val restore = editSlot < 0
                        beginEdit(i)
                        if (restore) returnHsv = beforeTap
                    },
                    onEdit = { beginEdit(i) },
                    canReset = swatch != WaypointColors.defaultPresetRgb(folder, i),
                    onReset = {
                        if (editSlot == i) pending = null
                        WaypointColors.setPresetRgb(folder, i, WaypointColors.defaultPresetRgb(folder, i))
                        swatchTick++
                        if (editSlot == i) beginEdit(i)
                    },
                )
            }
        }
        if (editSlot >= 0) {
            val canReset = rgb != WaypointColors.defaultPresetRgb(folder, editSlot)
            TextButton(
                "Reset slot to default",
                {
                    pending = null
                    WaypointColors.setPresetRgb(folder, editSlot, WaypointColors.defaultPresetRgb(folder, editSlot))
                    swatchTick++
                    beginEdit(editSlot)
                },
                enabled = canReset,
                size = ControlSize.Compact,
            )
        }
    }
}

@Composable
private fun Caption(text: String) {
    Text(text, color = PolyTheme.current.textColorSecondary, style = PolyTheme.typography.caption)
}

@Composable
private fun PreviewTile(label: String, color: Int, modifier: Modifier, restore: (() -> Unit)? = null) {
    val theme = PolyTheme.current
    val shape = theme.buttonShape
    Column(modifier.fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(theme.spacing.xs)) {
        Caption(label)
        val tile = Modifier.fillMaxSize().clip(shape).background(rgbColor(color)).border(1.dp, theme.borderColor, shape)
        if (restore == null) {
            Box(tile)
        } else {
            TooltipBox("Restore ${HexColorText.format(color)}") { Box(tile.clickable(onClick = restore)) }
        }
    }
}

@Composable
private fun QuickSwatch(
    modifier: Modifier,
    color: Int,
    selected: Boolean,
    editing: Boolean,
    onClick: () -> Unit,
    onDoubleClick: () -> Unit,
    onEdit: () -> Unit,
    canReset: Boolean,
    onReset: () -> Unit,
) {
    val theme = PolyTheme.current
    val shape = theme.buttonShape
    val click by rememberUpdatedState(onClick)
    val doubleClick by rememberUpdatedState(onDoubleClick)
    Box(modifier.height(32.dp)) {
        TooltipBox(HexColorText.format(color) + if (editing) " (editing)" else "") {
            Box(
                Modifier.fillMaxSize()
                    .background(rgbColor(color), shape)
                    .border(if (selected) 2.dp else 1.dp, if (selected) theme.textColor else theme.borderColor, shape)
                    .pointerInput(color) {
                        // Apply the first tap immediately. Only a second tap enters slot editing.
                        var lastTap = 0L
                        detectTapGestures(onTap = {
                            val now = System.nanoTime() / 1_000_000L
                            if (lastTap != 0L && now - lastTap < viewConfiguration.doubleTapTimeoutMillis) {
                                lastTap = 0L
                                doubleClick()
                            } else {
                                lastTap = now
                                click()
                            }
                        })
                    }
                    .contextMenu {
                        listOf(
                            MenuAction("Edit this color", onEdit),
                            MenuAction("Reset to default", onReset, enabled = canReset),
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (selected) Icon("check-circle", "Selected", Modifier.size(16.dp),
                    tint = if (rgbColor(color).luminance() > 0.18f) Color.Black else Color.White)
            }
        }
    }
}

@Composable
private fun SaturationValueSquare(hue: Float, sat: Float, value: Float, size: Dp, onChange: (Float, Float) -> Unit) {
    val theme = PolyTheme.current
    val hueColor = rgbColor(ColorUtil.hsvToRgb(hue, 1f, 1f))
    Canvas(
        Modifier.size(size).border(1.dp, theme.borderColor)
            .dragSurface { pos, w, h -> onChange((pos.x / w).coerceIn(0f, 1f), 1f - (pos.y / h).coerceIn(0f, 1f)) },
    ) {
        drawRect(hueColor)
        drawRect(Brush.horizontalGradient(listOf(Color.White, Color.Transparent)))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
        val c = Offset(sat * (this.size.width - 1f), (1f - value) * (this.size.height - 1f))
        drawCircle(Color.Black, 6.dp.toPx(), c, style = Stroke(3.dp.toPx()))
        drawCircle(Color.White, 6.dp.toPx(), c, style = Stroke(1.5.dp.toPx()))
    }
}

@Composable
private fun HueRail(hue: Float, height: Dp, onChange: (Float) -> Unit) {
    val theme = PolyTheme.current
    Canvas(
        Modifier.width(16.dp).height(height).border(1.dp, theme.borderColor)
            .dragSurface { pos, _, h -> onChange(((pos.y / h).coerceIn(0f, 1f) * 360f)) },
    ) {
        drawRect(Brush.verticalGradient(HUE_STOPS))
        val y = (hue / 360f).coerceIn(0f, 1f) * (size.height - 1f)
        drawRect(Color.Black, Offset(-2.dp.toPx(), y - 2.dp.toPx()), androidx.compose.ui.geometry.Size(size.width + 4.dp.toPx(), 5.dp.toPx()))
        drawRect(Color.White, Offset(-1.dp.toPx(), y - 1.dp.toPx()), androidx.compose.ui.geometry.Size(size.width + 2.dp.toPx(), 3.dp.toPx()))
    }
}

/** Press and drag anywhere on the surface; reports the position in pixels with the surface size. */
private fun Modifier.dragSurface(onPos: (Offset, Float, Float) -> Unit): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        val down = awaitFirstDown()
        onPos(down.position, size.width.toFloat(), size.height.toFloat())
        down.consume()
        drag(down.id) {
            onPos(it.position, size.width.toFloat(), size.height.toFloat())
            it.consume()
        }
    }
}
