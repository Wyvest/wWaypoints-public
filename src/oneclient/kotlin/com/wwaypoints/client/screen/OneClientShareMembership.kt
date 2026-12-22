package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.wwaypoints.client.compat.ClientScreenCompat
import com.wwaypoints.client.dev.DeveloperPreviewState
import com.wwaypoints.client.sharing.PartySyncService
import com.wwaypoints.client.sharing.SharingAuthService
import com.wwaypoints.client.sharing.SharingAvailability
import com.wwaypoints.client.sharing.SharingCreditPolicy
import com.wwaypoints.client.sharing.SharingMembershipStatus
import com.wwaypoints.client.sharing.SharingOfferService
import com.wwaypoints.client.sharing.WaypointSharingService
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import net.minecraft.util.Util
import java.net.URI
import java.time.LocalDate

// Native window for the classic MembershipOfferScreen: the contextual Patreon offer (send,
// live folder, party, general). This file ports its state machine line for line — account
// verification, Patreon linking, membership checks, party activation with bounded retries and
// the free party preview; OneClientShareMembershipBody.kt draws it. Owned by the share port.

private val MEMBERSHIP_URI: URI = URI.create("https://www.patreon.com/wSmoothie/membership")
private const val ACTIVATION_RETRY_MS = 5_000L
private const val ACTIVATION_ATTEMPTS = 3

internal class MembershipController(
    private val window: Screen,
    initialOffer: MembershipOffer,
    val creditPreview: Boolean?,
    private val selectionDetail: String,
    private val close: () -> Unit,
) {
    private val auth = SharingAuthService.get()
    private val offers = SharingOfferService.get()
    private val celebration = MembershipCelebrationTrigger(auth.snapshot().paid())
    /** Bumped on every classic rebuild so the body recomposes with the latest snapshots. */
    var version by mutableIntStateOf(0); private set
    var offer: MembershipOffer = initialOffer; private set
    var notice = ""; private set
    var checking = false; private set
    var powering = false; private set
    var renderedAccount: SharingAuthService.Snapshot = displayAccount(); private set
    var renderedPartyPowered = false; private set
    var renderedFreeOffer = false; private set
    var renderedFreeUntil: LocalDate? = null; private set
    var renderedTrial = false; private set
    private var renderedOfferStatus = ""
    private var connectAfterVerification = false
    private var syncRequested = false
    private var offerRequested = false
    private var activatingParty = false
    private var activationRetryAt = 0L
    private var activationAttempts = 0
    private var activationParty = ""

    fun previewing(): Boolean = creditPreview != null || DeveloperPreviewState.membershipPreviewActive()
    fun displayAccount(): SharingAuthService.Snapshot = DeveloperPreviewState.membershipPreview(auth.snapshot())

    private fun currentOffer(): MembershipOffer {
        if (!offer.oneTime()) return offer
        val exhausted = creditPreview ?: (!displayAccount().paid() && SharingCreditPolicy.exhausted())
        return if (exhausted) MembershipOffer.ONE_TIME_EXHAUSTED else MembershipOffer.ONE_TIME
    }

    fun freeOfferVisible(): Boolean = offer == MembershipOffer.PARTY && !displayAccount().paid() && !partyPowered() &&
        (offers.snapshot().partyAvailable() || DeveloperPreviewState.freeUntil() != null)

    fun freePreviewDate(): LocalDate? = if (!freeOfferVisible()) null
    else if (offers.snapshot().partyAvailable()) offers.snapshot().expiresOn() else DeveloperPreviewState.freeUntil()

    fun partyPowered(): Boolean {
        if (DeveloperPreviewState.membershipPreviewActive()) return false
        if (offer != MembershipOffer.PARTY) return false
        val service = PartySyncService.get()
        val party = service.snapshot()
        return party.present() && service.onCurrentNetwork() && !party.localOnly() && party.powered()
    }

    val signedIn get() = renderedAccount.status() == SharingAuthService.Status.SIGNED_IN
    val detailed get() = offer.oneTime() || offer.showsBenefitGrid()

    /** Classic initModal: resolve the offer, snapshot what is shown and start follow-up syncs. */
    fun rebuild() {
        version++
        if (SharingAvailability.outdated()) return
        if (!previewing() && !offerRequested) {
            offerRequested = true
            offers.reload()
        }
        offer = currentOffer()
        renderedFreeUntil = freePreviewDate()
        renderedFreeOffer = freeOfferVisible()
        renderedTrial = MembershipOffer.trialAvailable()
        renderedOfferStatus = offers.statusMessage()
        renderedAccount = displayAccount()
        renderedPartyPowered = partyPowered()
        if (!renderedAccount.paid()) syncRequested = false
        if (!previewing() && signedIn && renderedAccount.paid() && !syncRequested) {
            syncRequested = true
            WaypointSharingService.get().requestSync()
            PartySyncService.get().requestImmediateSync()
            activateLocalPartyIfNeeded()
        }
    }

    fun tick() {
        if (SharingAvailability.blocked()) return
        if (previewing()) {
            if (displayAccount() != renderedAccount) rebuild()
            return
        }
        offers.refresh()
        val account = auth.snapshot()
        if (offer != currentOffer() || account != renderedAccount || renderedPartyPowered != partyPowered() ||
            renderedFreeUntil != freePreviewDate() || renderedFreeOffer != freeOfferVisible() ||
            renderedTrial != MembershipOffer.trialAvailable() || renderedOfferStatus != offers.statusMessage()
        ) rebuild()
        if (connectAfterVerification && account.status() == SharingAuthService.Status.SIGNED_IN) {
            connectAfterVerification = false
            startPatreonLink()
        }
        if (activationRetryAt != 0L && System.currentTimeMillis() >= activationRetryAt) {
            activationRetryAt = 0L
            syncRequested = false
            rebuild()
        }
    }

    val primary: MembershipOffer.Action
        get() = if (creditPreview != null) MembershipOffer.Action.MEMBERSHIP
        else MembershipOffer.action(renderedAccount.paid(), renderedPartyPowered, signedIn)

    val primaryLabel: String
        get() = when (primary) {
            MembershipOffer.Action.CONTINUE -> "Continue"
            MembershipOffer.Action.VERIFY -> "Verify access"
            MembershipOffer.Action.MEMBERSHIP -> offer.action(renderedTrial)
        }

    val primaryEnabled: Boolean
        get() = primary != MembershipOffer.Action.VERIFY || (!checking && !verifying())

    private fun verifying() = renderedAccount.status() == SharingAuthService.Status.CHECKING ||
        renderedAccount.status() == SharingAuthService.Status.STARTING

    fun runPrimary() = when (primary) {
        MembershipOffer.Action.CONTINUE -> continueToParent()
        MembershipOffer.Action.VERIFY -> connectOrRefresh()
        MembershipOffer.Action.MEMBERSHIP -> openMembership()
    }

    val connectLabel: String
        get() = if (renderedPartyPowered) "Party powered" else when (renderedAccount.status()) {
            SharingAuthService.Status.CHECKING, SharingAuthService.Status.STARTING -> "Verifying…"
            SharingAuthService.Status.WAITING -> "Restart connection"
            SharingAuthService.Status.ERROR, SharingAuthService.Status.SIGNED_OUT -> "Already a member? Connect"
            else -> if (checking) "Checking…" else if (renderedAccount.patreonConnected())
                MembershipOffer.connectionLabel(renderedAccount.paid(), true) else "Already a member? Connect"
        }

    val connectEnabled get() = !checking && !renderedPartyPowered && !verifying()

    fun openMembership() {
        if (previewing()) return
        notice = try {
            Util.getPlatform().openUri(MEMBERSHIP_URI)
            if (MembershipOffer.trialAvailable()) "Check trial availability and terms on Patreon, then connect your account here."
            else "Choose a sharing tier, then connect your Patreon account here."
        } catch (ignored: Throwable) {
            "Could not open your browser. Visit patreon.com/wSmoothie/membership, then return here."
        }
        rebuild()
    }

    fun connectOrRefresh() {
        if (previewing()) return
        val account = auth.snapshot()
        if (account.status() == SharingAuthService.Status.WAITING) {
            auth.restartBrowserConnection(::accountChanged)
            return
        }
        if (account.status() != SharingAuthService.Status.SIGNED_IN) {
            connectAfterVerification = !account.patreonConnected()
            auth.retryMinecraftAuthentication(::accountChanged)
        } else if (account.patreonConnected()) checkMembership()
        else startPatreonLink()
    }

    private fun startPatreonLink() {
        celebration.linking()
        auth.startSignIn("", ::accountChanged)
    }

    private fun continueToParent() {
        if (previewing()) { close(); return }
        val account = auth.snapshot()
        val celebrate = celebration.continueWith(account.status() == SharingAuthService.Status.SIGNED_IN, account.paid())
        close()
        if (celebrate) MembershipCelebrationOverlay.start(ClientScreenCompat.screen(Minecraft.getInstance()))
    }

    private fun checkMembership() {
        if (checking) return
        checking = true
        offers.reload()
        notice = "Checking your current membership…"
        val started = auth.refreshMembership {
            onClient {
                checking = false
                val account = auth.snapshot()
                notice = when {
                    account.status() != SharingAuthService.Status.SIGNED_IN -> account.message()
                    account.paid() -> "Membership active. Continue when you're ready."
                    account.patreonConnected() -> SharingMembershipStatus.description(account)
                    else -> "Connect the Patreon account with your membership to this Minecraft account."
                }
                accountChanged()
            }
        }
        if (!started) {
            checking = false
            notice = "An account check is already running. Try again in a moment."
        }
        rebuild()
    }

    private fun accountChanged() = onClient { if (ClientScreenCompat.screen(Minecraft.getInstance()) === window) rebuild() }

    private fun activateLocalPartyIfNeeded() {
        if (SharingAvailability.blocked()) return
        val service = PartySyncService.get()
        val party = service.snapshot()
        if (activatingParty || !party.present() || !party.localOnly() || !service.onCurrentNetwork()) return
        val identity = party.partyId() + "@" + party.owner()
        if (identity != activationParty) {
            activationParty = identity
            activationAttempts = 0
            notice = ""
        }
        activatingParty = true
        activationAttempts++
        offers.activateParty { result -> onClient {
            activatingParty = false
            if (!result.successful()) {
                notice = result.error()
                if (activationAttempts < ACTIVATION_ATTEMPTS) {
                    activationRetryAt = System.currentTimeMillis() + maxOf(ACTIVATION_RETRY_MS, offers.sharingCooldownMillis())
                }
            }
            if (ClientScreenCompat.screen(Minecraft.getInstance()) === window) rebuild()
        } }
    }

    fun powerForFree() {
        if (SharingAvailability.blocked() || previewing() || powering) return
        if (!offers.snapshot().partyAvailable()) {
            notice = "Developer preview only. No free access or party syncing was enabled."
            rebuild()
            return
        }
        powering = true
        offers.powerParty { result -> onClient {
            powering = false
            notice = if (result.successful()) "Party powered for free. Each new party needs its own activation." else result.error()
            if (ClientScreenCompat.screen(Minecraft.getInstance()) === window) rebuild()
        } }
        rebuild()
    }

    /** The status line, with the classic precedence of preview, account, party and notice text. */
    fun statusText(): String {
        if (creditPreview != null) return "Preview only — no credits spent or membership changed."
        val account = displayAccount()
        if (DeveloperPreviewState.membershipPreviewActive()) {
            return "Preview only. " + if (account.patreonConnected()) SharingMembershipStatus.description(account)
            else "Free account; no Patreon membership connected."
        }
        if (account.message().startsWith("Browser check ended.")) return account.message()
        var status = if (notice.isBlank()) { if (offer == MembershipOffer.PARTY) offers.statusMessage() else selectionDetail } else notice
        if (account.status() != SharingAuthService.Status.SIGNED_IN) status = account.message()
        else if (partyPowered()) status = "Your party is powered. Everyone can join free."
        else if (account.paid()) {
            val activating = offer == MembershipOffer.PARTY && PartyMembershipPrompt.visible()
            status = if (activating && notice.isNotBlank()) notice
            else if (activating) "Membership active. Activating party sync…"
            else "Membership active. " + when {
                offer == MembershipOffer.PARTY -> "Return to your party."
                offer.showsBenefitGrid() -> "Your benefits are ready."
                else -> "Continue, then send when you're ready."
            }
        }
        if (notice.isBlank() && account.status() == SharingAuthService.Status.SIGNED_IN && !partyPowered() &&
            account.patreonConnected() && !account.paid()
        ) status = SharingMembershipStatus.description(account)
        return status
    }

    /** Whether the status shows a ready (accent) state. */
    val ready get() = creditPreview == null && signedIn && (renderedAccount.paid() || renderedPartyPowered)

    /** Classic measured popup height (MembershipOfferLayout) on the classic font. */
    fun classicHeight(): Int {
        val font = Minecraft.getInstance().font
        val width = MembershipOfferLayout.WIDTH - MembershipOfferLayout.PADDING * 2
        val status = statusText()
        val statusLines = if (status.isBlank()) 0 else font.split(Component.literal(status), width).size
        val preview = if (!freeOfferVisible()) 0 else DeveloperFreePreviewButton.height(font, width, freePreviewDate())
        return MembershipOfferLayout.measure(offer, font.lineHeight,
            { text, w -> font.split(Component.literal(text), w).size }, statusLines, preview).height()
    }
}

/** The membership offer window, at the classic 400-wide measured size. */
internal class OneClientMembershipWindow(parent: Screen?, classic: MembershipOfferScreen) :
    OneClientWindowScreen("wWaypoints / Patreon", parent) {
    val controller = MembershipController(this, classic.offer(), classic.creditPreview(), classic.selectionDetail(), ::dismiss)

    override val showHeader: Boolean get() = false

    override fun classicSize(layoutWidth: Int, layoutHeight: Int): Pair<Int, Int> {
        controller.version
        val blocked = SharingAvailability.outdated()
        val measured = if (blocked) 0 else controller.classicHeight()
        val canvas = ShareModalCanvas(MembershipOfferLayout.WIDTH + 24, if (blocked) 280 else measured + 24)
        val width = canvas.panelWidth(MembershipOfferLayout.WIDTH)
        val height = if (blocked) canvas.blockedHeight(width, BLOCKED) else measured
        return canvas.units(width, height)
    }

    override fun added() {
        super.added()
        controller.rebuild()
    }

    override fun tick() {
        super.tick()
        controller.tick()
    }

    @Composable
    override fun ColumnScope.Body() {
        if (SharingAvailability.outdated()) {
            ShareHeader("wWaypoints / Patreon", null, null)
            SharingBlockedBody(null, BLOCKED, ::dismiss)
            return
        }
        MembershipBody(controller, ::dismiss)
    }

    companion object {
        const val BLOCKED = "Membership cannot restore sharing access for a blocked version."
    }
}
