package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import com.google.gson.JsonObject
import com.wwaypoints.client.UiScale
import com.wwaypoints.client.label.preset.LabelPreset
import com.wwaypoints.client.label.preset.LabelPresetStore
import com.wwaypoints.client.sharing.PresetSharingService
import com.wwaypoints.client.label.preset.SharedPresetSnapshot
import com.wwaypoints.client.sharing.SharingAvailability
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import org.polyfrost.design.ui.components.CardBorder
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Divider
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.components.cardSurface
import org.polyfrost.design.ui.theme.PolyTheme
import java.util.UUID
import kotlinx.coroutines.delay

// Native "Send preset" panel (classic PresetSendScreen): exact-account sending by Minecraft username.

private val USERNAME = Regex("[A-Za-z0-9_]{3,16}")

private class SendState(val preset: LabelPreset) {
    val service = PresetSharingService()
    val requestId: String = UUID.randomUUID().toString()
    var snapshot: JsonObject? = null
    var target by mutableStateOf("")
    var frozenTarget by mutableStateOf<String?>(null)
    var status by mutableStateOf("")
    var busy by mutableStateOf(false)
    var sent by mutableStateOf(false)
    var failed by mutableStateOf(false)

    init {
        try {
            snapshot = SharedPresetSnapshot.capture(preset)
        } catch (error: Exception) {
            status = PresetSharingService.errorMessage(error)
            failed = true
        }
    }

    val validTarget get() = USERNAME.matches(target)
    val canSend get() = !SharingAvailability.outdated() && !busy && !sent && snapshot != null && validTarget && service.currentAccount()

    fun send() {
        if (SharingAvailability.outdated() || busy || sent || !validTarget) return
        val captured = snapshot ?: return
        if (!service.currentAccount()) {
            status = "Verify Minecraft in Sharing settings, then reopen this menu."
            failed = true
            return
        }
        val name = frozenTarget ?: target.also { frozenTarget = it }
        busy = true
        failed = false
        status = "Sending preset to $name…"
        service.send(requestId, name, captured.get("name").asString, captured).whenComplete { message, error ->
            Minecraft.getInstance().execute {
                busy = false
                sent = error == null
                failed = error != null
                status = if (error == null) message else PresetSharingService.errorMessage(error)
            }
        }
    }
}

/** The send form: preview, username, status and buttons. [close] dismisses the host dialog or window. */
@Composable
internal fun PresetSendBody(preset: LabelPreset, close: () -> Unit) {
    val state = remember(preset) { SendState(preset) }
    val theme = PolyTheme.current
    val spacing = theme.spacing
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val locked = state.busy || state.sent || state.frozenTarget != null
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(spacing.m)) {
        Column(
            Modifier.fillMaxWidth().cardSurface(hoverGlow = false, border = CardBorder.Solid).padding(spacing.l),
            verticalArrangement = Arrangement.spacedBy(spacing.s),
        ) {
            Text(LabelPresetStore.displayName(preset), maxLines = 1, legacyFormatting = false)
            GameLabelPreview(preset.composition, preset.globals, preset, Modifier.fillMaxWidth().height(units(54)), 120f, detail = true)
        }
        Text("Minecraft username")
        // Classic shows the recipient's face 200 ms after typing stops (at once when already cached), "?" before that.
        val typed = state.frozenTarget ?: state.target
        var faceName by remember { mutableStateOf("") }
        LaunchedEffect(typed, state.validTarget) {
            faceName = ""
            if (!state.validTarget) return@LaunchedEffect
            if (!SharePlayerFace.cached(typed)) delay(200)
            faceName = typed
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.m)) {
            Box(
                Modifier.size(32.dp).cardSurface(hoverGlow = false, border = CardBorder.Solid),
                contentAlignment = Alignment.Center,
            ) {
                if (faceName.isNotEmpty()) SharePlayerFaceImage(faceName, 32.dp)
                else Text("?", color = theme.mutedText)
            }
            TextField(
                state.frozenTarget ?: state.target,
                {
                    state.target = it
                    if (state.snapshot != null) { state.status = ""; state.failed = false }
                },
                Modifier.weight(1f),
                placeholder = "Minecraft username", label = "Minecraft username", maxLength = 16,
                enabled = !locked, focusRequester = focus, onSubmit = { if (state.canSend) state.send() },
            )
        }
        Text(
            when {
                state.target.isEmpty() -> "Their player skin appears here as you type."
                !state.validTarget -> "Use 3–16 letters, numbers or underscores."
                else -> "Skin preview only; check the exact username."
            },
            color = theme.mutedText, style = PolyTheme.typography.small,
        )
        var message = if (SharingAvailability.outdated()) SharingAvailability.detail() + " Your local preset is unchanged." else state.status
        if (message.isEmpty()) message =
            if (!state.service.currentAccount()) "Verify Minecraft in Sharing settings, then reopen this menu."
            else "They receive an invitation to save their own copy. Your preset stays unchanged."
        Text(
            message,
            color = if (SharingAvailability.outdated() || state.failed) theme.error else if (state.sent) theme.success else theme.mutedText,
        )
        Divider()
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(if (state.sent) "Done" else "Cancel", close)
            TextButton(
                if (state.busy) "Sending…" else if (state.sent) "Sent" else if (state.frozenTarget == null) "Send preset" else "Retry send",
                { state.send() }, style = ControlStyle.Primary, enabled = state.canSend,
            )
        }
    }
}

/** The send panel as its own window, at the classic 420x318 modal size. */
internal class OneClientPresetSendWindow(parent: Screen?, private val preset: LabelPreset) :
    OneClientWindowScreen("Send preset", parent, "upload") {
    override fun classicSize(layoutWidth: Int, layoutHeight: Int): Pair<Int, Int> {
        val mc = Minecraft.getInstance()
        val fitted = ModalScaleFit.fit(
            UiScale.menuScaleFactor(mc, com.wwaypoints.WaypointsClient.getConfig()), mc.window.guiScale.toDouble(),
            mc.window.guiScaledWidth, mc.window.guiScaledHeight, 444, 342,
        )
        return classicWindowUnits(420, 318, fitted)
    }

    @Composable
    override fun RowScope.HeaderActions() {}

    @Composable
    override fun ColumnScope.Body() {
        PresetSendBody(preset, ::dismiss)
    }
}
