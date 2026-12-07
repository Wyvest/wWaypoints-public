package com.wwaypoints.client.screen

import com.wwaypoints.client.compat.ClientScreenCompat
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen

// Native routes for the share port. Owned by that port; see OneClientRoutes.
//
// Classic opens these screens as ScreenPopupHost popups over the screen that is showing, so the
// native window's parent is the screen visible when it opens; closing returns there, exactly
// like the classic closeToParent (which resolves the hidden list screen to the visible window).

internal fun registerShareRoutes() {
    OneClientRoutes.register(WaypointShareScreen::class.java) { classic -> OneClientShareWindow(visibleScreen(), classic) }
    OneClientRoutes.register(CreditSendConfirmScreen::class.java) { classic -> OneClientCreditConfirmWindow(visibleScreen(), classic) }
    OneClientRoutes.register(FolderInviteScreen::class.java) { classic -> OneClientFolderInviteWindow(visibleScreen(), classic) }
    OneClientRoutes.register(MembershipOfferScreen::class.java) { classic -> OneClientMembershipWindow(visibleScreen(), classic) }
}

private fun visibleScreen(): Screen? = ClientScreenCompat.screen(Minecraft.getInstance())
