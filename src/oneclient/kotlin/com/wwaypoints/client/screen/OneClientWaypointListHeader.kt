package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wwaypoints.client.WaypointMenuNavigation
import net.minecraft.world.item.ItemStack
import org.polyfrost.compose.minecraft.mc.McItemIcon
import org.polyfrost.design.ui.components.Badge
import org.polyfrost.design.ui.components.BadgeTone
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.DropdownMenu
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.IconButtonStyle
import org.polyfrost.design.ui.components.MenuAction
import org.polyfrost.design.ui.components.MenuItem
import org.polyfrost.design.ui.components.MenuItemSize
import org.polyfrost.design.ui.components.SearchField
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TooltipPlacement
import org.polyfrost.design.ui.theme.PolyTheme

// Title, breadcrumb and control row above the OneClient waypoint list, mirroring the classic
// header: back, fold-all, create, search, dimension and invitations.

// The breadcrumb and compact toolbar share a baseline with the two-line mode header.
internal val waypointHeaderHeight = 48.dp

@Composable
internal fun WaypointListHeader(backend: OneClientWaypointListBackend) {
    backend.observe()
    val screen = backend.screen
    val spacing = PolyTheme.current.spacing
    Column(Modifier.fillMaxWidth().heightIn(min = waypointHeaderHeight), verticalArrangement = Arrangement.SpaceBetween) {
        // Classic breadcrumb: "wWaypoints" followed by the current location on one line.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.s), verticalAlignment = Alignment.CenterVertically) {
            Text("wWaypoints", style = PolyTheme.typography.titleSmall, maxLines = 1, legacyFormatting = false)
            val crumb = if (backend.ready()) screen.navigationCrumbText() else ""
            Text(
                crumb.ifBlank { " " }, Modifier.weight(1f), color = PolyTheme.current.textColorSecondary,
                style = PolyTheme.typography.small, maxLines = 1, overflow = TextOverflow.Ellipsis, legacyFormatting = false,
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(spacing.xs), verticalAlignment = Alignment.CenterVertically) {
            if (backend.ready()) HeaderControls(backend)
        }
    }
}

@Composable
private fun RowScope.HeaderControls(backend: OneClientWaypointListBackend) {
    backend.observe()
    val screen = backend.screen
    val pointer = backend.dragPointer
    val dragX = backend.classicX(pointer.x)
    val dragY = backend.classicY(pointer.y)
    val back = screen.backButton
    if (back != null && back.visible) {
        val overBack = screen.draggingActive && screen.isBackDropTarget(dragX, dragY)
        IconButton(
            "left-arrow",
            if (screen.draggingActive) "Move back" else "Back",
            { screen.goBackNavigation(); backend.changed() },
            Modifier.onGloballyPositioned { backend.alignWidget(back, it.boundsInWindow()) },
            enabled = back.active,
            style = IconButtonStyle.Framed,
            size = ControlSize.Compact,
            selected = overBack,
            tooltipPlacement = HEADER_TOOLTIP,
        )
    }
    val toggle = screen.folderToggleButton
    if (toggle != null && toggle.visible) {
        val open = screen.isFolderToggleOpen
        val tooltip = when {
            toggle.active -> if (open) "Collapse all" else "Expand all"
            screen.hasFolderToggleTargets() -> "Search is active"
            else -> "No folders or groups"
        }
        IconButton(
            tooltip,
            backend::toggleAllFolders,
            enabled = toggle.active,
            style = IconButtonStyle.Framed,
            size = ControlSize.Compact,
            tooltipPlacement = HEADER_TOOLTIP,
        ) { _ ->
            Icon(OneClientIcons.folder(screen.folderToggleIconTexture()), null, Modifier.size(16.dp))
        }
    }
    CreateMenuButton(backend)
    SearchField(
        backend.query,
        backend::search,
        Modifier.weight(1f),
        placeholder = screen.searchHint,
        size = ControlSize.Compact,
    )
    DimensionButton(backend, dragX, dragY)
    val invitations = screen.invitationButton
    if (invitations != null && invitations.visible) {
        val incoming = screen.renderedIncomingInvitationCount
        Box {
            IconButton(
                if (incoming > 0) "Invitations" else "Sent invitations",
                { screen.openInvitationInbox(); backend.changed() },
                style = IconButtonStyle.Framed,
                size = ControlSize.Compact,
                tooltipPlacement = TooltipPlacement.AboveEnd,
            ) { _ ->
                TextureIcon(
                    if (incoming > 0) INVITATION_ICON else SharingInvitationButton.OUTGOING_ICON,
                    16.dp,
                    -1,
                )
            }
            if (incoming > 0) {
                Badge(incoming.toString(), Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp), tone = BadgeTone.Danger)
            }
        }
    }
}

/** "+" opens the classic create choices: waypoint, folder, shared folder, group, template. */
@Composable
private fun CreateMenuButton(backend: OneClientWaypointListBackend) {
    backend.observe()
    val screen = backend.screen
    var open by remember { mutableStateOf(false) }
    val nav = screen.nav()
    val rootScope = nav == null || nav.activeType() == WaypointMenuNavigation.ScopeType.ROOT
    val folderScope = nav != null && nav.activeType() == WaypointMenuNavigation.ScopeType.FOLDER
    fun run(action: () -> Unit): () -> Unit = {
        action()
        backend.changed()
    }
    Box {
        IconButton("plus", "Create…", { open = !open }, style = IconButtonStyle.Framed, size = ControlSize.Compact, selected = open, tooltipPlacement = HEADER_TOOLTIP)
        DropdownMenu(
            expanded = open,
            onDismiss = { open = false },
            entries = listOf(
                MenuAction("Create Waypoint", run(OneClientEditor::enterCreateDraft), icon = "plus", detail = "Place a waypoint at the selected location.", size = MenuItemSize.Regular),
                MenuAction("New Folder", run(screen::createFolderFromContext), icon = "folder", detail = "Organize waypoints inside a folder.", enabled = rootScope || folderScope, size = MenuItemSize.Regular),
                MenuAction("New Shared Folder", run(screen::createSharedFolderFromContext), icon = "profiles", detail = "Keep a folder live with other players.", enabled = rootScope, size = MenuItemSize.Regular),
                MenuAction("Create Group", run(screen::createGroupFromContext), icon = "group", detail = "Organize nearby waypoints into a collapsible group.", enabled = rootScope || folderScope, size = MenuItemSize.Regular),
                MenuAction("Use Template", run(screen::openTemplatePicker), icon = "grid", detail = "Create from a saved waypoint template.", size = MenuItemSize.Regular),
            ),
        )
    }
}

/** Dimension switcher; also the drop target that copies a dragged waypoint to the converted dimension. */
@Composable
private fun DimensionButton(backend: OneClientWaypointListBackend, dragX: Double, dragY: Double) {
    backend.observe()
    val screen = backend.screen
    val dropdown = screen.dimensionButton ?: return
    if (!dropdown.visible) return
    var open by remember { mutableStateOf(false) }
    val current = screen.menuDimension ?: DimensionOption.OVERWORLD
    val dropTarget = screen.isDragEligibleForDimensionDrop && screen.isDragOverDimensionButton(dragX, dragY)
    Box(Modifier.onGloballyPositioned { backend.alignWidget(dropdown, it.boundsInWindow()) }) {
        TextButton(
            current.label,
            { open = !open },
            Modifier.width(112.dp),
            size = ControlSize.Compact,
            enabled = dropdown.active,
            active = open || dropTarget,
            leading = { DimensionIcon(current) },
            trailing = { Icon("down", null, Modifier.size(12.dp)) },
        )
        // Classic marks the current dimension by filling its row, with no tick column, so the
        // native rows use the menu's selected fill instead of `checked`.
        DropdownMenu(expanded = open, onDismiss = { open = false }) {
            DimensionOption.valuesList().forEach { option ->
                val selected = option.dimensionId == current.dimensionId
                // The selected row's label switches to the accent text colour; the icon must follow it,
                // or light themes draw a dark icon on the accent fill.
                val iconTint = if (selected) PolyTheme.current.accentTextColor else Color.Unspecified
                MenuItem(
                    option.label,
                    {
                        open = false
                        dropdown.withDefault(option).revertToDefault()
                        backend.changed()
                    },
                    selected = selected,
                    leading = { DimensionIcon(option, iconTint) },
                )
            }
        }
    }
}

@Composable
private fun DimensionIcon(option: DimensionOption, tint: Color = Color.Unspecified) {
    Icon(OneClientIcons.dimension(option.dimensionId), null, Modifier.size(16.dp), tint = tint)
}

/** The classic mode header above the editor: "Create waypoint", "Edit waypoint", bulk edits. */
@Composable
internal fun WaypointModeHeader(backend: OneClientWaypointListBackend, modifier: Modifier = Modifier) {
    backend.observe()
    if (!backend.ready()) return
    val screen = backend.screen
    val state = WaypointListModeHeaderRenderer.state(
        screen.multiSelectedIds.size,
        screen.currentBulkEditCollection(),
        screen.selected,
        WaypointPartyFolderActions.isPartyFolder(screen.selected, com.wwaypoints.client.sharing.PartySyncService.get().snapshot()),
    )
    if (!state.visible()) return
    val theme = PolyTheme.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            state.title(),
            color = if (state.createMode()) theme.info else theme.warning,
            style = PolyTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            legacyFormatting = false,
        )
        if (state.helperText().isNotBlank()) Muted(state.helperText())
    }
}

/**
 * The list's left-hand buttons sit at the window's left edge, so a centred tooltip would hang
 * past it and cover the first rows. Like the classic vanilla tooltip, open above, extending right.
 */
private val HEADER_TOOLTIP = TooltipPlacement.AboveStart

private val INVITATION_ICON = com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/invitation.png")
