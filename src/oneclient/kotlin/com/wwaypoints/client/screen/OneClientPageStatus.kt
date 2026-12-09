package com.wwaypoints.client.screen

import net.minecraft.ChatFormatting
import net.minecraft.network.chat.Component

/**
 * Classic Settings' status message for a native page. Native pages scroll, so a line at the end of
 * a section could sit below the fold; it shows as a OneClient notification instead, which is always
 * on screen. A new message replaces the earlier one from the same [topic].
 */
internal class PageStatus(private val topic: String) : SettingsBackupActions.Status {
    override fun show(message: Component, color: ChatFormatting) {
        OneClientNotifications.status("settings-$topic", message.string, color)
    }
}
