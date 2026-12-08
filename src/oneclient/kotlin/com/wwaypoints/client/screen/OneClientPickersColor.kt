package com.wwaypoints.client.screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wwaypoints.client.ColorUtil
import com.wwaypoints.client.WaypointColors
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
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
    val hexSource = remember { MutableInteractionSource() }
    val hexFocused by hexSource.collectIsFocusedAsState()

    val rgb = ColorUtil.hsvToRgb(hue, sat, value) and 0xFFFFFF

    fun applyHsv(h: Float, s: Float, v: Float) {
        hue = h
        sat = s.coerceIn(0f, 1f)
        value = v.coerceIn(0f, 1f)
        val next = ColorUtil.hsvToRgb(hue, sat, value) and 0xFFFFFF
        if (!hexFocused) hexText = HexColorText.format(next)
        if (editSlot >= 0) {
            WaypointColors.setPresetRgb(folder, editSlot, next)
            swatchTick++
        }
    }

    fun applyRgb(next: Int) {
        val hsv = ColorUtil.rgbToHsv(next and 0xFFFFFF)
        applyHsv(hsv[0], hsv[1], hsv[2])
        hexText = if (hexFocused) hexText else HexColorText.format(next)
    }

    fun endEdit() {
        if (editSlot < 0) return
        editSlot = -1
        hue = returnHsv[0]
        sat = returnHsv[1]
        value = returnHsv[2]
        hexText = HexColorText.format(ColorUtil.hsvToRgb(hue, sat, value))
    }

    fun beginEdit(slot: Int) {
        if (editSlot < 0) returnHsv = floatArrayOf(hue, sat, value)
        editSlot = slot
        val hsv = ColorUtil.rgbToHsv(WaypointColors.presetRgb(folder, slot))
        hue = hsv[0]; sat = hsv[1]; value = hsv[2]
        hexText = HexColorText.format(WaypointColors.presetRgb(folder, slot))
    }

    val dialogWidth = classicDp(360)
    val squareSize = classicDp(140)

    ModalDialog(
        onDismiss = onDismiss,
        width = dialogWidth.coerceAtLeast(300.dp),
        title = { Text(title ?: if (folder) "Folder Color" else "Pick Color", style = PolyTheme.typography.titleLarge) },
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
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.m), modifier = Modifier.fillMaxWidth()) {
            SaturationValueSquare(hue, sat, value, squareSize.coerceAtLeast(140.dp)) { s, v -> applyHsv(hue, s, v) }
            HueRail(hue, squareSize.coerceAtLeast(140.dp)) { h -> applyHsv(h, sat, value) }
            Column(verticalArrangement = Arrangement.spacedBy(spacing.s)) {
                Box(
                    Modifier.size(56.dp).background(rgbColor(rgb), theme.shapes.medium)
                        .border(1.dp, theme.borderColor, theme.shapes.medium),
                )
                if (quickColors) Text(
                    if (editSlot >= 0) "Editing preset ${editSlot + 1}" else if (folder) "Folder" else "Waypoint",
                    color = theme.textColorSecondary,
                    style = PolyTheme.typography.caption,
                )
            }
        }
        TextField(
            hexText,
            { text ->
                hexText = text
                val parsed = HexColorText.parseFlexible(text)
                if (parsed != null) {
                    val hsv = ColorUtil.rgbToHsv(parsed)
                    hue = hsv[0]; sat = hsv[1]; value = hsv[2]
                    if (editSlot >= 0) {
                        WaypointColors.setPresetRgb(folder, editSlot, parsed)
                        swatchTick++
                    }
                } else if (text.isNotBlank() && !HexColorText.looksLikeIncompleteHex(text)) {
                    hue = 0f; sat = 0f; value = 0f
                }
            },
            Modifier.fillMaxWidth(),
            placeholder = "#RRGGBB",
            maxLength = 64,
            interactionSource = hexSource,
            onSubmit = { if (editSlot < 0) { onPick(rgb); onDismiss() } },
            leading = { Box(Modifier.size(16.dp).background(rgbColor(rgb)).border(1.dp, theme.borderColor)) },
        )
        if (!quickColors) return@ModalDialog
        Text(
            if (editSlot >= 0) "Editing a quick color. Changes save immediately; press Done editing to return."
            else "Quick colors: click to use, double-click or right-click to edit a slot.",
            color = theme.textColorSecondary,
            style = PolyTheme.typography.caption,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(spacing.s), modifier = Modifier.fillMaxWidth()) {
            for (i in 0 until QUICK_SWATCHES) {
                val swatch = remember(swatchTick, i, folder) { WaypointColors.presetRgb(folder, i) and 0xFFFFFF }
                QuickSwatch(
                    color = swatch,
                    selected = if (editSlot >= 0) editSlot == i else swatch == rgb,
                    editing = editSlot == i,
                    onClick = { if (editSlot >= 0) beginEdit(i) else applyRgb(swatch) },
                    onEdit = { beginEdit(i) },
                    canReset = !WaypointColors.presetMatchesDefault(folder, i),
                    onReset = {
                        WaypointColors.resetPresetRgb(folder, i)
                        swatchTick++
                        if (editSlot == i) beginEdit(i)
                    },
                )
            }
        }
        if (editSlot >= 0) {
            val canReset = remember(swatchTick, editSlot) { !WaypointColors.presetMatchesDefault(folder, editSlot) }
            TextButton(
                "Reset slot to default",
                {
                    WaypointColors.resetPresetRgb(folder, editSlot)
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
private fun QuickSwatch(
    color: Int,
    selected: Boolean,
    editing: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    canReset: Boolean,
    onReset: () -> Unit,
) {
    val theme = PolyTheme.current
    val shape = theme.shapes.small
    TooltipBox(HexColorText.format(color) + if (editing) " (editing)" else "") {
        Box(
            Modifier.size(26.dp)
                .background(rgbColor(color), shape)
                .border(if (selected) 2.dp else 1.dp, if (selected) theme.textColor else theme.borderColor, shape)
                .pointerInput(color) { detectTapGestures(onTap = { onClick() }, onDoubleTap = { onEdit() }) }
                .contextMenu {
                    listOf(
                        MenuAction("Edit this color", onEdit),
                        MenuAction("Reset to default", onReset, enabled = canReset),
                    )
                },
        )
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
        val y = ((hue % 360f) / 360f).coerceIn(0f, 1f) * (size.height - 1f)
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
