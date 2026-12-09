package com.wwaypoints.client.screen

import com.wwaypoints.client.NotificationPreferences
import net.minecraft.ChatFormatting
import org.polyfrost.oneconfig.api.notifications.v1.Notification
import org.polyfrost.oneconfig.api.notifications.v1.NotificationType
import org.polyfrost.oneconfig.api.notifications.v1.Notifications
import java.util.concurrent.ConcurrentHashMap

/**
 * Sends wWaypoints notices through OneClient's notification popups while Match OneClient is on,
 * so they use the active OneClient theme. A notice replaces the earlier one with the same topic,
 * like the classic stack does.
 */
internal object OneClientNotifications : UiToast.NativeSink {
    private val shown = ConcurrentHashMap<String, Notification>()

    fun register() = UiToast.installNativeSink(this)

    override fun show(topic: String, toast: UiToast) {
        val notification = Notifications.send(
            title = toast.title().ifBlank { "wWaypoints" },
            message = toast.text(),
            type = type(toast.level()),
            iconName = iconName(toast.icon()),
            durationMillis = toast.lifetimeMs(),
        )
        shown.put(topic, notification)?.let(Notifications::dismiss)
    }

    /** A settings page's status message: green succeeded, red failed, anything else is progress. */
    fun status(topic: String, message: String, color: ChatFormatting) {
        if (message.isBlank()) return
        val notification = Notifications.send(
            title = "wWaypoints",
            message = message,
            type = when (color) {
                ChatFormatting.GREEN -> NotificationType.SUCCESS
                ChatFormatting.RED -> NotificationType.ERROR
                else -> NotificationType.INFO
            },
            durationMillis = NotificationPreferences.current().durationMillis(),
        )
        shown.put(topic, notification)?.let(Notifications::dismiss)
    }

    override fun clear(topic: String) {
        shown.remove(topic)?.let(Notifications::dismiss)
    }

    override fun clearAll() {
        shown.keys.toList().forEach(::clear)
    }

    private fun type(level: UiToast.Level): NotificationType = when (level) {
        UiToast.Level.GOOD -> NotificationType.SUCCESS
        UiToast.Level.WARN -> NotificationType.WARNING
        UiToast.Level.BAD -> NotificationType.ERROR
    }

    // Plain OneConfig icon names, so the Minecraft themes swap in their pixel versions.
    private fun iconName(icon: UiToast.Icon): String? = when (icon) {
        UiToast.Icon.INFO -> "info"
        UiToast.Icon.INVITATION -> "bell"
        UiToast.Icon.WAYPOINT -> null
        UiToast.Icon.FOLDER -> "folder"
        UiToast.Icon.RESTRICTION -> "lock"
        UiToast.Icon.PARTY -> "group"
        UiToast.Icon.CONNECTION -> "cloud"
    }
}
