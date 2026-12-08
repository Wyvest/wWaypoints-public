package com.wwaypoints.client.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.wwaypoints.client.dev.DeveloperPreviewState
import com.wwaypoints.client.sharing.SharingAuthService
import com.wwaypoints.client.sharing.SharingAvailability
import com.wwaypoints.client.sharing.SharingMembershipStatus
import com.wwaypoints.client.sharing.SharingOfferService
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.TextButton

// The Sharing tab's Account section: classic SettingsSharingPage's account header for linked
// members, and its membership card (benefits, join, then connect) for everyone else.

/** Classic `SnapshotObserver.checkoutOpened`: Join on Patreon was clicked this session. */
private var checkoutOpened by mutableStateOf(false)

@Composable
internal fun SectionScope.SharingAccount() {
    val service = SharingAuthService.get()
    val refresh = { OneClientPages.changed() }
    LaunchedEffect(Unit) {
        // Classic checks the account every time its Sharing page is built.
        service.ensureValidated(refresh)
    }
    val state = live { DeveloperPreviewState.membershipPreview(service.snapshot()) }
    LaunchedEffect(state.status()) {
        if (state.status() == SharingAuthService.Status.SIGNED_IN && !DeveloperPreviewState.membershipPreviewActive()) {
            SharingOfferService.get().refresh()
        }
    }
    if (live { SharingAvailability.outdated() }) {
        Row(SharingAvailability.title(), SharingAvailability.detail() + " " + SharingUnavailableUi.LOCAL_FEATURES) {
            if (SharingAvailability.updateAvailable()) TextButton("Get update", { SharingUnavailableUi.openUpdate() })
        }
        return
    }
    if (state.patreonConnected()) AccountHeader(state) else MembershipCard(state)
}

/** Classic SettingsSharingAccountHeader: who is signed in, whether sharing is active, plan and sign out. */
@Composable
private fun SectionScope.AccountHeader(state: SharingAuthService.Snapshot) {
    val username = state.minecraftUsername().ifBlank { Minecraft.getInstance().user.name }
    val checking = state.status() == SharingAuthService.Status.CHECKING || state.status() == SharingAuthService.Status.STARTING
    val status = if (checking) "Checking membership..." else if (state.paid()) "Sharing active" else "Sharing plan inactive"
    val tier = state.membershipTier().ifBlank { "Patreon connected" }
    val feedback = if (state.status() == SharingAuthService.Status.SIGNED_IN) "" else state.message().orEmpty()
    Row(username, listOf(status, tier, feedback).filter { it.isNotBlank() }.joinToString(" · ")) {
        TextButton(if (state.paid()) "Manage plan" else "View plans", { SettingsSharingMembershipCard.openPlans() })
        TextButton(
            "Sign out", ::signOut, style = ControlStyle.Danger,
            enabled = !DeveloperPreviewState.membershipPreviewActive() && state.status() == SharingAuthService.Status.SIGNED_IN,
        )
    }
}

/** Classic SettingsSharingMembershipCard: what membership adds, joining, then connecting it here. */
@Composable
private fun SectionScope.MembershipCard(state: SharingAuthService.Snapshot) {
    Row("Your waypoints, shared.", "Send waypoints directly to friends. Share live on Hoplite or SMPs. Synced while you're offline.") {
        Muted("${PartyMembershipBenefits.PRICE} / month")
        TextButton("Join on Patreon", { if (SettingsSharingMembershipCard.openPlans()) checkoutOpened = true }, style = ControlStyle.Primary)
    }
    val linked = state.patreonConnected()
    val heading = if (checkoutOpened) "Finished on Patreon?" else if (linked) "Already connected" else "Already a member?"
    val status = when {
        checkoutOpened -> "Connect to verify your membership."
        state.status() != SharingAuthService.Status.SIGNED_IN -> state.message().orEmpty()
        linked -> SharingMembershipStatus.description(state)
        else -> "Minecraft: ${state.minecraftUsername()}"
    }
    val action = when {
        SettingsSharingPage.membershipPending(state) ->
            if (state.status() == SharingAuthService.Status.WAITING) "Restart sign-in" else "Opening browser..."
        linked -> "Refresh membership"
        checkoutOpened -> "Activate membership"
        else -> "Sign in with Patreon"
    }
    val busy = state.status() == SharingAuthService.Status.STARTING || state.status() == SharingAuthService.Status.CHECKING
    Row(heading, status.ifBlank { null }) {
        TextButton(action, ::connect, enabled = !busy)
    }
}

/** Classic SettingsSharingPage.connect. */
private fun connect() {
    if (SharingAvailability.outdated() || DeveloperPreviewState.membershipPreviewActive()) return
    val service = SharingAuthService.get()
    val refresh = { OneClientPages.changed() }
    val snapshot = service.snapshot()
    when (snapshot.status()) {
        SharingAuthService.Status.WAITING -> service.restartBrowserConnection(refresh)
        SharingAuthService.Status.SIGNED_IN ->
            if (snapshot.patreonConnected()) service.refreshMembership(refresh) else service.startSignIn("", refresh)
        else -> service.retryMinecraftAuthentication {
            refresh()
            val now = service.snapshot()
            if (now.status() == SharingAuthService.Status.SIGNED_IN && !now.patreonConnected()) service.startSignIn("", refresh)
        }
    }
}

/** Classic SettingsSharingPage.signOut, with its confirmation text. */
private fun signOut() {
    val service = SharingAuthService.get()
    val token = service.sessionToken()
    val username = service.snapshot().minecraftUsername()
    openPopup {
        StyledConfirmPopupScreen(
            it, Component.literal("Sign out of Patreon?"),
            Component.literal(
                "Sign out of Patreon for $username? This disconnects your membership from this Minecraft account and signs out browser sessions. Your Patreon subscription is unchanged.",
            ),
            { confirmed -> if (confirmed && token == service.sessionToken()) service.unlinkPatreon { OneClientPages.changed() } },
            Component.literal("Sign out"), Component.literal("Cancel"),
        )
    }
}
