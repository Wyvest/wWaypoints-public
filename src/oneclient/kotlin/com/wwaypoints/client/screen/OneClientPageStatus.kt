package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.theme.PolyTheme

/** A status line that clears itself after four seconds, like classic Settings' status message. */
internal class PageStatus : SettingsBackupActions.Status {
    var text by mutableStateOf("")
    var color by mutableStateOf(ChatFormatting.GRAY)
        private set
    var serial by mutableIntStateOf(0)
        private set

    override fun show(message: Component, color: ChatFormatting) {
        text = message.string
        this.color = color
        serial++
        // Reports arrive from game code (file dialogs, the reset), outside any Compose snapshot.
        Snapshot.sendApplyNotifications()
    }
}

@Composable
internal fun SectionScope.StatusRow(status: PageStatus) {
    LaunchedEffect(status.serial) {
        delay(STATUS_MILLIS)
        status.text = ""
    }
    if (status.text.isEmpty()) return
    val theme = PolyTheme.current
    val color = when (status.color) {
        ChatFormatting.GREEN -> theme.success
        ChatFormatting.RED -> theme.error
        else -> theme.mutedText
    }
    Text(status.text, Modifier.padding(horizontal = theme.spacing.l, vertical = theme.spacing.s), color = color, legacyFormatting = false)
}

private const val STATUS_MILLIS = 4000L

