package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.sharing.PartySyncService;
import com.wwaypoints.client.sharing.SharedFolderModeService;
import com.wwaypoints.client.sharing.WaypointSharingService;
import com.wwaypoints.client.hoplite.HoplitePartyIntegration;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Reusable inline roster controls; services retain ownership of all membership writes. */
final class FolderMemberControls {
	private final WaypointListScreen screen;
	private final List<Controls> controls = new ArrayList<>();
	/** The folder member each row showed at the last update. */
	private final List<String> shownMembers = new ArrayList<>();
	private final Map<String, String> pendingRoles = new HashMap<>();
	private List<FolderPeoplePreview.Row> people = List.of();
	private Waypoint folder;
	private boolean busy;
	private record Controls(UiDropdown<String> role, UiButton transfer, UiButton remove) { }
	FolderMemberControls(WaypointListScreen screen) { this.screen = screen; }

	static boolean roleEditable(boolean party, boolean owned, boolean ownerRow, boolean pending) {
		return !party && owned && !ownerRow && !pending;
	}

	static boolean selectionUnchanged(String capturedId, String selectedId) {
		return capturedId != null && capturedId.equals(selectedId);
	}

	/** Identifies the member a row shows, or null when the row is gone. */
	static String rowMember(String folderId, List<String> usernames, int index) {
		return folderId == null || index >= usernames.size() ? null : folderId + "\0" + usernames.get(index).toLowerCase(Locale.ROOT);
	}

	/** An open role menu belongs to the member it was opened for, not to whoever moves into the row. */
	static boolean roleMenuOutdated(boolean menuOpen, String before, String now) {
		return menuOpen && !selectionUnchanged(before, now);
	}

	/** Removes an accepted member: Party Folders go through the party service, other folders through sharing. */
	static void removeMember(Waypoint folder, String username,
		java.util.function.Consumer<WaypointSharingService.Result<String>> callback) {
		if (SharedFolderModeService.mode(folder) == SharedFolderModeService.Mode.PARTY)
			PartySyncService.get().removeMember(username, callback);
		else WaypointSharingService.get().removeMember(WaypointSharingService.get().sharedFolderFor(folder), username, callback);
	}

	static boolean transferVisible(boolean party, boolean owned, boolean ownerRow, boolean pending,
		boolean managedLinkedParty) {
		return party && owned && !ownerRow && !pending && managedLinkedParty;
	}

	void update(boolean visible, Waypoint selected, List<FolderPeoplePreview.Row> rows) {
		folder = selected;
		people = rows;
		while (controls.size() < rows.size()) {
			int index = controls.size();
			UiDropdown<String> role = new UiDropdown<>(0, 0, 82, 22, List.of("Viewer", "Editor"), "Editor",
				value -> value, value -> changeRole(index, value))
				.withTextureIcons(SharingPeopleRow::permissionIcon, SharingPeopleRow::permissionIconSize);
			UiButton transfer = new UiButton(0, 0, 62, 22, Component.literal("Transfer"), () -> transfer(index)).withSharingGate();
			UiButton remove = new UiButton(0, 0, 55, 22, Component.literal("Remove"), () -> remove(index), false, UiButton.Style.DANGER).withSharingGate();
			for (AbstractWidget widget : List.of(role, transfer, remove)) {
				WidgetVisibility.set(widget, false);
				widget.active = false;
				screen.addWaypointWidget(widget);
				WaypointListDetailsStateController.registerDetailsScrollWidget(screen, widget, DetailsColumn.FULL);
			}
			controls.add(new Controls(role, transfer, remove));
			shownMembers.add(null);
		}
		boolean party = SharedFolderModeService.mode(selected) == SharedFolderModeService.Mode.PARTY;
		var shared = WaypointSharingService.get().sharedFolderFor(selected);
		boolean owned = party ? PartySyncService.get().snapshot().owned() : shared != null && shared.owned();
		List<String> usernames = rows.stream().map(FolderPeoplePreview.Row::username).toList();
		for (int index = 0; index < controls.size(); index++) {
			var c = controls.get(index);
			String member = rowMember(selected == null ? null : selected.getId(), usernames, index);
			if (roleMenuOutdated(c.role.isMenuOpen(), shownMembers.set(index, member), member)) c.role.closeMenu();
			boolean show = visible && index < rows.size();
			boolean editableRole = show && roleEditable(party, owned, rows.get(index).owner(), rows.get(index).pending());
			WidgetVisibility.set(c.role, editableRole);
			WidgetVisibility.set(c.transfer, show && transferVisible(party, owned, rows.get(index).owner(),
				rows.get(index).pending(), HoplitePartyIntegration.managesLinkedParty()));
			WidgetVisibility.set(c.remove, show && owned && !rows.get(index).owner());
			if (show) c.remove.setMessage(Component.literal(rows.get(index).pending() ? "Cancel" : "Remove"));
			c.remove.active = WidgetVisibility.get(c.remove) && !busy;
			c.transfer.active = WidgetVisibility.get(c.transfer) && !busy;
			c.role.active = editableRole && !busy && !com.wwaypoints.client.sharing.SharingAvailability.blocked();
			if (editableRole) {
				String key = rows.get(index).username().toLowerCase(Locale.ROOT);
				c.role.setValue(pendingRoles.getOrDefault(key, rows.get(index).role()));
			}
		}
	}

	void layout(int x, int y, int width, int rowHeight) {
		for (int index = 0; index < people.size(); index++) {
			var c = controls.get(index);
			int controlY = y + index * rowHeight + (rowHeight > 40 ? 34 : 6);
			c.role.setX(x + width - 147);
			c.transfer.setX(x + width - 127);
			c.remove.setX(x + width - 59);
			screen.detailsScrollState.putBaseY(c.role, controlY);
			screen.detailsScrollState.putBaseY(c.transfer, controlY);
			screen.detailsScrollState.putBaseY(c.remove, controlY);
		}
	}

	void clip(int top, int bottom) {
		for (var c : controls) for (AbstractWidget widget : List.of(c.role, c.transfer, c.remove))
			widget.active &= widget.getY() >= top && widget.getY() + widget.getHeight() <= bottom;
	}

	private void changeRole(int index, String role) {
		if (com.wwaypoints.client.sharing.SharingAvailability.blocked()) return;
		if (busy || index >= people.size() || !(role.equals("Viewer") || role.equals("Editor"))) return;
		var shared = WaypointSharingService.get().sharedFolderFor(folder);
		if (!roleEditable(SharedFolderModeService.mode(folder) == SharedFolderModeService.Mode.PARTY,
			shared != null && shared.owned(), people.get(index).owner(), people.get(index).pending())) return;
		String username = people.get(index).username();
		String key = username.toLowerCase(Locale.ROOT);
		pendingRoles.put(key, role);
		busy = true;
		WaypointSharingService.get().setFolderPermission(shared, username, role.equals("Editor"),
			result -> doneRole(key, result));
		screen.updateActionButtons();
	}

	boolean hasVisibleControls(int index) {
		return index >= 0 && index < controls.size()
			&& (WidgetVisibility.get(controls.get(index).role) || WidgetVisibility.get(controls.get(index).transfer) || WidgetVisibility.get(controls.get(index).remove));
	}

	int reservedWidth(int index) {
		if (index < 0 || index >= controls.size()) return 0;
		Controls value = controls.get(index);
		if (WidgetVisibility.get(value.transfer)) return 132;
		return WidgetVisibility.get(value.role) || WidgetVisibility.get(value.remove) ? 189 : 0;
	}

	private void transfer(int index) {
		if (com.wwaypoints.client.sharing.SharingAvailability.blocked()) return;
		if (busy || index >= people.size()) return;
		FolderPeoplePreview.Row person = people.get(index);
		if (person.owner() || person.pending()
			|| SharedFolderModeService.mode(folder) != SharedFolderModeService.Mode.PARTY) return;
		Waypoint captured = folder;
		String capturedId = captured == null ? null : captured.getId();
		ScreenPopupHost.open(screen, new StyledConfirmPopupScreen(screen, Component.literal("Transfer to " + person.username() + "?"),
			Component.literal("This player will become the Party Folder owner."), confirmed -> {
				if (!confirmed || busy || com.wwaypoints.client.sharing.SharingAvailability.blocked()
					|| !selectionUnchanged(capturedId, screen.selected == null ? null : screen.selected.getId())) return;
				busy = true;
				PartySyncService.get().transferOwnership(person.username(), this::done);
				screen.updateActionButtons();
			}, Component.literal("Transfer"), Component.literal("Back")));
	}

	private void doneRole(String key, WaypointSharingService.Result<String> result) {
		pendingRoles.remove(key);
		done(result);
	}

	private void remove(int index) {
		if (com.wwaypoints.client.sharing.SharingAvailability.blocked()) return;
		if (busy || index >= people.size()) return;
		FolderPeoplePreview.Row person = people.get(index);
		String username = person.username();
		Waypoint captured = folder;
		String capturedId = captured == null ? null : captured.getId();
		String verb = person.pending() ? "Cancel invitation for " : "Remove ";
		ScreenPopupHost.open(screen, new StyledConfirmPopupScreen(screen, Component.literal(verb + username + "?"),
			Component.literal(person.pending() ? "This invitation will no longer be usable."
				: "This player will lose access to the shared waypoints."), confirmed -> {
				if (!confirmed || com.wwaypoints.client.sharing.SharingAvailability.blocked() || !selectionUnchanged(capturedId,
					screen.selected == null ? null : screen.selected.getId())) return;
				busy = true;
				if (person.pending() && person.invitation() != null)
					WaypointSharingService.get().cancelInvitation(person.invitation(), this::done);
				else removeMember(captured, username, this::done);
				screen.updateActionButtons();
			}, Component.literal(person.pending() ? "Cancel Invitation" : "Remove"), Component.literal("Back")));
	}

	private void done(WaypointSharingService.Result<String> result) {
		busy = false;
		screen.showStatusToast(result.successful() ? result.value() : result.error());
		var shared = WaypointSharingService.get().sharedFolderFor(folder);
		if (shared != null) WaypointSharingService.get().loadFolderPeople(shared, ignored -> screen.requestRefresh());
		screen.requestRefresh();
		screen.updateActionButtons();
	}
}
