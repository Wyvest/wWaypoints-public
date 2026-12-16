package com.wwaypoints.client.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.wwaypoints.client.ColorUtil
import com.wwaypoints.client.WaypointIcons
import com.wwaypoints.client.compat.CompatSliderButton
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.components.EditBox
import org.polyfrost.compose.minecraft.mc.McItemIcon
import org.polyfrost.design.ui.components.Checkbox
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Divider
import org.polyfrost.design.ui.components.DropdownMenu
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.MenuAction
import org.polyfrost.design.ui.components.RangeSlider
import org.polyfrost.design.ui.components.Slider
import org.polyfrost.design.ui.components.SurfaceKind
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.components.TooltipBox
import org.polyfrost.design.ui.components.themedSurface
import org.polyfrost.design.ui.theme.PolyTheme
import kotlin.math.max
import kotlin.math.min

/**
 * Draws every classic widget the composer built (preset bars, property rows, toggles, sliders,
 * dropdowns, text fields, palettes) as its design-ui counterpart at the classic rectangle.
 */
@Composable
internal fun StylistGeom.ClassicWidgets(ui: StylistUiState) {
    val c = ui.classic
    val props = c.composerPropsScrollWidgets.toHashSet()
    val counts = HashMap<String, Int>()
    for (child in c.children()) {
        val w = child as? AbstractWidget ?: continue
        // Classic registers property rows as fixed (content scroll skips them); they still draw here.
        if (!w.visible || (w in c.fixedWidgets && w !in props)) continue
        val base = c.composerPropsScrollBaseYByWidget[w] ?: c.contentBaseY[w] ?: w.y
        val id = "${w.javaClass.name}:${w.x}:$base:${w.width}"
        val n = counts.merge(id, 1, Int::plus)!!
        key("$id#$n") {
            if (w in props) {
                var clipTop = c.composerPropsScrollTop
                var clipBottom = c.composerPropsScrollBottom
                val disclosure = c.composerPropsDisclosureKeyByWidget[w]
                val clip = disclosure?.let { c.composerDisclosureClips[it] }
                if (disclosure == null || clip != null) {
                    if (clip != null) {
                        clipTop = max(clipTop, Math.round(clip.startY - c.composerPropsScroll).toInt())
                        clipBottom = min(clipBottom, Math.round(clip.animatedBottom - c.composerPropsScroll).toInt())
                    }
                    if (clipBottom > clipTop && w.y + w.height > clipTop && w.y < clipBottom) {
                        ClipRegion(c.composerPropsPanelX, clipTop, c.composerPropsPanelW, clipBottom - clipTop) {
                            ClassicWidget(ui, w, "$id#$n")
                        }
                    }
                }
            } else {
                ClassicWidget(ui, w, "$id#$n")
            }
        }
    }
}

/** Registers a window-pixel rectangle whose clicks stay with the native control. */
@Composable
private fun Modifier.nativeZone(ui: StylistUiState, key: Any): Modifier {
    DisposableEffect(key) { onDispose { ui.nativeZones.remove(key) } }
    return this.onGloballyPositioned { ui.nativeZones[key] = it.boundsInWindow() }
}

private fun tooltipText(ui: StylistUiState, w: AbstractWidget): String? =
    ui.classic.tooltips.nativeLines(w)?.joinToString("\n") { it.string }?.takeIf { it.isNotBlank() }

@Composable
private fun StylistGeom.ClassicWidget(ui: StylistUiState, w: AbstractWidget, id: String) {
    val tip = tooltipText(ui, w)
    Place(w.x, w.y, w.width, w.height) {
        TooltipBox(tip, Modifier.fillMaxSize()) {
            WidgetVisual(ui, w, id)
        }
    }
}

@Composable
private fun StylistGeom.WidgetVisual(ui: StylistUiState, w: AbstractWidget, id: String) {
    val c = ui.classic
    val theme = PolyTheme.current
    val size = if (dp(w.height) < 31.dp) ControlSize.Compact else ControlSize.Regular
    Box(Modifier.fillMaxSize()) { when (w) {
        is EditBox -> StylistTextField(ui, w, id, size)
        is UiDropdown<*> -> StylistDropdown(ui, w, id, size)
        is UiRangeSlider -> StylistRangeSlider(ui, w)
        is CompatSliderButton -> {
            // Typed values live in plain Java fields; re-read them every frame.
            ui.frame.intValue
            val edit = (w as? NativeInlineEdit)?.takeIf { it.nativeInlineEditing() }
            VisualOnly(Modifier.fillMaxSize()) { source ->
                if (edit != null) {
                    // Classic types into a value box over the label (`UiSliderUtil.renderInlineEdit`).
                    val font = Minecraft.getInstance().font
                    val typed = (edit.nativeInlineText() ?: "") + (edit.nativeInlineSuffix() ?: "")
                    val boxW = (font.width(typed) + 12).coerceIn(38, max(38, w.width - 32))
                    Box(
                        Modifier.align(Alignment.TopCenter).size(dp(boxW), dp(UiSliderLayout.valueBoxHeight(w.height)))
                            .themedSurface(SurfaceKind.Field, borderColor = PolyTheme.accent),
                        contentAlignment = Alignment.Center,
                    ) { InlineEditText(ui, edit) }
                } else {
                    // Classic centers the value above the track.
                    Text(
                        w.message.string, Modifier.align(Alignment.TopCenter), maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = if (w.active) theme.textColor else theme.textColorSecondary,
                    )
                }
                // Classic insets the track 8 units from each side of the row (`UiSliderUtil.renderSlider`).
                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = dp(8)).height(dp(10)).wrapContentHeight(Alignment.CenterVertically, unbounded = true)) {
                    Slider(
                        w.nativeSliderValue().toFloat(), {}, Modifier.fillMaxWidth(), enabled = w.active,
                        interactionSource = source, size = ControlSize.Compact, sound = null,
                    )
                }
            }
        }
        is UiFillBox -> VisualOnly(Modifier.align(Alignment.Center)) { Checkbox(w.nativeChecked(), null, enabled = w.active) }
        is UiIconButton -> VisualOnly(Modifier.fillMaxSize()) { source ->
            TextButton(
                w.nativeLabel().string, {}, Modifier.fillMaxSize(), size = size, enabled = w.active,
                interactionSource = source, sound = null,
                leading = { McItemIcon(WaypointIcons.stack(w.nativeIconId()), Modifier.size(16.dp)) },
            )
        }
        is UiTextureButton -> VisualOnly(Modifier.align(Alignment.Center)) { source ->
            IconButton("refresh", w.message.string, {}, enabled = w.active, size = size, interactionSource = source)
        }
        is SettingsRevertButton -> {
            if (w.isMouseOver(w.x + w.width / 2.0, w.y + w.height / 2.0)) {
                VisualOnly(Modifier.align(Alignment.Center)) { source ->
                    IconButton("undo", w.message.string, {}, size = ControlSize.Compact, interactionSource = source, tooltip = null)
                }
            }
        }
        is ComposerResetButton -> VisualOnly(Modifier.fillMaxSize()) { source ->
            // Classic draws these as full-width labeled buttons ("Apply Changes to Preset", "Restore Preset").
            val label = w.message.string
            val orange = w.classicField<Boolean>("orange") == true
            TextButton(
                label, {}, Modifier.fillMaxSize(), size = size, enabled = w.active, interactionSource = source, sound = null,
                style = if (orange || label.contains("apply", ignoreCase = true)) ControlStyle.Secondary else ControlStyle.Danger,
                leading = {
                    Icon(if (label.contains("apply", ignoreCase = true)) "copy-plus" else "undo", null, Modifier.size(16.dp))
                },
            )
        }
        is UiButton -> VisualOnly(Modifier.fillMaxSize()) { source ->
            TextButton(
                w.message.string, {}, Modifier.fillMaxSize(), size = size, enabled = w.active,
                interactionSource = source, sound = null,
            )
        }
        is PresetColorPaletteWidget -> StylistPalette(w)
        else -> AnonymousWidget(ui, w)
    } }
}

/** Classic anonymous widgets: dividers, notices, the preview color swatch and its HSV picker. */
@Composable
private fun StylistGeom.AnonymousWidget(ui: StylistUiState, w: AbstractWidget) {
    val c = ui.classic
    val theme = PolyTheme.current
    val swatch = c.composerPreviewColorSwatchRect
    val overlay = c.composerPreviewColorOverlayRect
    Box(Modifier.fillMaxSize()) { when {
        w.javaClass.enclosingClass == SettingsComposerDisabledLayerControls::class.java -> Box(Modifier.fillMaxSize()) {
            Text(
                "Enable this layer to edit its properties.", Modifier.align(Alignment.Center),
                color = theme.textColorSecondary, style = PolyTheme.typography.small,
            )
        }
        w.x == swatch[0] && w.y == swatch[1] && w.width == swatch[2] && w.height == swatch[3] -> {
            val rgb = ColorUtil.hsvToRgb(c.stylistPreviewHueDeg, c.stylistPreviewS, c.stylistPreviewV) and 0xFFFFFF
            Box(Modifier.fillMaxSize().background(opaqueColor(rgb), theme.checkBoxShape).border(1.dp, theme.borderColor, theme.checkBoxShape))
        }
        w.x == overlay[0] && w.width == overlay[2] && w.height == overlay[3] && w.height > 40 -> {
            if (c.composerPreviewColorPickerOpen) PreviewHsvOverlay(c, w)
        }
        w.message.string.isBlank() -> Divider(Modifier.align(Alignment.Center).fillMaxWidth())
        else -> Box(Modifier.fillMaxSize()) {
            Text(w.message.string, Modifier.align(Alignment.CenterStart), color = theme.textColorSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    } }
}

internal fun opaqueColor(rgb: Int): Color = Color(0xFF000000.toInt() or (rgb and 0xFFFFFF))

/** The preview color HSV square and hue strip, same geometry as the classic overlay. */
@Composable
private fun StylistGeom.PreviewHsvOverlay(c: LabelStylistController, w: AbstractWidget) {
    val theme = PolyTheme.current
    val pad = 8
    val svSize = w.height - pad * 2
    val hueW = 12
    val gap = 6
    val inner = StylistGeom(u, w.x, w.y)
    Box(Modifier.fillMaxSize().themedSurface(SurfaceKind.Popup)) {
        val hueColor = opaqueColor(ColorUtil.hsvToRgb(c.stylistPreviewHueDeg, 1f, 1f))
        inner.Place(
            w.x + pad, w.y + pad, svSize, svSize,
            Modifier.background(Brush.horizontalGradient(listOf(Color.White, hueColor)))
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                .border(1.dp, theme.borderColor),
        ) {}
        val selX = w.x + pad + (c.stylistPreviewS.coerceIn(0f, 1f) * (svSize - 1)).toInt()
        val selY = w.y + pad + ((1f - c.stylistPreviewV).coerceIn(0f, 1f) * (svSize - 1)).toInt()
        inner.Place(selX - 3, selY - 3, 7, 7, Modifier.border(1.dp, theme.textColor).border(2.dp, theme.pageBackground)) {}
        val hueX = w.x + pad + svSize + gap
        val hues = (0..6).map { opaqueColor(ColorUtil.hsvToRgb(it * 60f, 1f, 1f)) }
        inner.Place(hueX, w.y + pad, hueW, svSize, Modifier.background(Brush.verticalGradient(hues)).border(1.dp, theme.borderColor)) {}
        val hueSelY = w.y + pad + ((c.stylistPreviewHueDeg / 360f).coerceIn(0f, 1f) * (svSize - 1)).toInt()
        inner.Place(hueX - 2, hueSelY - 1, hueW + 4, 3, Modifier.background(theme.textColor).border(1.dp, theme.pageBackground)) {}
    }
}

/** A classic text box as a design-ui field; edits go through the box's own filter and responder. */
@Composable
private fun StylistGeom.StylistTextField(ui: StylistUiState, box: EditBox, id: String, size: ControlSize) {
    val c = ui.classic
    var text by remember(id) { mutableStateOf(box.value) }
    var focused by remember(id) { mutableStateOf(false) }
    val focus = remember(id) { FocusRequester() }
    val rename = c.composerPresetRenameActive && box === c.composerPresetRenameBox
    LaunchedEffect(id, rename) { if (rename) runCatching { focus.requestFocus() } }
    if (!focused && text != box.value) text = box.value
    DisposableEffect(id) { onDispose { if (focused) ui.textFieldFocused = false } }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { TextField(
        text,
        { v ->
            box.value = v
            text = box.value
        },
        Modifier.fillMaxWidth().nativeZone(ui, id).focusRequester(focus).onFocusChanged {
            focused = it.hasFocus
            ui.textFieldFocused = it.hasFocus
        },
        enabled = box.isActive,
        size = size,
        onSubmit = {
            if (c.composerPresetRenameActive && box === c.composerPresetRenameBox) c.composerExitPresetRename(true)
        },
    ) }
}

/** A classic dropdown as a design-ui menu; choices go through the dropdown's own handler. */
@Composable
private fun StylistGeom.StylistDropdown(ui: StylistUiState, raw: UiDropdown<*>, id: String, size: ControlSize) {
    @Suppress("UNCHECKED_CAST")
    val dropdown = raw as UiDropdown<Any?>
    val expanded = ui.openDropdown.value == id
    var lastClick by remember(id) { mutableLongStateOf(0L) }
    val header = dropdown.nativeHeaderLabel() ?: ""
    Box(Modifier.fillMaxSize().nativeZone(ui, id)) {
        TextButton(
            header,
            {
                val now = System.currentTimeMillis()
                if (now - lastClick < 350L && dropdown.nativeHeaderDoubleClick()) {
                    ui.openDropdown.value = null
                    lastClick = 0L
                } else {
                    lastClick = now
                    ui.openDropdown.value = if (expanded) null else id
                }
            },
            Modifier.fillMaxSize(), style = ControlStyle.Secondary, size = size, enabled = dropdown.active,
            trailing = { Icon("down", null, Modifier.size(14.dp)) },
        )
        if (expanded) {
            DisposableEffect(id) { onDispose { ui.occluders.remove(id) } }
            // The body is drawn scaled down to the classic size, but popups are not: scale their density to
            // match, and anchor them to a box of the button's on-screen size (the popup measures its anchor
            // unscaled, which made the menu twice as wide and placed it too low).
            val scale = ui.contentScale.floatValue
            val host = LocalDensity.current
            val scaled = Density(host.density * scale, host.fontScale)
            Box(Modifier.fillMaxSize(scale)) { CompositionLocalProvider(LocalDensity provides scaled) {
                DropdownMenu(
                    true,
                    { if (ui.openDropdown.value == id) ui.openDropdown.value = null },
                    dropdown.nativeOptions().map { option ->
                        val label = dropdown.nativeOptionLabel(option) ?: ""
                        MenuAction(label, {
                            ui.openDropdown.value = null
                            dropdown.nativeChoose(option)
                        }, checked = label == header)
                    },
                    Modifier.onGloballyPositioned { ui.occluders[id] = it.boundsInWindow() },
                    matchAnchorWidth = true,
                )
            } }
        }
    }
}

/**
 * `UiRangeSlider`: the two value boxes centred above the track with an arrow between them, as
 * classic draws them, and the track with both handles.
 */
@Composable
private fun StylistGeom.StylistRangeSlider(ui: StylistUiState, w: UiRangeSlider) {
    // Typed values live in plain Java fields; re-read them every frame.
    ui.frame.intValue
    val inner = StylistGeom(u, w.x, w.y)
    for (start in listOf(true, false)) {
        val r = w.nativeValueBox(start)
        val editing = w.nativeEditingStart() == start
        val surface = if (editing) Modifier.themedSurface(SurfaceKind.Field, borderColor = PolyTheme.accent) else Modifier.themedSurface(SurfaceKind.Field)
        inner.Place(r[0], r[1], r[2], r[3], surface) {
            if (editing) {
                Box(Modifier.align(Alignment.Center)) { InlineEditText(ui, w) }
            } else {
                Text(w.nativeValueText(start), Modifier.align(Alignment.Center), style = PolyTheme.typography.small, maxLines = 1)
            }
        }
    }
    val box = w.nativeValueBox(true)
    val arrowEnd = w.nativeValueBox(false)
    inner.Place(box[0] + box[2], box[1], max(1, arrowEnd[0] - box[0] - box[2]), box[3]) {
        Icon(
            "right-arrow", null, Modifier.align(Alignment.Center).size(dp(box[3]) * 0.7f),
            tint = if (w.active) PolyTheme.current.textColor else PolyTheme.current.textColorSecondary,
        )
    }
    val track = w.nativeTrack()
    val trackW = max(1, track[2])
    val s = ((w.nativeHandleX(true) - track[0]).toFloat() / trackW).coerceIn(0f, 1f)
    val e = ((w.nativeHandleX(false) - track[0]).toFloat() / trackW).coerceIn(0f, 1f)
    inner.Place(track[0], track[1] - 6, trackW, 12) {
        VisualOnly(Modifier.fillMaxSize()) { source ->
            Box(Modifier.fillMaxWidth().align(Alignment.Center).wrapContentHeight(Alignment.CenterVertically, unbounded = true)) {
                RangeSlider(s, e, { _, _ -> }, Modifier.fillMaxWidth(), enabled = w.active, interactionSource = source, size = ControlSize.Compact)
            }
        }
    }
}

/**
 * A classic inline number entry drawn in place: the typed text with the select-all highlight or
 * the blinking caret. The widget keeps the text and handles every key, as in classic.
 */
@Composable
private fun InlineEditText(ui: StylistUiState, edit: NativeInlineEdit) {
    // The text, caret and blink change every frame in plain Java fields.
    ui.frame.intValue
    val theme = PolyTheme.current
    val text = edit.nativeInlineText() ?: ""
    val selectAll = edit.nativeInlineSelectAll() && text.isNotEmpty()
    val caret = edit.nativeInlineCaret().coerceIn(0, text.length)
    val caretOn = !edit.nativeInlineSelectAll() && (System.currentTimeMillis() / 450L) % 2L == 0L
    val highlight = PolyTheme.accent.copy(alpha = 0.45f)
    val caretColor = theme.textColor
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    BasicText(
        text + (edit.nativeInlineSuffix() ?: ""),
        Modifier.drawBehind {
            val l = layout ?: return@drawBehind
            if (selectAll) drawRect(highlight, size = Size(l.getHorizontalPosition(text.length, true), size.height))
            if (caretOn) drawRect(caretColor, Offset(l.getHorizontalPosition(caret, true), 0f), Size(1.dp.toPx(), size.height))
        },
        style = PolyTheme.typography.small.copy(color = theme.textColor),
        maxLines = 1,
        softWrap = false,
        onTextLayout = { layout = it },
    )
}

/** The fixed color palette: nine preset swatches plus the custom color slot. */
@Composable
private fun StylistGeom.StylistPalette(w: PresetColorPaletteWidget) {
    val theme = PolyTheme.current
    val layout = PresetColorPaletteWidget.layout(w.x, w.y, w.width, w.height)
    val inner = StylistGeom(u, w.x, w.y)
    val selected = w.nativeSelectedColor()
    var presetSelected = false
    for (i in 0 until PresetColorPaletteWidget.PRESET_COLOR_COUNT) {
        val rgb = w.nativePresetColor(i)
        val isSel = WaypointListColorPickerRenderer.swatchMatches(selected, rgb)
        presetSelected = presetSelected || isSel
        inner.Swatch(layout.startX() + i * (layout.size() + layout.gap()), layout.startY(), layout.size(), rgb, isSel, null)
    }
    val customX = layout.startX() + PresetColorPaletteWidget.PRESET_COLOR_COUNT * (layout.size() + layout.gap())
    inner.Swatch(customX, layout.startY(), layout.size(), selected, !presetSelected, "paintbrush")
}

@Composable
private fun StylistGeom.Swatch(x: Int, y: Int, size: Int, rgb: Int, selected: Boolean, icon: String?) {
    val theme = PolyTheme.current
    val border = if (selected) Modifier.border(2.dp, PolyTheme.accent, theme.checkBoxShape) else Modifier.border(1.dp, theme.borderColor, theme.checkBoxShape)
    Place(x, y, size, size, Modifier.background(opaqueColor(rgb), theme.checkBoxShape).then(border)) {
        if (icon != null) {
            val luminance = ((rgb shr 16 and 0xFF) * 299 + (rgb shr 8 and 0xFF) * 587 + (rgb and 0xFF) * 114) / 1000
            Icon(icon, null, Modifier.align(Alignment.Center).size(dp(size * 0.6f)), tint = if (luminance > 140) Color.Black else Color.White)
        }
    }
}
