package com.wwaypoints.client.screen

import com.wwaypoints.client.compat.InputCompat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import org.polyfrost.design.ui.components.CardBorder
import org.polyfrost.design.ui.components.ControlRow
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Divider
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.MenuAction
import org.polyfrost.design.ui.components.Switch
import org.polyfrost.design.ui.components.TooltipBox
import org.polyfrost.design.ui.components.contextMenu
import org.polyfrost.oneconfig.api.ui.v1.components.KeybindField
import org.polyfrost.design.ui.components.SectionHeader
import org.polyfrost.design.ui.components.Select
import org.polyfrost.design.ui.components.Slider
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.ToggleControl
import org.polyfrost.design.ui.components.ToggleRow
import org.polyfrost.design.ui.components.cardSurface
import org.polyfrost.oneconfig.api.ui.v1.keybind.OneConfigKeybind
import org.polyfrost.design.ui.theme.PolyTheme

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
internal fun OneClientPage(content: @Composable ColumnScope.() -> Unit) {
    LaunchedEffect(Unit) {
        // Picks up changes made by keybinds, sharing callbacks and other screens, only when there are some.
        while (true) {
            delay(250L)
            OneClientPageRefresh.poll()
        }
    }
    val inSegment = LocalSection.current != null
    CompositionLocalProvider(LocalModAllowed provides live { ServerFeaturePolicy.allowsMod() }) {
        Column(
            Modifier.fillMaxWidth().padding(bottom = if (inSegment) 0.dp else PolyTheme.current.spacing.l),
            verticalArrangement = Arrangement.spacedBy(PolyTheme.current.spacing.xl),
            content = content,
        )
    }
}

/**
 * False while the server has turned wWaypoints off. Changes are refused then (see [saved]), so
 * setting rows show classic's "Restricted by server" lock instead of silently ignoring clicks.
 */
internal val LocalModAllowed = staticCompositionLocalOf { true }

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
    val spacing = PolyTheme.current.spacing
    Column(verticalArrangement = Arrangement.spacedBy(spacing.s)) {
        SectionHeader(title, eyebrow = false, textStyle = PolyTheme.typography.titleMedium, trailing = trailing)
        Column(Modifier.fillMaxWidth().cardSurface(hoverGlow = false, border = CardBorder.Solid)) {
            SectionScope(this).content()
        }
    }
}

@Composable
private fun SectionScope.separator() {
    if (rows++ > 0) Divider(Modifier.padding(horizontal = PolyTheme.current.spacing.l))
}

/**
 * OneClient's own setting-row affordance for classic's revert button: right-click the row for
 * "Reset to default", available once the value differs from its default.
 */
private fun Modifier.resettable(modified: Boolean, enabled: Boolean, onReset: (() -> Unit)?): Modifier =
    if (onReset == null) this
    else contextMenu { listOf(MenuAction("Reset to default", onReset, icon = "refresh", enabled = enabled && modified)) }

/** Classic's lock for a setting the server has turned off, with the same "Restricted by server" tip. */
@Composable
internal fun RestrictedLock() {
    TooltipBox(SettingsServerRestriction.LABEL) {
        Icon("lock", SettingsServerRestriction.LABEL, Modifier.size(16.dp))
    }
}

@Composable
internal fun SectionScope.SwitchRow(
    label: String,
    description: String?,
    checked: Boolean,
    enabled: Boolean = true,
    default: Boolean? = null,
    /** Turned off by the server: the switch is locked and says why. */
    restricted: Boolean = false,
    /** The saved choice when it differs from what is shown (a server lock reads OFF). */
    stored: Boolean = checked,
    onChange: (Boolean) -> Unit,
) {
    val locked = restricted || !LocalModAllowed.current
    val active = enabled && !locked
    val reset = default?.let { { onChange(it) } }
    if (locked) {
        Row(label, description, enabled = false, modified = default != null && stored != default, onReset = reset) {
            // The row adds the lock itself while the whole mod is off; don't show two.
            if (LocalModAllowed.current || reset == null) RestrictedLock()
            Switch(checked, onChange, enabled = false, stateLabel = false)
        }
        return
    }
    separator()
    ToggleRow(
        label, checked, onChange, Modifier.resettable(default != null && stored != default, active, reset),
        description = description, enabled = active, control = ToggleControl.Switch, framed = false,
    )
}

@Composable
internal fun SectionScope.Row(
    label: String,
    description: String?,
    enabled: Boolean = true,
    modified: Boolean = false,
    onReset: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit,
) {
    separator()
    // A setting row (one with a default) is locked while the server has turned wWaypoints off.
    val locked = onReset != null && !LocalModAllowed.current
    ControlRow(label, Modifier.resettable(modified, enabled && !locked, onReset), description = description, enabled = enabled && !locked) {
        if (locked) RestrictedLock()
        trailing()
    }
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
    default: T? = null,
    onSelect: (T) -> Unit,
) = Row(label, description, enabled, default != null && selected != default, default?.let { { onSelect(it) } }) {
    Select(selected, options, onSelect, Modifier.width(180.dp), label = name, enabled = enabled && LocalModAllowed.current)
}

@Composable
internal fun SectionScope.SliderRow(
    label: String,
    description: String?,
    value: Int,
    range: IntRange,
    enabled: Boolean = true,
    format: (Int) -> String = { it.toString() },
    default: Int? = null,
    onChange: (Int) -> Unit,
) = Row(label, description, enabled, default != null && value != default, default?.let { { onChange(it) } }) {
    Slider(
        value.toFloat(),
        { onChange(it.toInt()) },
        Modifier.width(220.dp),
        range = range.first.toFloat()..range.last.toFloat(),
        step = 1f,
        enabled = enabled && LocalModAllowed.current,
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
                    mouse != null -> InputCompat.recordedMouseKey(mouse)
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
    Text(text, modifier, color = PolyTheme.current.mutedText, style = PolyTheme.typography.small)
}

@Composable
internal fun Toolbar(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(PolyTheme.current.spacing.m),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** Another Minecraft mapping on the same key, as Controls would mark it. */
private fun conflicts(mapping: KeyMapping?): Boolean {
    if (mapping == null || mapping.isUnbound) return false
    return Minecraft.getInstance().options.keyMappings.any { it !== mapping && it.same(mapping) }
}
