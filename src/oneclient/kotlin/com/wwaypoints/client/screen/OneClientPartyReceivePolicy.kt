package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.wwaypoints.client.sharing.SharingAvailability
import com.wwaypoints.client.sharing.SharingReceivePolicy
import com.wwaypoints.client.sharing.SharingReceivePolicyEditor
import com.wwaypoints.client.sharing.SharingReceivePolicyService
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import org.lwjgl.glfw.GLFW
import org.polyfrost.design.ui.components.CardBorder
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.Switch
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.components.cardSurface
import org.polyfrost.design.ui.components.selectableCard
import org.polyfrost.design.ui.theme.PolyTheme

// Native "Invite Settings" window (classic SharingReceivePolicyScreen): allow-everyone switch,
// block list / whitelist modes, username lookup and add, removal, and automatic saves through the
// shared SharingReceivePolicyEditor (optimistic, with Retry save / Retry load).

private const val POLICY_BLOCKED = "Invitation preferences cannot be changed while sharing is disabled."

internal class OneClientPartyReceivePolicyWindow(previousScreen: Screen?) :
    OneClientPartyWindow("Invite Settings", previousScreen, "group") {
    private var editor: SharingReceivePolicyEditor = SharingReceivePolicyService.editor()
    private var editorVersion = -1L
    private var policy by mutableStateOf<SharingReceivePolicy?>(null)
    private var allowsEveryone by mutableStateOf(true)
    private var loading by mutableStateOf(false)
    private var saving by mutableStateOf(false)
    private var dirty by mutableStateOf(false)
    private var started = false
    private var busy by mutableStateOf(false)
    private var status by mutableStateOf("Loading invite settings…")
    private var query by mutableStateOf("")

    init { syncEditor() }

    override fun classicSize(layoutWidth: Int, layoutHeight: Int): Pair<Int, Int> {
        val frame = partyModalFrame(500, SharingUnavailableUi.minimumHeight(468))
        val w = frame.panelWidth(640)
        val h = if (blocked) frame.blockedPanelHeight(w, 14, POLICY_BLOCKED) else frame.panelHeight(500, 400)
        return frame.units(w, h)
    }

    @Composable
    override fun subtitle(): String = "Control who can share waypoints, presets and folders with you."

    /** Classic `syncEditor`: adopt the shared editor's latest version. */
    private fun syncEditor(): Boolean {
        val next = SharingReceivePolicyService.editor()
        if (editor === next && editorVersion == next.version()) return false
        editor = next
        editorVersion = next.version()
        policy = next.policy()
        dirty = next.dirty()
        if (!busy) status = next.status()
        refreshFlags()
        return true
    }

    private fun refreshFlags() {
        allowsEveryone = editor.allowsEveryone()
        loading = editor.loading()
        saving = editor.saving()
    }

    override fun onTick() {
        if (SharingAvailability.outdated()) return
        if (!started) {
            started = true
            load()
        }
        syncEditor()
        refreshFlags()
    }

    private fun load() {
        editor.load()
        syncEditor()
        refreshFlags()
    }

    private val canAdd: Boolean
        get() = policy != null && !allowsEveryone && !busy && query.trim().isNotEmpty() &&
            policy!!.players().size < SharingReceivePolicy.MAX_PLAYERS

    private fun lookupAndAdd() {
        if (!canAdd) return
        val requested = query.trim()
        busy = true
        status = "Finding $requested…"
        val lookupEditor = editor
        val generation = editor.preventionGeneration()
        SharingReceivePolicyService().lookup(requested).whenComplete { player, error ->
            Minecraft.getInstance().execute {
                if (lookupEditor !== SharingReceivePolicyService.editor()) { busy = false; syncEditor(); return@execute }
                if (generation != editor.preventionGeneration()) { busy = false; status = editor.status(); return@execute }
                if (error != null) {
                    busy = false
                    status = SharingReceivePolicyService.errorMessage(error)
                    return@execute
                }
                val updated = editor.policy().add(player)
                if (updated === policy) {
                    busy = false
                    status = player.username() + " is already on the list."
                    return@execute
                }
                query = ""
                busy = false
                if (editor.allowsEveryone()) { status = editor.status(); return@execute }
                persist(updated)
            }
        }
    }

    private fun persist(updated: SharingReceivePolicy) {
        editor.edit(updated)
        syncEditor()
        refreshFlags()
    }

    private fun retrySave() {
        editor.retry()
        syncEditor()
        refreshFlags()
    }

    override fun handleKeyPressed(key: Int, modifiers: Int): Boolean {
        if (!blocked && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER)) {
            lookupAndAdd()
            return true
        }
        return super.handleKeyPressed(key, modifiers)
    }

    @Composable
    override fun ColumnScope.Body() {
        if (blocked) {
            PartySharingBlockedBody(this@OneClientPartyReceivePolicyWindow, null, POLICY_BLOCKED)
            return
        }
        val theme = PolyTheme.current
        val spacing = theme.spacing
        val current = policy
        if (current == null) {
            Column(
                Modifier.fillMaxWidth().weight(1f), verticalArrangement = Arrangement.spacedBy(spacing.m, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(status, color = theme.mutedText, textAlign = TextAlign.Center, legacyFormatting = false)
                if (!loading && started) TextButton("Retry load", ::load, style = ControlStyle.Primary)
            }
            return
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Allow sharing from everyone", color = theme.textColor, legacyFormatting = false)
                Text("Turn off to choose a whitelist or block list.", color = theme.mutedText, legacyFormatting = false)
            }
            Switch(allowsEveryone, { value -> editor.allowEveryone(value); syncEditor(); refreshFlags() }, label = "Allow sharing from everyone")
        }
        if (allowsEveryone) {
            Column(Modifier.fillMaxWidth().weight(1f).padding(top = spacing.l), verticalArrangement = Arrangement.spacedBy(spacing.m)) {
                Text("Anyone can send you waypoints, presets and folder invitations.", color = theme.mutedText, legacyFormatting = false)
                Text("Your prevention list is kept on this device for when you turn this off.", color = theme.mutedText, legacyFormatting = false)
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.m)) {
                ModeCard(current, whitelist = false, Modifier.weight(1f))
                ModeCard(current, whitelist = true, Modifier.weight(1f))
            }
            InfoCard(current)
            PlayerList(current, Modifier.fillMaxWidth().weight(1f))
        }
        StatusRow()
    }

    @Composable
    private fun ModeCard(current: SharingReceivePolicy, whitelist: Boolean, modifier: Modifier) {
        val theme = PolyTheme.current
        val selected = current.whitelist() == whitelist
        val title = if (whitelist) "Whitelist" else "Block list"
        Row(
            modifier.selectableCard(selected, { if (!selected) persist(current.withMode(whitelist)) }, title)
                .padding(theme.spacing.m),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(theme.spacing.m),
        ) {
            Icon(if (whitelist) "check-circle" else "x-circle", null, Modifier.size(16.dp),
                tint = if (selected) PolyTheme.accent else theme.mutedText)
            Column(Modifier.weight(1f)) {
                FitText(title)
                FitText(if (whitelist) "Only allow specific players" else "Block specific players", muted = true)
            }
        }
    }

    @Composable
    private fun InfoCard(current: SharingReceivePolicy) {
        val theme = PolyTheme.current
        Row(
            Modifier.fillMaxWidth().cardSurface(hoverGlow = false, border = CardBorder.Solid).padding(theme.spacing.m),
            horizontalArrangement = Arrangement.spacedBy(theme.spacing.l),
        ) {
            Icon("info", null, Modifier.size(16.dp), tint = theme.info)
            Column(Modifier.weight(1f)) {
                FitText(if (current.whitelist()) "Only allowed players can send you invites." else "Blocked players cannot send you invites.")
                FitText(
                    "Applies to one-time sends and folder invitations. You are hidden from sharing search for disallowed senders.",
                    muted = true,
                )
                FitText("Hoplite parties: use the Party management setting.", muted = true)
            }
        }
    }

    @Composable
    private fun PlayerList(current: SharingReceivePolicy, modifier: Modifier) {
        val theme = PolyTheme.current
        val spacing = theme.spacing
        Column(
            modifier.cardSurface(hoverGlow = false, border = CardBorder.Solid).padding(spacing.m),
            verticalArrangement = Arrangement.spacedBy(spacing.m),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(spacing.m)) {
                TextField(
                    query, { query = it }, Modifier.weight(1f),
                    placeholder = "Enter Minecraft username…", maxLength = 16, enabled = !busy,
                    onSubmit = { lookupAndAdd() },
                )
                TextButton(if (busy) "Working…" else "Add", "plus", ::lookupAndAdd, style = ControlStyle.Primary, enabled = canAdd)
            }
            Box(Modifier.fillMaxWidth().weight(1f)) {
                if (current.players().isEmpty()) {
                    Text(
                        if (current.whitelist()) "Nobody is allowed yet. Add a Minecraft username above."
                        else "No blocked players. Anyone can send you an invite.",
                        Modifier.align(Alignment.Center), color = theme.mutedText, textAlign = TextAlign.Center, legacyFormatting = false,
                    )
                } else {
                    val state = rememberLazyListState()
                    ScrollContainer(state, Modifier.fillMaxSize()) {
                        LazyColumn(state = state, verticalArrangement = Arrangement.spacedBy(spacing.xs)) {
                            items(current.players()) { player ->
                                Row(
                                    Modifier.fillMaxWidth().cardSurface(hoverGlow = false, border = CardBorder.Solid)
                                        .padding(horizontal = spacing.s, vertical = spacing.xs),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(spacing.m),
                                ) {
                                    PartyPlayerFace(player.username(), player.uuid())
                                    FitText(player.username(), Modifier.weight(1f))
                                    IconButton("trash", "Remove " + player.username(), { persist(current.remove(player)) }, danger = true)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun StatusRow() {
        val theme = PolyTheme.current
        val color = if (busy) theme.warning else if (dirty) theme.error else theme.success
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(theme.spacing.m)) {
            Icon(if (busy || dirty) "info" else "tick", null, Modifier.size(16.dp), tint = color)
            FitText(status, Modifier.weight(1f), color = color)
            if (dirty && !saving) TextButton("Retry save", ::retrySave, style = ControlStyle.Primary)
        }
    }
}
