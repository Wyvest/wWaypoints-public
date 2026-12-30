package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.wwaypoints.client.hoplite.HoplitePartyIntegration
import com.wwaypoints.client.sharing.PartySyncService
import com.wwaypoints.client.sharing.PartyWarpService
import com.wwaypoints.client.sharing.SharingAuthService
import com.wwaypoints.client.sharing.SharingAvailability
import com.wwaypoints.client.sharing.WaypointSharingService
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import kotlin.math.max
import kotlin.math.min

// Native "Manage Party Folder" window (classic PartySyncScreen): Hoplite party roster with
// inline invite, available-player suggestions, member removal / invite cancel / transfer,
// party warp, the membership power offer and Disband/Leave. Every action goes through the
// same PartySyncService / WaypointSharingService / PartyWarpService calls as classic.

internal const val PARTY_BLOCKED = "You cannot join or manage Party Folders while sharing is disabled."
private val PARTY_USERNAME = Regex("[A-Za-z0-9_]{3,16}")

internal class OneClientPartySyncWindow(previousScreen: Screen?) :
    OneClientPartyWindow("Manage Party Folder", previousScreen, "folder") {
    private val party = PartySyncService.get()
    private val sharing = WaypointSharingService.get()
    private val auth = SharingAuthService.get()
    private val recipientRefresh = ShareRecipientRefresh()

    var displayedParty by mutableStateOf(party.snapshot()); private set
    var onNetwork by mutableStateOf(party.onCurrentNetwork()); private set
    var account by mutableStateOf(auth.snapshot()); private set
    var people by mutableStateOf(people(displayedParty)); private set
    var membershipVisible by mutableStateOf(PartyMembershipPrompt.visible()); private set
    var membershipAction by mutableStateOf(PartyMembershipPrompt.actionLabel()); private set
    var uiRevision by mutableLongStateOf(HoplitePartyIntegration.partyUiRevision()); private set
    var managesLinked by mutableStateOf(HoplitePartyIntegration.managesLinkedParty()); private set
    var canInviteLinked by mutableStateOf(HoplitePartyIntegration.canInviteLinkedParty()); private set
    var loading by mutableStateOf(false); private set
    var discovering by mutableStateOf(false); private set
    var playersLoaded = false; private set
    var playerLoadFailed by mutableStateOf(false); private set
    var availableExpanded by mutableStateOf(false); private set
    var notice by mutableStateOf(""); internal set
    var inviteValue by mutableStateOf("")
    var available by mutableStateOf<List<String>>(emptyList()); private set
    var warpReason by mutableStateOf(""); private set
    var confirm by mutableStateOf<PartyConfirm?>(null)
    private var discoveredPlayers: List<String> = emptyList()
    private var warpPending = false

    init { updateWarp() }

    val signedIn: Boolean get() = account.status() == SharingAuthService.Status.SIGNED_IN
    val manages: Boolean get() = displayedParty.present() && onNetwork

    // ---- sizing (classic initModal / resizeManagePanel / resizeCreatePanel) ----------------

    private fun manageWidth(frame: PartyModalFrame): Int = min(620, max(220, frame.width - 24))

    /** Classic `width < 450` (manage content width in layout units): the invite field stacks under its heading. */
    val compact: Boolean get() = manageWidth(frame()) - 28 < 450

    /** Classic modal scale: minimum layout 344 wide, tall enough for the offer and suggestions. */
    private fun frame(): PartyModalFrame = partyModalFrame(
        344,
        SharingUnavailableUi.minimumHeight((if (membershipVisible) 538 else 414) + availableHeight()),
    )

    private fun availableHeight(): Int = if (availableExpanded) availablePreferredHeight() + 4 else 0

    private fun availablePreferredHeight(): Int = 18 + min(2, max(1, available.size)) * 38 - 4

    override fun classicSize(layoutWidth: Int, layoutHeight: Int): Pair<Int, Int> {
        val availableHeight = availableHeight()
        val frame = frame()
        if (blocked) {
            val w = frame.panelWidth(500)
            return frame.units(w, frame.blockedPanelHeight(w, 10, PARTY_BLOCKED))
        }
        if (!manages) return frame.units(min(500, max(320, frame.width - 24)), min(440, max(300, frame.height - 24)))
        val w = manageWidth(frame)
        val font = Minecraft.getInstance().font
        val membershipOffset = if (membershipVisible) PartyMembershipPrompt.height(font, w - 28) + 10 else 0
        val desired = 390 + min(3, people.size) * 54 + membershipOffset + availableHeight
        val minimum = (if (membershipVisible) 514 else 390) + availableHeight
        return frame.units(w, min(620, max(minimum, min(frame.height - 24, desired))))
    }

    // ---- state (classic tick / refresh) ------------------------------------------------------

    private fun people(current: PartySyncService.Info): List<PartyPeopleRoster.Person> =
        PartyPeopleRoster.people(current, HoplitePartyIntegration.partyMembers(), sharing.invitations(), System.currentTimeMillis())
            .filter { !HoplitePartyIntegration.partyMemberDeparted(it.username()) }

    override fun onTick() {
        account = auth.snapshot()
        managesLinked = HoplitePartyIntegration.managesLinkedParty()
        canInviteLinked = HoplitePartyIntegration.canInviteLinkedParty()
        if (SharingAvailability.outdated()) return
        recipientRefresh.tick(this, signedIn && availableExpanded && canInvite(), loading || discovering) {
            discovering = true
            ShareRecipientDiscovery.load(sharing, ShareRecipientDiscovery.Scope.PARTY, false, ::finishPlayerLoad)
        }
        updateWarp()
        if (!loading) refreshFromServices()
        if (manages && signedIn && availableExpanded && !playersLoaded && !discovering && !loading) loadPlayers()
    }

    private fun refreshFromServices() {
        displayedParty = party.snapshot()
        onNetwork = party.onCurrentNetwork()
        membershipVisible = PartyMembershipPrompt.visible()
        membershipAction = PartyMembershipPrompt.actionLabel()
        people = people(displayedParty)
        uiRevision = HoplitePartyIntegration.partyUiRevision()
        refreshAvailable()
    }

    fun canInvite(): Boolean = if (managesLinked) canInviteLinked else displayedParty.owned()

    val canSubmitInvite: Boolean get() = !loading && canInvite() && PARTY_USERNAME.matches(inviteValue.trim())

    private fun refreshAvailable() {
        val members = displayedParty.members()
        val unique = LinkedHashMap<String, String>()
        for (name in discoveredPlayers) {
            if (name.isBlank()) continue
            if (members.any { it.equals(name, ignoreCase = true) }) continue
            if (people.any { it.username().equals(name, ignoreCase = true) }) continue
            unique.putIfAbsent(name.lowercase(), name.trim())
        }
        available = unique.values.sortedWith(String.CASE_INSENSITIVE_ORDER)
    }

    // ---- actions -------------------------------------------------------------------------------

    fun toggleAvailable() {
        if (loading) return
        availableExpanded = !availableExpanded
        if (availableExpanded && !playersLoaded && !discovering) loadPlayers()
    }

    fun inviteTyped() = invite(inviteValue.trim())

    fun invite(username: String) {
        if (SharingAvailability.outdated()) return
        if (loading || !canInvite() || !PARTY_USERNAME.matches(username.trim())) return
        val target = username.trim()
        loading = true
        notice = "Inviting $target…"
        party.invite(target) { result ->
            partyOnClient {
                loading = false
                notice = if (result.successful()) result.value() else result.error()
                if (result.successful()) {
                    discoveredPlayers = discoveredPlayers.filterNot { it.equals(target, ignoreCase = true) }
                    if (inviteValue.trim().equals(target, ignoreCase = true)) inviteValue = ""
                    sharing.requestSync()
                }
                refreshFromServices()
            }
        }
    }

    /** Asks before acting on a member, with the classic window's words and checks. */
    fun confirmMember(action: PartyMemberAction, person: PartyPeopleRoster.Person) {
        val asked = displayedParty
        confirm = PartyConfirm(action.title(person.username()), action.message, action.label, "Back") {
            if (!loading && !SharingAvailability.blocked() && PartyMemberAction.stillApplies(asked, party.snapshot())) when (action) {
                PartyMemberAction.TRANSFER -> transfer(person.username())
                PartyMemberAction.REMOVE -> remove(person.username())
                PartyMemberAction.CANCEL_INVITE -> cancelInvite(person)
            }
        }
    }

    private fun cancelInvite(person: PartyPeopleRoster.Person) {
        val invitation = person.invitation()
        if (loading || invitation == null) return
        loading = true
        sharing.cancelInvitation(invitation) { result ->
            partyOnClient {
                loading = false
                notice = if (result.successful()) result.value() else result.error()
                if (result.successful()) sharing.requestSync()
                refreshFromServices()
                if (result.successful()) people = people.filterNot { it.username().equals(person.username(), ignoreCase = true) }
            }
        }
    }

    private fun remove(username: String) = memberAction { party.removeMember(username, it) }

    private fun transfer(username: String) = memberAction { party.transferOwnership(username, it) }

    private fun memberAction(call: (java.util.function.Consumer<WaypointSharingService.Result<String>>) -> Unit) {
        if (loading) return
        loading = true
        call(java.util.function.Consumer { result ->
            partyOnClient {
                loading = false
                notice = if (result.successful()) result.value() else result.error()
                refreshFromServices()
            }
        })
    }

    fun confirmExit() {
        val disband = party.snapshot().owned()
        val managed = HoplitePartyIntegration.managesLinkedParty()
        confirm = PartyConfirm(
            if (disband) "Disband Party?" else "Leave Party?",
            if (disband) {
                if (managed) "The Hoplite party and Party Folder will both be disbanded."
                else "The party roster and all transient party waypoints will be deleted. Members will be notified."
            } else "You will lose the transient party folder immediately.",
            if (disband) "Disband Party" else "Leave Party", "Cancel",
        ) {
            loading = true
            val done = java.util.function.Consumer<WaypointSharingService.Result<String>> { result ->
                partyOnClient {
                    loading = false
                    notice = if (result.successful()) result.value() else result.error()
                    if (result.successful() && ScreenPopupHost.isActive(this)) close() else refreshFromServices()
                }
            }
            if (disband) party.disband(done) else party.leave(done)
        }
    }

    fun openMembershipOffer() {
        if (!SharingAvailability.blocked()) MembershipOfferScreen.openParty(this)
    }

    // ---- warp (classic PartyWarpAction) ---------------------------------------------------------

    private fun updateWarp() {
        warpReason = when {
            SharingAvailability.blocked() -> SharingAvailability.hint()
            warpPending -> "Requesting party warp…"
            else -> PartyWarpService.get().disabledReason()
        }
    }

    fun requestWarp() {
        updateWarp()
        if (warpReason.isNotEmpty()) return
        warpPending = true
        updateWarp()
        PartyWarpService.get().request { result ->
            partyOnClient {
                warpPending = false
                notice = if (result.successful()) result.value() else result.error()
                updateWarp()
            }
        }
    }

    // ---- player discovery (classic loadPlayers / finishPlayerLoad) -----------------------------

    val discoveringVisible: Boolean get() = discovering && !recipientRefresh.background()

    private fun loadPlayers() {
        recipientRefresh.started()
        discovering = true
        playerLoadFailed = false
        ShareRecipientDiscovery.load(sharing, ShareRecipientDiscovery.Scope.PARTY, false, ::finishPlayerLoad)
    }

    private fun finishPlayerLoad(result: WaypointSharingService.Result<List<WaypointSharingService.Player>>) {
        partyOnClient {
            recipientRefresh.finished(result)
            discovering = false
            if (ShareRecipientDiscovery.superseded(result)) return@partyOnClient
            playersLoaded = true
            playerLoadFailed = !result.successful()
            if (result.successful()) {
                discoveredPlayers = result.value().map { it.username() }
                SharePlayerFace.preload(discoveredPlayers)
                refreshAvailable()
            }
        }
    }

    @Composable
    override fun ColumnScope.Body() {
        PartySyncBody(this@OneClientPartySyncWindow)
    }
}
