package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.wwaypoints.client.sharing.ClientMessage
import com.wwaypoints.client.sharing.ClientMessageService
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.Style
import org.lwjgl.glfw.GLFW
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.design.ui.theme.PolyThemeData
import java.util.Optional
import kotlin.math.max

// Native informational popups: "Shared folder is now local" (classic SharedFolderLocalNoticeScreen)
// and operator messages (classic ClientMessageScreen).

/** Classic `SharedFolderLocalNoticeScreen`: reason, paragraphs, Keep local and (owners) Sharing access. */
internal class OneClientPartyLocalNoticeWindow(
    previousScreen: Screen?,
    private val notice: SharedFolderLocalNotice,
    private val openAccess: Runnable?,
) : OneClientPartyWindow(notice.title(), previousScreen) {

    private fun contentHeight(textWidth: Int): Int {
        val font = Minecraft.getInstance().font
        var height = 36
        for (paragraph in notice.paragraphs()) {
            height += font.split(Component.literal(paragraph), max(1, textWidth)).size * (font.lineHeight + 3) + 10
        }
        return height
    }

    override fun classicSize(layoutWidth: Int, layoutHeight: Int): Pair<Int, Int> {
        val frame = partyModalFrame(494, 44 + contentHeight(434) + 46 + 24)
        val w = frame.panelWidth(470)
        return frame.units(w, 44 + contentHeight(w - 36) + 46)
    }

    @Composable
    override fun ColumnScope.Body() {
        val theme = PolyTheme.current
        val spacing = theme.spacing
        Column(Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.m)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.m)) {
                Icon("folder", null, Modifier.size(16.dp), tint = theme.mutedText)
                Text(notice.reasonTitle(), color = theme.textColor, legacyFormatting = false)
            }
            for (paragraph in notice.paragraphs()) Text(paragraph, color = theme.mutedText, legacyFormatting = false)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (notice.showAccessAction() && openAccess != null) TextButton("Sharing access", { openAccess.run() })
            Box(Modifier.weight(1f))
            TextButton("Keep local", ::close)
        }
    }
}

private val UPDATE_TITLE = "wWaypoints update available"
private val UPDATE_BODY = "A newer version of wWaypoints is available. Download the update from Modrinth, " +
    "then restart Minecraft to use it."

/**
 * Classic `ClientMessageScreen`: a scrolling Markdown body and Acknowledge (plus Get update for an
 * update notice). Only Acknowledge and Enter (unless Get update has focus) acknowledge; Escape or being replaced defers the
 * message so it returns later, exactly as classic.
 */
internal class OneClientPartyMessageWindow(
    previousScreen: Screen?,
    private val message: ClientMessage,
    private val onDismissed: Runnable?,
) : OneClientPartyWindow(messageTitle(message), previousScreen) {
    private var acknowledged = false
    private var updateFocused = false

    override fun classicSize(layoutWidth: Int, layoutHeight: Int): Pair<Int, Int> {
        val frame = partyModalFrame()
        return frame.units(frame.panelWidth(360), frame.panelHeight(200, 150))
    }

    private fun acknowledge() {
        if (acknowledged) return
        acknowledged = true
        ClientMessageService.get().acknowledge(message)
        onDismissed?.run()
        close()
    }

    override fun handleKeyPressed(key: Int, modifiers: Int): Boolean {
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            if (updateFocused) SharingUnavailableUi.openUpdate() else acknowledge()
            return true
        }
        return super.handleKeyPressed(key, modifiers)
    }

    override fun removed() {
        super.removed()
        if (!acknowledged) ClientMessageService.get().defer(message)
        onDismissed?.run()
    }

    @Composable
    override fun ColumnScope.Body() {
        val theme = PolyTheme.current
        val spacing = theme.spacing
        val body = remember(message, theme) {
            if (message.kind() == ClientMessage.Kind.UPDATE) AnnotatedString(UPDATE_BODY)
            else annotated(MessageMarkdown.render(message.body()), theme)
        }
        ScrollContainer(rememberScrollState(), Modifier.fillMaxWidth().weight(1f)) {
            Text(body, Modifier.fillMaxWidth(), color = theme.mutedText)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.m), verticalAlignment = Alignment.CenterVertically) {
            if (message.kind() == ClientMessage.Kind.UPDATE) TextButton("Get update", { SharingUnavailableUi.openUpdate() },
                Modifier.onFocusChanged { updateFocused = it.isFocused })
            Box(Modifier.weight(1f))
            TextButton("Acknowledge", ::acknowledge, style = ControlStyle.Primary)
        }
    }
}

private fun messageTitle(message: ClientMessage): String =
    if (message.kind() == ClientMessage.Kind.UPDATE) UPDATE_TITLE else MessageMarkdown.render(message.title()).string

/**
 * The classic Markdown component as themed text: bold, italic, underline and strikethrough are
 * kept; the classic theme colours MessageMarkdown uses (text, muted, code) map to the OneClient theme.
 */
private fun annotated(component: Component, theme: PolyThemeData): AnnotatedString = buildAnnotatedString {
    val text = UiTheme.TEXT and 0xFFFFFF
    val muted = UiTheme.TEXT_MUTED and 0xFFFFFF
    val subtle = UiTheme.TEXT_SUBTLE and 0xFFFFFF
    val add = { style: Style, content: String ->
        val rgb = style.color?.value
        val color = when (rgb) {
            null -> Color.Unspecified
            text -> theme.textColor
            muted -> theme.mutedText
            subtle -> theme.textColorSecondary
            else -> Color(0xFF000000.toInt() or rgb)
        }
        val decorations = listOfNotNull(
            TextDecoration.Underline.takeIf { style.isUnderlined },
            TextDecoration.LineThrough.takeIf { style.isStrikethrough },
        )
        pushStyle(
            SpanStyle(
                color = color,
                fontWeight = if (style.isBold) FontWeight.Bold else null,
                fontStyle = if (style.isItalic) FontStyle.Italic else null,
                textDecoration = if (decorations.isEmpty()) null else TextDecoration.combine(decorations),
            ),
        )
        append(content)
        pop()
    }
    //? if >=26.4 {
    /*component.visitWithoutResult({ style, content -> add(style, content); Optional.empty() }, Style.EMPTY)
    *///?} else {
    component.visit<Unit>({ style, content -> add(style, content); Optional.empty() }, Style.EMPTY)
    //?}
}
