package com.wwaypoints.client.screen

import com.wwaypoints.WaypointsClient
import com.wwaypoints.client.ConfigStorage
import com.wwaypoints.client.ServerFeaturePolicy
import com.wwaypoints.client.WaypointTemplates
import com.wwaypoints.client.label.preset.LabelPresetStore
import com.wwaypoints.client.sharing.PresetInvitations
import com.wwaypoints.client.sharing.SharingAuthService
import com.wwaypoints.client.sharing.SharingAvailability
import net.minecraft.client.Minecraft

/**
 * Picks up changes the settings pages did not make themselves: keybinds pressed in game, sharing
 * callbacks, other wWaypoints screens and server policy. The pages show plain Java state, so a
 * cheap snapshot of everything they display is compared about once a second, and the pages only
 * recompose when it differs. Every section of the open page shares this one check.
 */
internal object OneClientPageRefresh {
    private const val INTERVAL_MILLIS = 1000L
    private var lastCheck = 0L
    private var last: List<Any?>? = null

    /** Called by each open section's ticker; at most one check runs per interval. */
    fun poll() {
        val now = System.currentTimeMillis()
        if (now - lastCheck < INTERVAL_MILLIS - 50L) return
        lastCheck = now
        val current = try {
            watched()
        } catch (failure: RuntimeException) {
            // A half-initialised service must not stop the pages; show whatever is there.
            null
        }
        if (current == null || current != last) {
            last = current
            OneClientPages.changed()
        }
    }

    /** Everything the settings pages display, in a form that compares by value. */
    private fun watched(): List<Any?> {
        val cfg = WaypointsClient.getConfig()
        val invitations = PresetInvitations.get()
        val pending = invitations.snapshot()
        return listOf(
            cfg?.let(ConfigStorage::toJson),
            SharingAuthService.get().snapshot(),
            SharingAvailability.outdated(),
            ServerFeaturePolicy.allowsMod(),
            cfg?.let(ServerFeaturePolicy::suppressesSignEditor),
            LabelPresetStore.myPresets().map { listOf(it?.id, it?.name, it?.isBuiltIn) },
            LabelPresetStore.defaultPreset()?.id,
            pending.map { it.id() },
            pending.firstOrNull()?.let { invitations.remainingSeconds(it.id()) },
            WaypointTemplates.all().map { it?.name to it?.members?.size },
            Minecraft.getInstance().options.keyMappings.map { it.saveString() },
        )
    }
}
