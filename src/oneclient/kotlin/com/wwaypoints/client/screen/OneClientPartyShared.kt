package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wwaypoints.WaypointsClient
import com.wwaypoints.client.UiScale
import com.wwaypoints.client.sharing.SharingAvailability
import com.wwaypoints.client.sharing.SharingPlayerIdentities
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import org.polyfrost.design.ui.components.ConfirmDialog
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TooltipBox
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.oneconfig.api.ui.v1.components.PlayerHead
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// Shared pieces of the party / sharing port: classic modal sizing, the window base with a
// one-second clock and the retired-release (sharing unavailable) view, player faces and the
// classic two-button confirmation.

/** The logical canvas a classic `ScaledModalScreen` lays out in, and the scale it draws at. */
internal class PartyModalFrame(val scale: Float, val width: Int, val height: Int)

/** `ScaledModalScreen.init` scale and canvas for a modal with the given minimum layout. */
internal fun partyModalFrame(minimumLayoutWidth: Int = 0, minimumLayoutHeight: Int = 0): PartyModalFrame {
    val mc = Minecraft.getInstance()
    val guiW = mc.window.guiScaledWidth
    val guiH = mc.window.guiScaledHeight
    val scale = ModalScaleFit.fit(
        UiScale.menuScaleFactor(mc, WaypointsClient.getConfig()), mc.window.guiScale.toDouble(),
        guiW, guiH, minimumLayoutWidth, minimumLayoutHeight,
    ).coerceAtLeast(0.05f)
    return PartyModalFrame(scale, max(1, (guiW / scale).roundToInt()), max(1, (guiH / scale).roundToInt()))
}

/** Classic default panel size: `min(preferred, max(floor, canvas - 24))`. */
internal fun PartyModalFrame.panelWidth(preferred: Int): Int = min(preferred, max(220, width - 24))
internal fun PartyModalFrame.panelHeight(preferred: Int, minimum: Int): Int = min(preferred, max(minimum, height - 24))

/** A classic panel of [w]x[h] layout units in [OneClientWindowScreen] units. */
internal fun PartyModalFrame.units(w: Int, h: Int): Pair<Int, Int> = classicWindowUnits(w, h, scale)

/** `SharingUnavailableUi.buildIfBlocked` panel height for [panelWidth] and its context line. */
internal fun PartyModalFrame.blockedPanelHeight(panelWidth: Int, padding: Int, context: String?): Int {
    val font = Minecraft.getInstance().font
    val width = max(1, panelWidth - padding * 2 - 32)
    fun lines(text: String) = font.split(Component.literal(text), width).size * (font.lineHeight + 3)
    val body = 44 + 22 + lines(SharingAvailability.detail()) +
        (if (context.isNullOrBlank()) 0 else 10 + lines(context)) + 10 + lines(SharingUnavailableUi.LOCAL_FEATURES)
    return min(height - 24, body + if (SharingAvailability.updateAvailable()) 86 else 46)
}

/**
 * Base of the party / sharing windows. [previousScreen] is the screen that was showing when the
 * classic popup would have opened (its visual parent), so closing returns exactly there, as the
 * classic `closeToParent` does. [now] ticks once a second for countdowns; [blocked] follows
 * `SharingAvailability.outdated()` like the classic `watchSharingAvailability` rebuild.
 */
internal abstract class OneClientPartyWindow(
    title: String,
    previousScreen: Screen?,
    icon: String? = null,
) : OneClientWindowScreen(title, previousScreen, icon) {
    var now by mutableLongStateOf(System.currentTimeMillis())
        private set
    var blocked by mutableStateOf(SharingAvailability.outdated())
        private set
    var updateAvailable by mutableStateOf(SharingAvailability.updateAvailable())
        private set

    override fun tick() {
        super.tick()
        val time = System.currentTimeMillis()
        if (time / 1000L != now / 1000L) now = time
        blocked = SharingAvailability.outdated()
        updateAvailable = SharingAvailability.updateAvailable()
        onTick()
    }

    /** Per-tick work of the classic screen's `tick()`. */
    open fun onTick() {}

    /** Classic `closeToParent`. */
    fun close() = dismiss()
}

/** Runs [action] on the client thread (service callbacks may complete elsewhere). */
internal fun partyOnClient(action: () -> Unit) {
    Minecraft.getInstance().execute(action)
}

/** The classic retired-release body (`SharingUnavailableUi`): explanation, Get update, Close and the gated action. */
@Composable
internal fun ColumnScope.PartySharingBlockedBody(window: OneClientPartyWindow, action: String?, context: String?) {
    val theme = PolyTheme.current
    val spacing = theme.spacing
    Column(
        Modifier.fillMaxWidth().weight(1f).padding(horizontal = spacing.xl),
        verticalArrangement = Arrangement.spacedBy(spacing.m),
    ) {
        Text(SharingAvailability.title(), color = theme.textColor, style = PolyTheme.typography.heading, legacyFormatting = false)
        Text(SharingAvailability.detail(), color = theme.mutedText, legacyFormatting = false)
        if (!context.isNullOrBlank()) Text(context, color = theme.mutedText, legacyFormatting = false)
        Text(SharingUnavailableUi.LOCAL_FEATURES, color = theme.textColorSecondary, legacyFormatting = false)
        if (window.updateAvailable) TextButton("Get update", { SharingUnavailableUi.openUpdate() })
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        TextButton("Close", window::close)
        Box(Modifier.weight(1f))
        if (action != null) {
            TooltipBox(SharingAvailability.hint()) { TextButton(action, {}, enabled = false) }
        }
    }
}

/** UUID used for a player's face: the given id, the remembered sharing id, or the local account. */
internal fun partyPlayerUuid(username: String?, uuid: String? = null): UUID? {
    WaypointPlayerSkinUtil.parseUuidOrNull(uuid)?.let { return it }
    if (username.isNullOrBlank()) return null
    WaypointPlayerSkinUtil.parseUuidOrNull(SharingPlayerIdentities.uuid(username))?.let { return it }
    val mc = Minecraft.getInstance()
    return if (username.equals(mc.user.name, ignoreCase = true)) WaypointPlayerSkinUtil.resolveLocalUuid(mc) else null
}

/** The player's skin face (OneConfig's themed head, initial placeholder while loading). */
@Composable
internal fun PartyPlayerFace(username: String?, uuid: String?, size: Dp = 24.dp, modifier: Modifier = Modifier) {
    val id = remember(username, uuid) { partyPlayerUuid(username, uuid) }
    PlayerHead(id, size, modifier, name = username ?: "Player")
}

/** One-line text that ends with an ellipsis, like the classic `fit` helpers. */
@Composable
internal fun FitText(text: String, modifier: Modifier = Modifier, muted: Boolean = false, color: androidx.compose.ui.graphics.Color? = null) {
    val theme = PolyTheme.current
    Text(
        text, modifier,
        color = color ?: if (muted) theme.mutedText else theme.textColor,
        maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false, legacyFormatting = false,
    )
}

/** A pending classic `StyledConfirmPopupScreen`: title, message and both button labels. */
internal class PartyConfirm(
    val title: String,
    val message: String,
    val confirmLabel: String,
    val cancelLabel: String,
    val onConfirm: () -> Unit,
)

/** Shows [request] (if any) with the classic labels; [clear] drops it after either answer. */
@Composable
internal fun PartyConfirmDialog(request: PartyConfirm?, clear: () -> Unit) {
    if (request == null) return
    ConfirmDialog(
        request.title, request.message, request.confirmLabel,
        onConfirm = { clear(); request.onConfirm() },
        onDismiss = clear,
        dismissLabel = request.cancelLabel,
        style = ControlStyle.Danger,
    )
}
