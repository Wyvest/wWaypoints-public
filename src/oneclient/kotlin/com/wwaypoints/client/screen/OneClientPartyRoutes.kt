package com.wwaypoints.client.screen

import com.wwaypoints.client.compat.ClientScreenCompat
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen

// Native routes for the party port. Owned by that port; see OneClientRoutes.
//
// Classic popups reach these routes through ScreenPopupHost.open (see OneClientRoutes).

internal fun registerPartyRoutes() {
    OneClientRoutes.register(PartySyncScreen::class.java) { partyWindow(it) }
    OneClientRoutes.register(SharingInvitationInboxScreen::class.java) { partyWindow(it) }
    OneClientRoutes.register(SharingReceivePolicyScreen::class.java) { partyWindow(it) }
    OneClientRoutes.register(CloudFoldersScreen::class.java) { partyWindow(it) }
    OneClientRoutes.register(SharedFolderLocalNoticeScreen::class.java) { partyWindow(it) }
    OneClientRoutes.register(ClientMessageScreen::class.java) { partyWindow(it) }
}

/** The native window for one of this port's classic popups, or null to keep the classic screen. */
internal fun partyWindow(classic: Screen?): Screen? {
    // The screen still showing while setScreen runs: the popup's visual parent.
    val previous = ClientScreenCompat.screen(Minecraft.getInstance())
    return when (classic) {
        is PartySyncScreen -> OneClientPartySyncWindow(previous)
        is SharingInvitationInboxScreen -> OneClientPartyInboxWindow(previous, classic.dimensionKey())
        is SharingReceivePolicyScreen -> OneClientPartyReceivePolicyWindow(previous)
        is CloudFoldersScreen -> OneClientPartyCloudFoldersWindow(previous)
        is SharedFolderLocalNoticeScreen -> OneClientPartyLocalNoticeWindow(previous, classic.notice(), classic.openAccess())
        is ClientMessageScreen -> classic.message()?.let { OneClientPartyMessageWindow(previous, it, classic.onDismissed()) }
        else -> null
    }
}
