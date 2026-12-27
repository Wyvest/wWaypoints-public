package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.sharing.PartySyncService;
import com.wwaypoints.client.sharing.SharedFolderModeService;
import com.wwaypoints.client.sharing.WaypointSharingService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/** Invitation-only picker; the folder editor is the roster manager. */
final class FolderInviteScreen extends ScaledModalScreen {
	private final WaypointListScreen editor;
	private final Waypoint folder;
	private final ShareRecipientPicker picker = new ShareRecipientPicker();
	private final ShareRecipientRefresh recipientRefresh = new ShareRecipientRefresh();
	private boolean loaded, discovering, failed, busy;
	private String notice = "";
	private boolean inviteAllowed;
	FolderInviteScreen(WaypointListScreen editor, Waypoint folder) {
		super(editor, Component.literal("Invite Players"), 500, 360, 280);
		this.editor = editor;
		this.folder = folder;
		picker.directUsernameSubmit(this::sendUsername).partyFilters(SharedFolderModeService.mode(folder) == SharedFolderModeService.Mode.PARTY);
	}

	@Override protected int minimumLayoutWidth() { return 344; }
	@Override protected int minimumLayoutHeight() { return SharingUnavailableUi.minimumHeight(minimumPanelHeight + 24); }

	/** Read by the OneClient-native invite window. */
	WaypointListScreen editor() { return editor; }
	Waypoint folder() { return folder; }
	@Override protected void initModal() {
        if (SharingUnavailableUi.buildIfBlocked(this, "Send Invite", "You cannot invite players to shared or Party Folders while sharing is disabled.")) return;
		inviteAllowed = canInvite();
		int x = panelX + padding, width = panelWidth - padding * 2;
		int footer = panelY + panelHeight - padding - 24;
		picker.build(this, font, x, panelY + 58, width, footer - 32, true, busy || !inviteAllowed,
			discovering && !recipientRefresh.background(), failed, this::refresh, this::load);
		addModalWidget(new UiButton(x, footer, 80, 24, Component.literal("Done"), this::closeToParent));
		UiButton invite = new UiButton(x + width - 130, footer, 130, 24, Component.literal(busy ? "Inviting…" : "Send Invite"),
			this::send, true, UiButton.Style.PRIMARY).withLeadingIcon(SharingInvitationButton.OUTGOING_ICON);
		invite.active = inviteAllowed && !busy && !picker.selected().isEmpty();
		addModalWidget(invite);
		if (!loaded && !discovering) load();
	}
	private void load() {
		if (discovering || busy) return;
		recipientRefresh.started();
		discovering = true;
		var scope = SharedFolderModeService.mode(folder) == SharedFolderModeService.Mode.PARTY
			? ShareRecipientDiscovery.Scope.PARTY : ShareRecipientDiscovery.Scope.WORLD;
		ShareRecipientDiscovery.load(WaypointSharingService.get(), scope, loaded && !recipientRefresh.background(), result -> {
			boolean rebuild = recipientRefresh.finished(result);
			discovering = false;
			if (ShareRecipientDiscovery.superseded(result)) return;
			loaded = true;
			failed = !result.successful();
			if (result.successful()) {
				Set<String> existing = FolderPeoplePreview.rows(folder).stream()
					.map(row -> row.username().toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
				picker.setAvailable(result.value().stream().map(WaypointSharingService.Player::username)
					.filter(username -> !existing.contains(username.toLowerCase(Locale.ROOT))).toList());
			}
			if (rebuild && ScreenPopupHost.isActive(this)) refresh();
		});
	}
	private void send() {
		if (com.wwaypoints.client.sharing.SharingAvailability.blocked()) return;
		if (busy || !canInvite() || picker.selected().isEmpty()) return;
		busy = true;
		notice = "";
		List<String> selected = List.copyOf(picker.selected());
		AtomicInteger remaining = new AtomicInteger(selected.size());
		for (String username : selected) {
			java.util.function.Consumer<WaypointSharingService.Result<String>> done = result -> {
				if (!result.successful()) notice = result.error();
				if (remaining.decrementAndGet() == 0) {
					busy = false;
					picker.clear();
					if (notice.isBlank()) notice = "Invitations sent.";
					editor.requestRefresh();
					refresh();
				}
			};
			invite(username, done);
		}
		refresh();
	}
	private void sendUsername(String username) {
		if (com.wwaypoints.client.sharing.SharingAvailability.blocked()) return;
		if (busy || !canInvite()) return;
		busy = true;
		notice = "";
		invite(username, result -> {
			busy = false;
			notice = result.successful() ? result.value() : result.error();
			editor.requestRefresh();
			refresh();
		});
		refresh();
	}
	private void invite(String username, java.util.function.Consumer<WaypointSharingService.Result<String>> done) {
		if (com.wwaypoints.client.sharing.SharingAvailability.blocked()) return;
		if (SharedFolderModeService.mode(folder) == SharedFolderModeService.Mode.PARTY)
			PartySyncService.get().invite(username, done);
		else WaypointSharingService.get().invite(WaypointSharingService.get().sharedFolderFor(folder), username, done);
	}
	private void refresh() {
		Minecraft client = Minecraft.getInstance();
		if (client == null) return;
		client.execute(() -> {
			// A late result must not close a menu on another screen; reopening rebuilds this one.
			if (!ScreenPopupHost.isActive(this)) return;
			UiDropdown.closeAnyMenu();
			picker.rememberFocus();
			clearWidgets();
			initModal();
		});
	}
	private boolean canInvite() {
		return SharedFolderModeService.mode(folder) != SharedFolderModeService.Mode.PARTY
			|| com.wwaypoints.client.hoplite.HoplitePartyIntegration.canInviteLinkedParty();
	}
	@Override public void tick() {
		super.tick();
        if (com.wwaypoints.client.sharing.SharingAvailability.outdated()) return;
		recipientRefresh.tick(this, canInvite(), busy || discovering, this::load);
		if (inviteAllowed != canInvite()) refresh();
	}
	@Override protected void renderModalContent(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        if (SharingUnavailableUi.renderIfBlocked(this, graphics)) return;
		if (SharedFolderModeService.mode(folder) != SharedFolderModeService.Mode.PARTY)
			graphics.drawString(font, com.wwaypoints.client.sharing.SharedFolderItemLimits.SUMMARY,
				panelX + padding, panelY + 38, UiTheme.TEXT_MUTED, false);
		picker.render(graphics, font);
		String displayedNotice = notice.isBlank() ? recipientRefresh.error() : notice;
		if (displayedNotice.isBlank() && !picker.selected().isEmpty()) {
			int count = picker.selected().size();
			graphics.drawCenteredString(font, count + (count == 1 ? " player selected" : " players selected"),
				panelX + panelWidth / 2, panelY + panelHeight - 56, UiTheme.TEXT_MUTED);
		}
		if (!displayedNotice.isBlank()) graphics.drawString(font, displayedNotice, panelX + padding, panelY + panelHeight - 60, UiTheme.TEXT_MUTED, false);
	}
	@Override public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        if (com.wwaypoints.client.sharing.SharingAvailability.outdated()) return super.mouseClicked(event, doubleClick);
		if (event != null && event.button() == 0 && picker.click(event.x() / screenScale, event.y() / screenScale)) return true;
		return super.mouseClicked(event, doubleClick);
	}
	@Override public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dx, double dy) {
		if (event != null && event.button() == 0 && picker.drag(event.y() / screenScale)) return true;
		return super.mouseDragged(event, dx, dy);
	}
	@Override public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
		if (event != null && event.button() == 0 && picker.release()) return true;
		return super.mouseReleased(event);
	}

	@Override public boolean mouseScrolled(double x, double y,
		//? if >=1.20.2
		double dx,
		double dy) {
		if (picker.scroll(x / screenScale, y / screenScale, dy)) return true;
		//? if >=1.20.2 {
		return super.mouseScrolled(x, y, dx, dy);
		//?} else {
		/*return super.mouseScrolled(x, y, dy);
		*///?}
	}
}
