package com.wwaypoints.client.screen

import com.wwaypoints.client.compat.ClientScreenCompat
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.wwaypoints.client.Waypoint
import com.wwaypoints.client.WaypointSharingCodec
import com.wwaypoints.client.sharing.SharedFolderDraftService
import com.wwaypoints.client.sharing.SharingAuthService
import com.wwaypoints.client.sharing.SharingAvailability
import com.wwaypoints.client.sharing.SharingCreditPolicy
import com.wwaypoints.client.sharing.SharingCreditService
import com.wwaypoints.client.sharing.SharingOfferService
import com.wwaypoints.client.sharing.WaypointSharingService
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import java.util.Locale

// State and actions of the native share window: a line-for-line port of the classic
// WaypointShareScreen logic. Every network action goes through the same Java services, with the
// same validation, availability gating and status texts.

internal enum class ShareMode { HOME, ONE_TIME, CREATE_FOLDER, INVITE, MANAGE }

private val INVITE_NAME = Regex("[A-Za-z0-9_]{3,16}")

internal class ShareController(
    private val window: Screen,
    /** The classic popup's parent (the list screen behind the Waypoints window), for list refreshes. */
    private val classicParent: Screen?,
    selection: List<Waypoint>,
    private val close: () -> Unit,
) {
    val selection: List<Waypoint> = selection.toList()
    val waypoint: Waypoint? = this.selection.singleOrNull()
    private val sharing = WaypointSharingService.get()
    private val auth = SharingAuthService.get()
    val picker = RecipientPicker()
    private val recipientRefresh = ShareRecipientRefresh()
    private var discoveredPlayers: List<String> = emptyList()
    private var changes by mutableIntStateOf(0)

    var account by mutableStateOf(auth.snapshot()); private set
    var blocked by mutableStateOf(SharingAvailability.outdated()); private set
    var sharedFolder by mutableStateOf(sharing.sharedFolderFor(waypoint)); private set
    var mode by mutableStateOf(ShareMode.ONE_TIME); private set
    var owner by mutableStateOf(""); private set
    var members by mutableStateOf<List<String>>(emptyList()); private set
    var notice by mutableStateOf("")
    var loading by mutableStateOf(false); private set
    var discovering by mutableStateOf(false); private set
    var playerLoadFailed by mutableStateOf(false); private set
    var availablePlayersExpanded by mutableStateOf(false); private set
    var availableInvites by mutableStateOf<List<String>>(emptyList()); private set
    var inviteUsername by mutableStateOf("")
    var people by mutableStateOf<List<SharedFolderPeopleRoster.Person>>(emptyList()); private set
    /** Stop-sharing / remove-member confirmations (classic StyledConfirmPopupScreen). */
    var confirmStop by mutableStateOf(false)
    var confirmRemove by mutableStateOf<String?>(null)
    private var peopleLoaded = false
    private var playersLoaded = false
    private var memberPermissions: Map<String, Boolean> = emptyMap()
    private val pendingPermissionChanges = HashMap<String, Boolean>()
    private val permissionRequestsInFlight = HashSet<String>()

    init {
        val folder = sharedFolder
        if (waypoint != null && waypoint.type == Waypoint.Type.FOLDER && folder != null) mode = ShareMode.MANAGE
        else if (SharedFolderDraftService.isDraft(waypoint)) mode = ShareMode.CREATE_FOLDER
    }

    val title: String
        get() = WaypointSharePresentation.title(selection, SharedFolderDraftService.isDraft(waypoint),
            waypoint != null && sharing.sharedFolderFor(waypoint) != null)

    val signedIn get() = account.status() == SharingAuthService.Status.SIGNED_IN
    val owned get() = sharedFolder?.owned() == true
    val singleFolder get() = WaypointSharePresentation.singleFolder(selection)
    val isPlayerPicker get() = mode == ShareMode.ONE_TIME || mode == ShareMode.CREATE_FOLDER || mode == ShareMode.INVITE
    val canChooseFolderMode
        get() = singleFolder && !SharedFolderDraftService.isDraft(waypoint) && sharedFolder == null &&
            (mode == ShareMode.ONE_TIME || mode == ShareMode.CREATE_FOLDER)

    private fun active(): Boolean = ClientScreenCompat.screen(Minecraft.getInstance()) === window

    /** Classic refresh(): rebuild, which re-runs initModal's loads. */
    fun refresh() {
        changes++
        blocked = SharingAvailability.outdated()
        if (blocked) return
        account = auth.snapshot()
        auth.ensureValidated { onClient { refresh() } }
        if (!signedIn) return
        if (mode == ShareMode.MANAGE) {
            people = SharedFolderPeopleRoster.people(sharedFolder, owner, members, sharing.invitations(), System.currentTimeMillis())
            if (!peopleLoaded && !loading) loadPeople()
            if (availablePlayersExpanded && !playersLoaded && !discovering && !loading) loadPlayers()
        } else if (isPlayerPicker) {
            picker.showAccountStatus = mode == ShareMode.ONE_TIME
            if (!playersLoaded && !discovering) loadPlayers()
        }
    }

    fun tick() {
        if (blocked != SharingAvailability.outdated()) refresh()
        if (SharingAvailability.outdated()) return
        SharingOfferService.get().refresh()
        val latestAccount = auth.snapshot()
        if (latestAccount != account) { account = latestAccount; refresh() }
        if (!SharingCreditPolicy.enabled() && notice.lowercase(Locale.ROOT).contains("credit")) { notice = ""; refresh() }
        recipientRefresh.tick(window, signedIn && (isPlayerPicker || mode == ShareMode.MANAGE && availablePlayersExpanded && owned),
            loading || discovering) {
            discovering = true
            ShareRecipientDiscovery.load(sharing, ShareRecipientDiscovery.Scope.WORLD, false) { onClient { finishPlayerLoad(it) } }
        }
        val folder = sharedFolder
        if (mode != ShareMode.MANAGE || loading || folder == null) return
        val latest = sharing.folderPeopleSnapshot(folder)
        if (latest != null && (owner != latest.owner() || members != latest.members() ||
                SharedFolderPeopleRoster.rolesChanged(members, memberPermissions, latest.memberPermissions()))) {
            owner = latest.owner()
            members = latest.members()
            memberPermissions = latest.memberPermissions()
            peopleLoaded = true
            refresh()
            return
        }
        val current = SharedFolderPeopleRoster.people(folder, owner, members, sharing.invitations(), System.currentTimeMillis())
        if (current != people) refresh()
    }

    // ---- signed out / home -----------------------------------------------------------------

    fun verifyMinecraft() {
        auth.retryMinecraftAuthentication { onClient { refresh() } }
        refresh()
    }

    fun restartConnection() = auth.restartBrowserConnection { onClient { refresh() } }

    /** Classic addCloseButton: Done/Close returns home first, then closes from home. */
    fun closeOrHome() {
        if (mode == ShareMode.HOME) close() else { mode = ShareMode.HOME; refresh() }
    }

    fun openPlayers(next: ShareMode) {
        mode = next
        picker.clear()
        picker.setAvailable(emptyList())
        playersLoaded = false
        notice = ""
        refresh()
    }

    fun openFolder() {
        if (sharedFolder != null) { mode = ShareMode.MANAGE; refresh() } else openPlayers(ShareMode.CREATE_FOLDER)
    }

    fun selectFolderMode(share: Boolean) {
        val selected = if (share) ShareMode.CREATE_FOLDER else ShareMode.ONE_TIME
        if (loading || mode == selected) return
        mode = selected
        notice = ""
        refresh()
    }

    /** Footer left button: Back (invite) or Cancel/Close. */
    fun back() {
        if (mode == ShareMode.INVITE) { mode = ShareMode.MANAGE; refresh() } else close()
    }

    // ---- picker sends ----------------------------------------------------------------------

    val sendLabel: String
        get() = when (mode) {
            ShareMode.CREATE_FOLDER -> if (loading) "Sharing…" else "Share"
            ShareMode.INVITE -> if (loading) "Inviting…" else "Send Invite"
            else -> WaypointSharePresentation.sendButtonLabel(loading, picker.selected().size)
        }

    val canSend get() = !loading && (mode == ShareMode.CREATE_FOLDER || picker.selected().isNotEmpty())

    fun sendRecipients() {
        if (SharingAvailability.outdated()) return
        when (mode) {
            ShareMode.CREATE_FOLDER -> createFolder()
            ShareMode.INVITE -> inviteSelected()
            ShareMode.ONE_TIME -> sendSelectedPlayers()
            else -> {}
        }
    }

    /** Classic Enter: add the typed name, or send a one-time selection. */
    fun submit() {
        if (SharingAvailability.outdated() || loading) return
        if (mode == ShareMode.MANAGE) inviteTyped()
        else if (picker.enteringUsername()) picker.addUsername(loading, mode != ShareMode.INVITE)
        else if (mode == ShareMode.ONE_TIME && picker.selected().isNotEmpty()) sendRecipients()
    }

    private fun inviteSelected() {
        val folder = sharedFolder
        if (loading || picker.selected().size != 1 || folder == null) return
        val username = picker.selected()[0]
        loading = true
        notice = "Inviting $username…"
        refresh()
        sharing.invite(folder, username) { result -> onClient {
            loading = false
            notice = if (result.successful()) result.value() else result.error()
            if (result.successful()) {
                picker.clear()
                mode = ShareMode.MANAGE
                peopleLoaded = false
            }
            refresh()
        } }
    }

    private fun sendSelectedPlayers() {
        if (loading || picker.selected().isEmpty()) return
        loading = true
        val paidRecipients = picker.selectedPatreonRecipients()
        notice = if (auth.snapshot().paid() || paidRecipients.size == picker.selected().size) "Sending…" else "Checking send availability…"
        refresh()
        SharingCreditService.get().prepare(selection, picker.selected(), paidRecipients) { result -> onClient {
            loading = false
            if (!result.successful()) {
                if (WaypointSendBatch.needsMembership(result)) openSendMembershipOffer() else { notice = result.error(); refresh() }
                return@onClient
            }
            notice = ""
            refresh()
            if (!active()) return@onClient
            val plan = result.value()
            when {
                plan.needsMembership() -> openSendMembershipOffer()
                plan.blockedReason().isNotEmpty() -> { notice = plan.blockedReason(); refresh() }
                !plan.requiresConfirmation() -> sendQuoted(plan)
                else -> ScreenPopupHost.open(window, CreditSendConfirmScreen(window, plan) { sendQuoted(plan) })
            }
        } }
    }

    private fun openSendMembershipOffer() {
        notice = ""
        refresh()
        if (active()) MembershipOfferScreen.open(window, MembershipOffer.ONE_TIME, selectionSummary(), "")
    }

    private fun sendQuoted(plan: SharingCreditService.Plan) {
        loading = true
        notice = "Sending…"
        refresh()
        WaypointSendBatch.send(plan) { batch -> onClient {
            loading = false
            if (batch.allSent()) {
                if (active()) close()
                return@onClient
            }
            picker.retainSelected(batch.pending())
            notice = batch.notice(singleFolder)
            refresh()
            if (batch.needsMembership() && active()) {
                MembershipOfferScreen.open(window, MembershipOffer.ONE_TIME, selectionSummary(), batch.progress())
            }
        } }
    }

    private fun selectionSummary(): String =
        if (singleFolder) "Your folder is ready" else if (selection.size == 1) "Your waypoint is ready" else "${selection.size} waypoints ready"

    private fun createFolder() {
        if (loading) return
        loading = true
        notice = "Creating Shared Folder…"
        refresh()
        sharing.createSharedFolder(waypoint, picker.selected(), WaypointSharingCodec.AppearancePolicy.SHARE_APPEARANCE) { result -> onClient {
            sharedFolder = sharing.sharedFolderFor(waypoint)
            if (result.successful()) {
                picker.clear()
                peopleLoaded = false
                (classicParent as? WaypointListScreen)?.requestRefresh()
            }
            finishAction(result, ShareMode.MANAGE)
        } }
    }

    private fun finishAction(result: WaypointSharingService.Result<String>, successMode: ShareMode) {
        loading = false
        notice = if (result.successful()) result.value() else result.error()
        if (result.successful()) mode = successMode
        refresh()
    }

    // ---- discovery -------------------------------------------------------------------------

    private fun loadPlayers() {
        recipientRefresh.started()
        discovering = true
        playerLoadFailed = false
        val recent = sharing.recentPlayers(false)
        if (recent.isNotEmpty()) {
            discoveredPlayers = recent.map { it.username() }
            picker.setPlayerEntitlements(recent)
            picker.setAvailable(if (mode == ShareMode.INVITE) availableInvitees() else discoveredPlayers)
            refreshAvailableInvites()
        }
        ShareRecipientDiscovery.load(sharing, ShareRecipientDiscovery.Scope.WORLD, false) { onClient { finishPlayerLoad(it) } }
    }

    fun retryLoadPlayers() {
        if (loading || discovering) return
        recipientRefresh.started()
        discovering = true
        playerLoadFailed = false
        ShareRecipientDiscovery.load(sharing, ShareRecipientDiscovery.Scope.WORLD, true) { onClient { finishPlayerLoad(it) } }
    }

    private fun finishPlayerLoad(result: WaypointSharingService.Result<List<WaypointSharingService.Player>>) {
        recipientRefresh.finished(result)
        discovering = false
        if (ShareRecipientDiscovery.superseded(result)) return
        playersLoaded = true
        playerLoadFailed = !result.successful()
        picker.setPlayerEntitlements(if (result.successful()) result.value() else emptyList())
        if (result.successful()) {
            discoveredPlayers = result.value().map { it.username() }
            refreshAvailableInvites()
            picker.setAvailable(if (mode == ShareMode.INVITE) availableInvitees() else discoveredPlayers)
        }
        changes++
    }

    val backgroundRefresh get() = recipientRefresh.background()

    private fun availableInvitees(): List<String> = discoveredPlayers
        .filter { name -> members.none { it.equals(name, ignoreCase = true) } }
        .filter { name -> people.none { it.username().equals(name, ignoreCase = true) } }

    /** Classic AvailablePlayerInviteList.setPlayers: unique, case-insensitive sorted. */
    private fun refreshAvailableInvites() {
        availableInvites = availableInvitees().filter { it.isNotBlank() }.map { it.trim() }
            .distinctBy { it.lowercase(Locale.ROOT) }.sortedWith(String.CASE_INSENSITIVE_ORDER)
    }

    // ---- manage ----------------------------------------------------------------------------

    private fun loadPeople() {
        val folder = sharedFolder ?: return
        loading = true
        notice = "Loading folder people…"
        sharing.loadFolderPeople(folder) { result -> onClient {
            loading = false
            peopleLoaded = true
            if (result.successful()) {
                owner = result.value().owner()
                members = result.value().members()
                memberPermissions = result.value().memberPermissions()
                notice = ""
            } else notice = result.error()
            refresh()
        } }
    }

    val canSubmitInlineInvite get() = !loading && owned && INVITE_NAME.matches(inviteUsername.trim())

    fun inviteTyped() = invite(inviteUsername.trim())

    fun invite(username: String?) {
        if (SharingAvailability.outdated()) return
        val folder = sharedFolder
        if (loading || folder == null || !folder.owned() || username == null || !INVITE_NAME.matches(username.trim())) return
        val target = username.trim()
        loading = true
        notice = "Inviting $target…"
        refresh()
        sharing.invite(folder, target) { result -> onClient {
            loading = false
            notice = if (result.successful()) result.value() else result.error()
            if (result.successful()) {
                availableInvites = availableInvites.filterNot { it.equals(target, ignoreCase = true) }
                if (inviteUsername.trim().equals(target, ignoreCase = true)) inviteUsername = ""
                peopleLoaded = false
            }
            refresh()
        } }
    }

    fun toggleAvailablePlayers() {
        if (loading) return
        availablePlayersExpanded = !availablePlayersExpanded
        refresh()
    }

    fun memberCanEdit(username: String): Boolean {
        changes
        return SharedFolderPeopleRoster.canEdit(pendingPermissionChanges, memberPermissions, username)
    }

    fun setFolderPermission(username: String, edit: Boolean) {
        if (memberCanEdit(username) == edit) return
        val key = permissionKey(username)
        pendingPermissionChanges[key] = edit
        notice = ""
        refresh()
        flushFolderPermission(username, key)
    }

    private fun flushFolderPermission(username: String, key: String) {
        if (key in permissionRequestsInFlight) return
        val requested = pendingPermissionChanges[key] ?: return
        val folder = sharedFolder ?: return
        permissionRequestsInFlight += key
        sharing.setFolderPermission(folder, username, requested) { result -> onClient {
            permissionRequestsInFlight -= key
            if (result.successful()) {
                memberPermissions = memberPermissions.filterKeys { !it.equals(username, ignoreCase = true) } + (username to requested)
                if (requested == pendingPermissionChanges[key]) pendingPermissionChanges.remove(key)
                notice = ""
                flushFolderPermission(username, key)
            } else {
                pendingPermissionChanges.remove(key)
                peopleLoaded = false
                notice = result.error()
            }
            refresh()
        } }
    }

    private fun permissionKey(username: String) = username.lowercase(Locale.ROOT)

    fun cancelInvite(person: SharedFolderPeopleRoster.Person) {
        if (loading) return
        loading = true
        refresh()
        sharing.cancelInvitation(person.invitation()) { result -> onClient {
            loading = false
            notice = if (result.successful()) result.value() else result.error()
            if (result.successful()) {
                people = people.filterNot { it.username().equals(person.username(), ignoreCase = true) }
                refreshAvailableInvites()
            }
            refresh()
        } }
    }

    fun removeMember(username: String) {
        if (SharingAvailability.blocked()) return
        if (sharedFolder == null) return
        loading = true
        notice = "Removing $username…"
        refresh()
        // Party Folders are removed through the party service, as classic FolderMemberControls does.
        FolderMemberControls.removeMember(waypoint, username) { result -> onClient {
            loading = false
            notice = if (result.successful()) result.value() else result.error()
            if (result.successful()) members = members.filterNot { it.equals(username, ignoreCase = true) }
            refresh()
        } }
    }

    fun stopSharing() {
        if (SharingAvailability.blocked()) return
        val folder = sharedFolder ?: return
        loading = true
        sharing.stopSharing(folder) { result -> onClient {
            finishAction(result, ShareMode.HOME)
            if (result.successful()) {
                sharedFolder = null
                (classicParent as? WaypointListScreen)?.requestRefresh()
                if (active()) close()
            }
        } }
    }

    fun openPartyFolder() = ScreenPopupHost.open(window, PartySyncScreen(window, waypoint))
}
