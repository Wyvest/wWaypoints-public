package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.sharing.SharedFolderDraftService;
import com.wwaypoints.client.sharing.SharedFolderModeService;
import com.wwaypoints.client.sharing.SharedFolderModeService.Mode;
import com.wwaypoints.client.sharing.WaypointSharingService;
import com.wwaypoints.client.hoplite.HoplitePartyIntegration;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

import java.util.List;

/** Owns shared-folder settings and inline membership management in list and map editors. */
final class WaypointSharedFolderEditor {
	private final WaypointListScreen screen;
	private final UiDropdown<Mode> sharingMode;
	private final FolderMemberControls memberControls;
	private List<FolderPeoplePreview.Row> people = List.of();
	private boolean changingMode;
	private int advancedTop;
	private int advancedBottom;
	private int invitationsTop;
	private int invitationsBottom;

	WaypointSharedFolderEditor(WaypointListScreen screen, int rowHeight) {
		this.screen = screen;
		memberControls = new FolderMemberControls(screen);
		sharingMode = new UiDropdown<>(0, 0, 100, rowHeight, List.of(Mode.NORMAL, Mode.PARTY), Mode.NORMAL,
			WaypointSharedFolderEditor::modeLabel, this::chooseMode)
			.withDescriptions(mode -> mode == Mode.PARTY
				? "Temporary network-wide sharing. The party ends after the host is away from its network for five minutes."
				: "Keep a saved folder in sync with invited players on this server.");
		for (AbstractWidget widget : List.of(sharingMode)) {
			widget.visible = false;
			widget.active = false;
			screen.addWaypointWidget(widget);
			WaypointListDetailsStateController.registerDetailsScrollWidget(screen, widget, DetailsColumn.FULL);
		}
	}

	boolean active() {
		return screen.multiSelectedIds.size() <= 1 && screen.currentBulkEditCollection() == null
			&& SharedFolderVisuals.isSharedFolder(screen.selected);
	}

	void refreshRoster() {
		if (active() && !people.equals(FolderPeoplePreview.rows(screen.selected))) screen.updateActionButtons();
	}

	void updateVisibility() {
		boolean visible = active();
		sharingMode.visible = visible;
		sharingMode.active = false;
		if (visible) {
			if (screen.selected.isLocked()) {
				screen.selected.setLocked(false);
				com.wwaypoints.WaypointsClient.saveWaypoints();
			}
			Mode currentMode = SharedFolderModeService.mode(screen.selected);
			sharingMode.setValues(List.of(currentMode));
			sharingMode.setValue(currentMode);
			people = FolderPeoplePreview.rows(screen.selected);
			var shared = WaypointSharingService.get().sharedFolderFor(screen.selected);
			boolean canInvite = currentMode == Mode.PARTY
				? HoplitePartyIntegration.canInviteLinkedParty() : shared == null || shared.owned();
			if (screen.shareButton != null) screen.shareButton.active = canInvite && !changingMode;
		}
		memberControls.update(visible, screen.selected, people);
	}

	void layout() {
		// The name and color card remains fixed; only Advanced and Members scroll.
		screen.hsvSquareX = screen.nameField.getX();
		screen.hsvSquareY = screen.nameField.getY() + screen.nameField.getHeight()
			+ Math.max(18, screen.settingsRowGap + 14);
		advancedTop = WaypointListDetailsStateController.folderNamePanelBottom(screen) + 10;
		WaypointSharedFolderEditorLayout layout = WaypointSharedFolderEditorLayout.create(advancedTop,
			screen.folderKeybindRow.getHeight(), 0, sharingMode.getHeight(),
			Math.max(26, people.size() * memberRowHeight()), screen.settingsRowGap, screen.waypointListFont().lineHeight);
		place(screen.folderKeybindRow, layout.keybindY());
		place(sharingMode, layout.modeY());
		memberControls.layout(screen.detailsScrollLeft + 10, layout.inviteY(), Math.max(1, screen.detailsScrollWidth - 20), memberRowHeight());
		advancedBottom = layout.advancedBottom();
		invitationsTop = layout.invitationsTop();
		invitationsBottom = layout.invitationsBottom();
		screen.detailsScrollContentHeight = layout.contentHeight(viewportTop());
		screen.detailsScroll = layout.clampScroll(screen.detailsScroll, viewportTop(), screen.detailsScrollBottom);
		screen.detailsScrollState.applyScrollPositions(screen.detailsScroll, viewportTop(), screen.detailsScrollBottom);
		for (AbstractWidget widget : List.of(screen.folderKeybindRow, sharingMode)) {
			// A partially clipped row must not receive clicks through the fixed name/color card or footer.
			widget.active &= widget.getY() >= viewportTop()
				&& widget.getY() + widget.getHeight() <= screen.detailsScrollBottom;
		}
		memberControls.clip(viewportTop(), screen.detailsScrollBottom);
		screen.compactAdvancedBounds = WaypointDetailsScrollLayout.CompactAdvancedBounds.EMPTY;
	}

	private void place(AbstractWidget widget, int y) {
		if (widget == null || !screen.detailsScrollState.desiredVisible(widget)) return;
		widget.setX(screen.detailsScrollLeft + 10);
		widget.setWidth(Math.max(1, screen.detailsScrollWidth - 20));
		screen.detailsScrollState.putBaseY(widget, y);
	}

	int viewportTop() {
		return active() ? Math.max(screen.detailsScrollTop, advancedTop) : screen.detailsScrollTop;
	}

	void renderSections(GuiGraphics graphics) {
		if (!active()) return;
		int scroll = (int)Math.round(screen.detailsScroll);
		panel(graphics, advancedTop - scroll, advancedBottom - advancedTop, "Advanced");
		panel(graphics, invitationsTop - scroll, invitationsBottom - invitationsTop, "Members");
		int rowY = invitationsTop + 30 - scroll;
		if (people.isEmpty()) graphics.drawString(screen.waypointListFont(), "No members yet. Use Invite to add players.",
			screen.detailsScrollLeft + 10, rowY, UiTheme.TEXT_MUTED, false);
		for (int index = 0; index < people.size(); index++) {
			var person = people.get(index);
			if (rowY + 34 >= viewportTop() && rowY < screen.detailsScrollBottom) {
				SharingPeopleRow.render(graphics, screen.waypointListFont(), screen.detailsScrollLeft + 10, rowY,
					Math.max(1, screen.detailsScrollWidth - 20), memberRowHeight() - 2, person.username(), person.role(),
					memberControls.hasVisibleControls(index), person.owner(), person.pending(),
					memberControls.reservedWidth(index), person.connected(), person.paid(),
					PartyMemberPresence.offlineLabel(person.offlineUntilMs(), System.currentTimeMillis()));
			}
			rowY += memberRowHeight();
		}
		int modeY = screen.detailsScrollState.baseYOr(sharingMode, advancedTop) - scroll;
		graphics.drawString(screen.waypointListFont(), Component.literal("Sharing Mode"),
			sharingMode.getX(), modeY - screen.waypointListFont().lineHeight - 4, UiTheme.TEXT_SUBTLE, false);
	}

	boolean renderProfileTooltip(GuiGraphics graphics, int mouseX, int mouseY, int tooltipX, int tooltipY) {
		if (!active() || SharedFolderModeService.mode(screen.selected) != Mode.PARTY) return false;
		int rowY = invitationsTop + 30 - (int)Math.round(screen.detailsScroll);
		for (FolderPeoplePreview.Row person : people) {
			int faceY = rowY + (memberRowHeight() - 2 - 24) / 2;
			int faceX = screen.detailsScrollLeft + 18;
			if (faceY >= viewportTop() && faceY + 24 <= screen.detailsScrollBottom
				&& mouseX >= faceX && mouseX < faceX + 24 && mouseY >= faceY && mouseY < faceY + 24) {
				com.wwaypoints.client.compat.GuiCompat.tooltip(graphics, screen.waypointListFont(),
					PartyMemberPresence.tooltip(person.wwaypointsUser(), Boolean.TRUE.equals(person.connected()), person.paid()),
					tooltipX, tooltipY);
				return true;
			}
			rowY += memberRowHeight();
		}
		return false;
	}

	private int memberRowHeight() { return screen.detailsScrollWidth < 370 ? 64 : 38; }

	private void panel(GuiGraphics graphics, int y, int height, String title) {
		UiStyle.drawPanelContainer(graphics, screen.detailsScrollLeft, y, screen.detailsScrollWidth, height);
		graphics.drawString(screen.waypointListFont(), Component.literal(title).withStyle(Style.EMPTY.withBold(true)),
			screen.detailsScrollLeft + 10, y + 8, UiTheme.TEXT, false);
	}

	private void chooseMode(Mode target) {
		if (target == Mode.PARTY) return;
		Waypoint folder = screen.selected;
		Mode current = SharedFolderModeService.mode(folder);
		sharingMode.setValue(current);
		if (changingMode || target == current || !SharedFolderModeService.canChange(folder)) return;
		if (isUnstarted(folder)) {
			changeMode(folder, target);
			return;
		}
		String consequence = target == Mode.PARTY
			? "Party contents become temporary. The party ends after five minutes away from its network."
			: "Normal sharing saves this folder for this server.";
		ScreenPopupHost.open(screen, new StyledConfirmPopupScreen(screen, Component.literal("Change Sharing Mode"),
			Component.literal("Switch to " + modeLabel(target) + "? Members, pending invitations, and folder contents stay. "
				+ consequence),
			confirmed -> { if (confirmed) changeMode(folder, target); },
			Component.literal("Switch Mode"), Component.literal("Cancel")));
	}

	private void changeMode(Waypoint folder, Mode target) {
		changingMode = true;
		screen.updateActionButtons();
		SharedFolderModeService.change(folder, target, result -> {
			changingMode = false;
			screen.showStatusToast(result.successful() ? result.value() : result.error());
			screen.requestRefresh();
			screen.updateActionButtons();
		});
	}

	private void openInvitations() {
		if (!active() || changingMode) return;
		openPeople(screen, screen.selected);
	}

	static boolean openPeople(WaypointListScreen screen, Waypoint folder) {
		if (!SharedFolderVisuals.isSharedFolder(folder)) return false;
		if (SharedFolderModeService.mode(folder) == Mode.PARTY) {
			ScreenPopupHost.open(screen, new FolderInviteScreen(screen, folder));
		} else {
			ScreenPopupHost.open(screen, isUnstarted(folder) ? new WaypointShareScreen(screen, folder) : new FolderInviteScreen(screen, folder));
		}
		return true;
	}

	private static String modeLabel(Mode mode) {
		return mode == Mode.PARTY ? "Party sharing" : "Normal sharing";
	}

	private static boolean isUnstarted(Waypoint folder) {
		return SharedFolderDraftService.isDraft(folder) && SharedFolderModeService.mode(folder) != Mode.PARTY
			&& WaypointSharingService.get().sharedFolderFor(folder) == null;
	}
}
