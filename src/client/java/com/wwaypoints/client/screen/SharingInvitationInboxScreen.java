package com.wwaypoints.client.screen;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.wwaypoints.client.sharing.WaypointSharingService;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Comparator;

final class SharingInvitationInboxScreen extends ScaledModalScreen {
	private static final int PAGE_SIZE = 4;
	private static final int ROW_HEIGHT = 50;
	private final WaypointSharingService sharing = WaypointSharingService.get();
	private final String dimensionKey;
	private List<WaypointSharingService.Invitation> pageItems = List.of();
	private int page;
	private String status = "";

	SharingInvitationInboxScreen(WaypointListScreen parent, String dimensionKey) {
		super(parent, Component.literal("Sharing Requests"), 420, 310, 250);
		this.dimensionKey = dimensionKey;
	}

	@Override
	protected void initModal() {
		List<WaypointSharingService.Invitation> all = sharing.invitations(dimensionKey).stream()
			.sorted(Comparator.comparing(WaypointSharingService.Invitation::incoming).reversed())
			.toList();
		int pages = Math.max(1, (all.size() + PAGE_SIZE - 1) / PAGE_SIZE);
		page = Math.max(0, Math.min(page, pages - 1));
		int from = Math.min(all.size(), page * PAGE_SIZE);
		pageItems = List.copyOf(all.subList(from, Math.min(all.size(), from + PAGE_SIZE)));
		int rowX = panelX + padding;
		int rowWidth = panelWidth - padding * 2;
		for (int index = 0; index < pageItems.size(); index++) {
			WaypointSharingService.Invitation invitation = pageItems.get(index);
			int y = panelY + 48 + index * (ROW_HEIGHT + 5);
			if (invitation.incoming()) {
				addModalWidget(new UiButton(rowX + rowWidth - 114, y + 15, 54, 22, Component.literal("Decline"),
					() -> respond(invitation, false)));
				addModalWidget(new UiButton(rowX + rowWidth - 56, y + 15, 56, 22, Component.literal("Accept"),
					() -> respond(invitation, true), true, UiButton.Style.PRIMARY));
			} else {
				addModalWidget(new UiButton(rowX + rowWidth - 70, y + 15, 70, 22, Component.literal("Cancel"),
					() -> cancel(invitation), true, UiButton.Style.DANGER));
			}
		}
		int footerY = panelY + panelHeight - padding - 20;
		if (pages > 1) {
			UiButton previous = new UiButton(panelX + padding, footerY, 70, 20, Component.literal("Previous"), () -> changePage(-1));
			previous.active = page > 0;
			addModalWidget(previous);
			UiButton next = new UiButton(panelX + padding + 74, footerY, 54, 20, Component.literal("Next"), () -> changePage(1));
			next.active = page + 1 < pages;
			addModalWidget(next);
		}
		addModalWidget(new UiButton(panelX + panelWidth - padding - 76, footerY, 76, 20,
			Component.literal("Close"), this::closeToParent));
	}

	@Override
	protected void renderModalContent(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		graphics.drawString(font, Component.literal("Incoming invitations, then outgoing requests"), panelX + padding, panelY + 31, UiTheme.TEXT_MUTED, false);
		if (pageItems.isEmpty()) {
			graphics.drawCenteredString(font, Component.literal("No pending invitations"), panelX + panelWidth / 2, panelY + 92, UiTheme.TEXT_MUTED);
		}
		for (int index = 0; index < pageItems.size(); index++) {
			WaypointSharingService.Invitation invitation = pageItems.get(index);
			int x = panelX + padding;
			int y = panelY + 48 + index * (ROW_HEIGHT + 5);
			graphics.fill(x, y, x + panelWidth - padding * 2, y + ROW_HEIGHT, 0x88171B22);
			com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, x, y, panelWidth - padding * 2, ROW_HEIGHT, 0x505B78A0);
			graphics.fill(x, y, x + 2, y + ROW_HEIGHT, accent(invitation.type()));
			graphics.drawString(font, Component.literal(title(invitation)), x + 9, y + 8, UiTheme.TEXT, false);
			graphics.drawString(font, Component.literal(summary(invitation)), x + 9, y + 27, UiTheme.TEXT_MUTED, false);
		}
		if (!status.isBlank()) graphics.drawCenteredString(font, Component.literal(status), panelX + panelWidth / 2,
			panelY + panelHeight - padding - 34, UiTheme.TEXT_MUTED);
	}

	private void respond(WaypointSharingService.Invitation invitation, boolean accept) {
		status = accept ? "Accepting..." : "Declining...";
		sharing.respondToInvitation(invitation, accept, result -> {
			status = result.successful() ? result.value() : result.error();
			init();
		});
	}

	private void cancel(WaypointSharingService.Invitation invitation) {
		status = "Cancelling...";
		sharing.cancelInvitation(invitation, result -> {
			status = result.successful() ? result.value() : result.error();
			init();
		});
	}

	private void changePage(int delta) { page += delta; init(); }

	private static String title(WaypointSharingService.Invitation invitation) {
		if (!invitation.incoming()) {
			return switch (invitation.type()) {
				case WAYPOINTS -> "Waypoints sent to " + invitation.recipient();
				case SHARED_FOLDER -> "Shared folder invite sent to " + invitation.recipient();
				case PARTY -> "Party invite sent to " + invitation.recipient();
			};
		}
		return switch (invitation.type()) {
			case WAYPOINTS -> invitation.sender() + " sent you waypoints";
			case SHARED_FOLDER -> invitation.sender() + " invited you to a shared folder";
			case PARTY -> invitation.sender() + " invited you to a Waypoints party";
		};
	}

	private static String summary(WaypointSharingService.Invitation invitation) {
		if (invitation.type() == WaypointSharingService.InvitationType.PARTY) return "Temporary waypoints that follow the party host";
		JsonObject payload = invitation.payload();
		JsonArray items = payload != null ? payload.getAsJsonArray("items") : null;
		int count = items != null ? items.size() : 0;
		String name = invitation.name();
		if ((name == null || name.isBlank()) && items != null && !items.isEmpty()) {
			JsonElement first = items.get(0);
			if (first.isJsonObject() && first.getAsJsonObject().has("name")) name = first.getAsJsonObject().get("name").getAsString();
		}
		String contents = count + (count == 1 ? " waypoint" : " waypoints");
		return name == null || name.isBlank() ? contents : name + " · " + contents;
	}

	private static int accent(WaypointSharingService.InvitationType type) {
		return switch (type) {
			case WAYPOINTS -> 0xFF58AFFF;
			case SHARED_FOLDER -> 0xFFA878FF;
			case PARTY -> 0xFFFFB84D;
		};
	}
}
