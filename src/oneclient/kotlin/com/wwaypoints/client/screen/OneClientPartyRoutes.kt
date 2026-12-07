package com.wwaypoints.client.screen

import com.wwaypoints.client.compat.ClientScreenCompat
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen

// Native routes for the party port. Owned by that port; see OneClientRoutes.
//
// Every classic screen of this port opens as a ScreenPopupHost popup, and Minecraft.setScreen
// receives the host, not the popup. The ScreenPopupHost factory below therefore looks at the
// hosted popup and, for this port's screens only, returns the native window; anything else
// stays classic (null). The native window returns to the screen that was showing when the
// popup opened, which is the popup's visual parent, exactly where classic closeToParent lands.

internal fun registerPartyRoutes() {
    OneClientRoutes.register(PartySyncScreen::class.java) { partyWindow(it) }
    OneClientRoutes.register(SharingInvitationInboxScreen::class.java) { partyWindow(it) }
    OneClientRoutes.register(SharingReceivePolicyScreen::class.java) { partyWindow(it) }
    OneClientRoutes.register(CloudFoldersScreen::class.java) { partyWindow(it) }
    OneClientRoutes.register(SharedFolderLocalNoticeScreen::class.java) { partyWindow(it) }
    OneClientRoutes.register(ClientMessageScreen::class.java) { partyWindow(it) }
    OneClientRoutes.register(ScreenPopupHost::class.java) { host -> partyWindow(ScreenPopupHost.activeContent(host)) }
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
