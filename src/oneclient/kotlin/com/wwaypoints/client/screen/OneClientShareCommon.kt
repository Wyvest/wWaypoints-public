package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.wwaypoints.WaypointsClient
import com.wwaypoints.client.UiScale
import com.wwaypoints.client.sharing.SharingAvailability
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Divider
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TooltipBox
import org.polyfrost.design.ui.theme.PolyTheme
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// Shared pieces of the native sharing windows (share, invite, credit confirmation, membership):
// classic ScaledModalScreen sizing, the retired-release "sharing unavailable" body, headers and
// status lines. Owned by the share port.

/** Runs [block] on the client thread; sharing service callbacks may arrive on worker threads. */
internal fun onClient(block: () -> Unit) {
    Minecraft.getInstance().execute(block)
}

/** Classic `ScaledModalScreen` scale and logical canvas for the given minimum layout. */
internal class ShareModalCanvas(minimumWidth: Int = 0, minimumHeight: Int = 0) {
    val scale: Float
    val width: Int
    val height: Int

    init {
        val mc = Minecraft.getInstance()
        val guiW = mc.window.guiScaledWidth
        val guiH = mc.window.guiScaledHeight
        scale = ModalScaleFit.fit(
            UiScale.menuScaleFactor(mc, WaypointsClient.getConfig()), mc.window.guiScale.toDouble(),
            guiW, guiH, minimumWidth, minimumHeight,
        )
        width = max(1, (guiW / scale).roundToInt())
        height = max(1, (guiH / scale).roundToInt())
    }

    /** Classic `panelWidth = min(preferred, max(220, width - 24))`. */
    fun panelWidth(preferred: Int): Int = min(preferred, max(220, width - 24))

    /** Classic `panelHeight = min(preferred, max(minimum, height - 24))`. */
    fun panelHeight(preferred: Int, minimum: Int): Int = min(preferred, max(minimum, height - 24))

    /** The window size, in [OneClientWindowScreen] layout units, of a classic panel on this canvas. */
    fun units(panelWidth: Int, panelHeight: Int): Pair<Int, Int> = classicWindowUnits(panelWidth, panelHeight, scale)

    /** Classic `SharingUnavailableUi.buildIfBlocked` panel height for a blocked view. */
    fun blockedHeight(panelWidth: Int, context: String?): Int {
        val font = Minecraft.getInstance().font
        val textWidth = panelWidth - 20 - 32
        fun lines(text: String) = font.split(Component.literal(text), textWidth).size * (font.lineHeight + 3)
        val bottom = 44 + 22 + lines(SharingAvailability.detail()) +
            (if (context.isNullOrBlank()) 0 else 10 + lines(context)) + 10 + lines(SharingUnavailableUi.LOCAL_FEATURES)
        return min(height - 24, bottom + if (SharingAvailability.updateAvailable()) 86 else 46)
    }
}

/** Title row drawn by windows whose title or icon follows their state (classic modal header). */
@Composable
internal fun ShareHeader(title: String, icon: String?, onClose: (() -> Unit)?, iconTint: Color = PolyTheme.accent) {
    val spacing = PolyTheme.current.spacing
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) Icon(icon, null, Modifier.size(20.dp), tint = iconTint)
        Text(
            title, Modifier.weight(1f).padding(start = if (icon != null) spacing.m else 0.dp),
            style = PolyTheme.typography.titleLarge, maxLines = 1, legacyFormatting = false,
        )
        if (onClose != null) IconButton("close", "Close", onClose)
    }
    Divider()
}

/** Classic status color: failures in the error color, everything else muted. */
@Composable
internal fun ShareNotice(notice: String, modifier: Modifier = Modifier, maxLines: Int = 2) {
    if (notice.isBlank()) return
    val theme = PolyTheme.current
    val failure = notice.startsWith("Could") || notice.contains("required") || notice.contains("maximum")
    Text(notice, modifier, color = if (failure) theme.error else theme.mutedText, maxLines = maxLines, legacyFormatting = false)
}

/**
 * The classic retired-release view (`SharingUnavailableUi`): title, detail, context and the
 * local-features note, with Close, an optional "Get update" and the disabled [action] button.
 */
@Composable
internal fun ColumnScope.SharingBlockedBody(action: String?, context: String?, onClose: () -> Unit) {
    val theme = PolyTheme.current
    val spacing = theme.spacing
    Column(
        Modifier.fillMaxWidth().weight(1f).padding(horizontal = spacing.l),
        verticalArrangement = Arrangement.spacedBy(spacing.m),
    ) {
        Text(SharingAvailability.title(), style = PolyTheme.typography.bodyMedium)
        Text(SharingAvailability.detail(), color = theme.mutedText, legacyFormatting = false)
        if (!context.isNullOrBlank()) Text(context, color = theme.mutedText, legacyFormatting = false)
        // Classic draws this note at full size in its subtler text colour, like the party windows.
        Text(SharingUnavailableUi.LOCAL_FEATURES, color = theme.textColorSecondary, legacyFormatting = false)
        if (SharingAvailability.updateAvailable()) TextButton("Get update", { SharingUnavailableUi.openUpdate() })
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        TextButton("Close", onClose)
        Box(Modifier.weight(1f))
        if (action != null) SharingGatedButton(action, {}, enabled = false)
    }
}

/** A sharing action; while sharing is blocked it is disabled and explains why on hover. */
@Composable
internal fun SharingGatedButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean,
    icon: String? = null,
    style: ControlStyle = ControlStyle.Secondary,
    modifier: Modifier = Modifier,
) {
    val blocked = SharingAvailability.outdated()
    TooltipBox(if (blocked) SharingAvailability.hint() else null) {
        if (icon != null) TextButton(text, icon, onClick, modifier, style = style, enabled = enabled && !blocked)
        else TextButton(text, onClick, modifier, style = style, enabled = enabled && !blocked)
    }
}
