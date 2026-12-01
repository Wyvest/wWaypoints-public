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
	private final FolderMemberControls memberControls;
	private List<FolderPeoplePreview.Row> people = List.of();
	private int advancedTop;
	private int advancedBottom;
	private int invitationsTop;
	private int invitationsBottom;
	private MembershipOfferButton membershipButton;
	private boolean membershipVisible;
	private String membershipAction = "";
	private int membershipTop;
	private PartyWarpAction warpAction;

	WaypointSharedFolderEditor(WaypointListScreen screen, int rowHeight) {
		this.screen = screen;
		memberControls = new FolderMemberControls(screen);
	}

	boolean active() {
		return screen.multiSelectedIds.size() <= 1 && screen.currentBulkEditCollection() == null
			&& SharedFolderVisuals.isSharedFolder(screen.selected);
	}

	void refreshRoster() {
		if (warpAction != null) warpAction.update();
		if (active() && (!people.equals(FolderPeoplePreview.rows(screen.selected))
			|| membershipVisible != showMembership()
			|| membershipVisible && !membershipAction.equals(PartyMembershipPrompt.actionLabel()))) screen.updateActionButtons();
	}

	private boolean showMembership() {
		return active() && SharedFolderModeService.mode(screen.selected) == Mode.PARTY && PartyMembershipPrompt.visible();
	}

	void updateVisibility() {
		boolean visible = active();
		if (screen.shareButton != null) screen.shareButton.setTooltip(visible && SharedFolderModeService.mode(screen.selected) != Mode.PARTY
			? net.minecraft.client.gui.components.Tooltip.create(Component.literal(com.wwaypoints.client.sharing.SharedFolderItemLimits.HELP)) : null);
		if (visible) {
			if (screen.selected.isLocked()) {
				screen.selected.setLocked(false);
				com.wwaypoints.WaypointsClient.saveWaypoints();
			}
			Mode currentMode = SharedFolderModeService.mode(screen.selected);
			people = FolderPeoplePreview.rows(screen.selected);
			var shared = WaypointSharingService.get().sharedFolderFor(screen.selected);
			boolean canInvite = currentMode == Mode.PARTY
				? HoplitePartyIntegration.canInviteLinkedParty() : shared == null || shared.owned();
			if (screen.shareButton != null) screen.shareButton.active = canInvite;
			if (currentMode == Mode.PARTY && screen.folderKeybindRow != null) {
				screen.folderKeybindRow.visible = false;
				screen.folderKeybindRow.active = false;
			}
		}
		memberControls.update(visible, screen.selected, people);
		updateWarpAction(visible && SharedFolderModeService.mode(screen.selected) == Mode.PARTY);
		membershipVisible = showMembership();
		if (membershipVisible && membershipButton == null) {
			membershipButton = PartyMembershipPrompt.button(0, 0, 150,
				() -> { if (showMembership()) MembershipOfferScreen.openParty(screen); });
			screen.addWaypointWidget(membershipButton);
			WaypointListDetailsStateController.registerDetailsScrollWidget(screen, membershipButton, DetailsColumn.FULL);
		}
		if (membershipButton != null) {
			membershipAction = PartyMembershipPrompt.actionLabel();
			membershipButton.setMessage(Component.literal(membershipAction));
			membershipButton.visible = membershipVisible;
			membershipButton.active = membershipVisible;
		}
	}

	void layout() {
		// The name and color card remains fixed; the remaining sections scroll.
		screen.hsvSquareX = screen.nameField.getX();
		screen.hsvSquareY = screen.nameField.getY() + screen.nameField.getHeight()
			+ Math.max(18, screen.settingsRowGap + 14);
		boolean party = SharedFolderModeService.mode(screen.selected) == Mode.PARTY;
		advancedTop = WaypointListDetailsStateController.folderNamePanelBottom(screen) + 10;
		membershipTop = advancedTop;
		int membershipHeight = membershipVisible
			? PartyMembershipPrompt.height(screen.waypointListFont(), screen.detailsScrollWidth) + 10 : 0;
		if (membershipVisible) {
			membershipButton.setX(screen.detailsScrollLeft + 10);
			membershipButton.setWidth(Math.max(1, screen.detailsScrollWidth - 20));
			screen.detailsScrollState.putBaseY(membershipButton,
				PartyMembershipPrompt.buttonY(screen.waypointListFont(), membershipTop, screen.detailsScrollWidth));
		}
		WaypointSharedFolderEditorLayout layout = WaypointSharedFolderEditorLayout.create(advancedTop + membershipHeight,
			party ? 0 : screen.folderKeybindRow.getHeight(), Math.max(26, people.size() * memberRowHeight()),
			screen.settingsRowGap);
		if (!party) place(screen.folderKeybindRow, layout.keybindY());
		memberControls.layout(screen.detailsScrollLeft + 10, layout.inviteY(), Math.max(1, screen.detailsScrollWidth - 20), memberRowHeight());
		advancedBottom = layout.advancedBottom();
		invitationsTop = layout.invitationsTop();
		invitationsBottom = layout.invitationsBottom();
		screen.detailsScrollContentHeight = layout.contentHeight(viewportTop());
		screen.detailsScroll = layout.clampScroll(screen.detailsScroll, viewportTop(), screen.detailsScrollBottom);
		screen.detailsScrollState.applyScrollPositions(screen.detailsScroll, viewportTop(), screen.detailsScrollBottom);
		for (AbstractWidget widget : List.of(screen.folderKeybindRow)) {
			// A partially clipped row must not receive clicks through the fixed name/color card or footer.
			widget.active &= widget.getY() >= viewportTop()
				&& widget.getY() + widget.getHeight() <= screen.detailsScrollBottom;
		}
		memberControls.clip(viewportTop(), screen.detailsScrollBottom);
		if (membershipButton != null) membershipButton.active &= membershipButton.getY() >= viewportTop()
			&& membershipButton.getY() + membershipButton.getHeight() <= screen.detailsScrollBottom;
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
		if (membershipVisible) PartyMembershipPrompt.render(graphics, screen.waypointListFont(),
			screen.detailsScrollLeft, membershipTop - scroll, screen.detailsScrollWidth);
		if (SharedFolderModeService.mode(screen.selected) != Mode.PARTY) {
			panel(graphics, advancedTop - scroll, advancedBottom - advancedTop, "Advanced");
		}
		panel(graphics, invitationsTop - scroll, invitationsBottom - invitationsTop, "Members");
		int rowY = invitationsTop + 30 - scroll;
		if (people.isEmpty()) graphics.drawString(screen.waypointListFont(), "No members yet. Use Invite to add players.",
			screen.detailsScrollLeft + 10, rowY, UiTheme.textMuted(), false);
		for (int index = 0; index < people.size(); index++) {
			var person = people.get(index);
			if (rowY + 34 >= viewportTop() && rowY < screen.detailsScrollBottom) {
				SharingPeopleRow.render(graphics, screen.waypointListFont(), screen.detailsScrollLeft + 10, rowY,
					Math.max(1, screen.detailsScrollWidth - 20), memberRowHeight() - 2,
					SharedFolderModeService.mode(screen.selected) == Mode.PARTY
						? PartyPeopleRoster.displayName(person.username(), com.wwaypoints.client.hoplite.HoplitePartyIntegration.partyMembers())
						: person.username(), person.role(),
					memberControls.hasVisibleControls(index), person.owner(), person.pending(),
					memberControls.reservedWidth(index), person.connected(), person.paid(),
					PartyMemberPresence.offlineLabel(person.offlineUntilMs(), System.currentTimeMillis()),
					SharedFolderModeService.mode(screen.selected) == Mode.PARTY);
			}
			rowY += memberRowHeight();
		}
	}

	private void updateWarpAction(boolean visible) {
		if (visible && warpAction == null) {
			warpAction = new PartyWarpAction(0, 0, 80, 20, screen::showStatusToast);
			screen.addWaypointWidget(warpAction.button);
		}
		if (warpAction == null) return;
		warpAction.button.visible = visible;
		warpAction.update();
		if (!visible && screen.closeButton != null) {
			// The normal action updater restores Invite/Delete, but Done otherwise
			// retains the narrower four-button width after selecting another item.
			screen.closeButton.setX(screen.windowLeft + screen.windowWidth - 16 - 80);
			screen.closeButton.setWidth(80);
		}
		if (!visible || screen.shareButton == null || screen.closeButton == null) return;
		int right = screen.windowLeft + screen.windowWidth - 16;
		PartyWarpFooterLayout layout = PartyWarpFooterLayout.create(right, right - screen.detailsLeft);
		AbstractWidget[] buttons = {warpAction.button, screen.shareButton, screen.deleteButton, screen.closeButton};
		int[] positions = {layout.warpX(), layout.inviteX(), layout.deleteX(), layout.doneX()};
		for (int i = 0; i < buttons.length; i++) {
			buttons[i].setX(positions[i]);
			buttons[i].setY(screen.shareButton.getY());
			buttons[i].setWidth(layout.buttonWidth());
			CompatWidget.setHeight(buttons[i], screen.shareButton.getHeight());
		}
	}

	boolean renderProfileTooltip(GuiGraphics graphics, int mouseX, int mouseY, int tooltipX, int tooltipY) {
		if (warpAction != null && warpAction.renderTooltip(graphics, mouseX, mouseY, tooltipX, tooltipY)) return true;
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
			screen.detailsScrollLeft + 10, y + 8, UiTheme.text(), false);
	}

	private void openInvitations() {
		if (!active()) return;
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

	private static boolean isUnstarted(Waypoint folder) {
		return SharedFolderDraftService.isDraft(folder)
			&& WaypointSharingService.get().sharedFolderFor(folder) == null;
	}
}
