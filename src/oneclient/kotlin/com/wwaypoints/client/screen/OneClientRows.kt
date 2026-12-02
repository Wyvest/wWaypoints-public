package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mojang.blaze3d.platform.InputConstants
import com.wwaypoints.WaypointsClient
import com.wwaypoints.client.ModConfig
import com.wwaypoints.client.ServerFeaturePolicy
import kotlinx.coroutines.delay
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import org.polyfrost.oneconfig.api.ui.v1.components.CardBorder
import org.polyfrost.oneconfig.api.ui.v1.components.ControlRow
import org.polyfrost.oneconfig.api.ui.v1.components.ControlStyle
import org.polyfrost.oneconfig.api.ui.v1.components.Divider
import org.polyfrost.oneconfig.api.ui.v1.components.KeybindField
import org.polyfrost.oneconfig.api.ui.v1.components.SectionHeader
import org.polyfrost.oneconfig.api.ui.v1.components.Select
import org.polyfrost.oneconfig.api.ui.v1.components.Slider
import org.polyfrost.oneconfig.api.ui.v1.components.Text
import org.polyfrost.oneconfig.api.ui.v1.components.TextButton
import org.polyfrost.oneconfig.api.ui.v1.components.ToggleControl
import org.polyfrost.oneconfig.api.ui.v1.components.ToggleRow
import org.polyfrost.oneconfig.api.ui.v1.components.cardSurface
import org.polyfrost.oneconfig.api.ui.v1.keybind.OneConfigKeybind
import org.polyfrost.oneconfig.api.ui.v1.theme.OneConfigTheme

internal fun config(): ModConfig = WaypointsClient.getConfig()

/** Saves and refreshes every page after a change to plain Java settings. */
internal fun saved(change: () -> Unit) {
    if (!ServerFeaturePolicy.allowsMod()) return
    change()
    WaypointsClient.saveConfig()
    OneClientPages.changed()
}

/** Reads Java state so a composable recomposes after [OneClientPages.changed]. */
@Composable
internal fun <T> live(read: () -> T): T {
    OneClientPages.revision.intValue
    return read()
}

/** A wWaypoints tab body; OneClient's mod page supplies the scrolling and gutters. */
@Composable
internal fun OneClientPage(refreshMillis: Long = 1000L, content: @Composable ColumnScope.() -> Unit) {
    LaunchedEffect(Unit) {
        // Picks up changes made by keybinds, sharing callbacks and other screens.
        while (true) {
            delay(refreshMillis)
            OneClientPages.changed()
        }
    }
    val inSegment = LocalSection.current != null
    Column(
        Modifier.fillMaxWidth().padding(bottom = if (inSegment) 0.dp else OneConfigTheme.current.spacing.l),
        verticalArrangement = Arrangement.spacedBy(OneConfigTheme.current.spacing.xl),
        content = content,
    )
}

/**
 * The section a OneClient marker row renders. OneClient's mod page draws that section's
 * header and card, so [Section] then emits only its rows; null renders whole pages.
 */
internal val LocalSection = staticCompositionLocalOf<String?> { null }

internal class SectionScope(val column: ColumnScope) {
    var rows = 0
}

/** A titled group of rows in one card, matching OneClient's own mod settings. */
@Composable
internal fun Section(title: String, trailing: (@Composable RowScope.() -> Unit)? = null, content: @Composable SectionScope.() -> Unit) {
    val only = LocalSection.current
    if (only != null) {
        if (only == title) Column(Modifier.fillMaxWidth()) { SectionScope(this).content() }
        return
    }
    val spacing = OneConfigTheme.current.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.s)) {
        SectionHeader(title, eyebrow = false, textStyle = OneConfigTheme.typography.titleMedium, trailing = trailing)
        Column(Modifier.fillMaxWidth().cardSurface(hoverGlow = false, border = CardBorder.Solid)) {
            SectionScope(this).content()
        }
    }
}

@Composable
private fun SectionScope.separator() {
    if (rows++ > 0) Divider(Modifier.padding(horizontal = OneConfigTheme.current.spacing.l))
}

@Composable
internal fun SectionScope.SwitchRow(
    label: String,
    description: String?,
    checked: Boolean,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) {
    separator()
    ToggleRow(label, checked, onChange, description = description, enabled = enabled, control = ToggleControl.Switch, framed = false)
}

@Composable
internal fun SectionScope.Row(
    label: String,
    description: String?,
    enabled: Boolean = true,
    trailing: @Composable RowScope.() -> Unit,
) {
    separator()
    ControlRow(label, description = description, enabled = enabled, trailing = trailing)
}

@Composable
internal fun SectionScope.ButtonRow(
    label: String,
    description: String?,
    button: String,
    enabled: Boolean = true,
    style: ControlStyle = ControlStyle.Secondary,
    onClick: () -> Unit,
) = Row(label, description, enabled) {
    TextButton(button, onClick, enabled = enabled, style = style)
}

@Composable
internal fun <T> SectionScope.SelectRow(
    label: String,
    description: String?,
    selected: T,
    options: List<T>,
    name: (T) -> String,
    enabled: Boolean = true,
    onSelect: (T) -> Unit,
) = Row(label, description, enabled) {
    Select(selected, options, onSelect, Modifier.width(180.dp), label = name, enabled = enabled)
}

@Composable
internal fun SectionScope.SliderRow(
    label: String,
    description: String?,
    value: Int,
    range: IntRange,
    enabled: Boolean = true,
    format: (Int) -> String = { it.toString() },
    onChange: (Int) -> Unit,
) = Row(label, description, enabled) {
    Slider(
        value.toFloat(),
        { onChange(it.toInt()) },
        Modifier.width(220.dp),
        range = range.first.toFloat()..range.last.toFloat(),
        step = 1f,
        enabled = enabled,
        valueText = { format(it.toInt()) },
    )
}

/** A Minecraft key mapping edited with OneConfig's own keybind recorder. */
@Composable
internal fun SectionScope.KeyRow(label: String, description: String?, mapping: KeyMapping?, enabled: Boolean = true) =
    Row(label, description, enabled && mapping != null) {
        val key = live { mapping?.let { InputConstants.getKey(it.saveString()) } }
        val bind = key?.takeIf { it != InputConstants.UNKNOWN }?.let {
            if (it.type == InputConstants.Type.MOUSE) OneConfigKeybind(null, intArrayOf(it.value), 0, 0L) { false }
            else OneConfigKeybind(intArrayOf(it.value), null, 0, 0L) { false }
        }
        KeybindField(bind, { changed ->
            if (mapping == null) return@KeybindField
            val code = changed?.keyCodes?.firstOrNull()
            val mouse = changed?.mouseBtns?.firstOrNull()
            mapping.setKey(
                when {
                    code != null -> InputConstants.Type.KEYSYM.getOrCreate(code)
                    mouse != null -> InputConstants.Type.MOUSE.getOrCreate(mouse)
                    else -> InputConstants.UNKNOWN
                }
            )
            KeyMapping.resetMapping()
            Minecraft.getInstance().options.save()
            OneClientPages.changed()
        }, enabled = enabled && mapping != null, singleKey = true, conflict = live { conflicts(mapping) })
    }

@Composable
internal fun Muted(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, color = OneConfigTheme.current.mutedText, style = OneConfigTheme.typography.small)
}

@Composable
internal fun Toolbar(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(OneConfigTheme.current.spacing.m),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** Another Minecraft mapping on the same key, as Controls would mark it. */
private fun conflicts(mapping: KeyMapping?): Boolean {
    if (mapping == null || mapping.isUnbound) return false
    return Minecraft.getInstance().options.keyMappings.any { it !== mapping && it.same(mapping) }
}
