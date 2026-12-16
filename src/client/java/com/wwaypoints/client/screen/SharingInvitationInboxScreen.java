package com.wwaypoints.client.screen;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.wwaypoints.client.sharing.WaypointSharingService;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.Comparator;
import java.util.List;

final class SharingInvitationInboxScreen extends ScaledModalScreen {
	private static final Identifier SENT_ICON = com.wwaypoints.client.compat.CompatId.of(
		"wwaypoints", "textures/gui/icons/sharing_sent.png"
	);
	private static final int ROW_HEIGHT = 38;
	private static final int ROW_GAP = 4;
	private static final int ROW_STRIDE = ROW_HEIGHT + ROW_GAP;
	private static final int ICON_TILE_SIZE = 28;
	private static final int SCROLLBAR_WIDTH = 7;
	private static final int ACTION_RIGHT_INSET = 8;

	private final WaypointSharingService sharing = WaypointSharingService.get();
	private final String dimensionKey;
	private List<WaypointSharingService.Invitation> items = List.of();
	private int scrollRow;
	private int visibleRows;
	private int listX;
	private int listY;
	private int listWidth;
	private int listHeight;
	private boolean draggingScrollbar;
	private double scrollbarGrabOffset;
	private String status = "";

	SharingInvitationInboxScreen(WaypointListScreen parent, String dimensionKey) {
		super(parent, Component.literal("Sharing Requests"), 440, 338, 260);
		this.dimensionKey = dimensionKey;
	}

	@Override protected int minimumLayoutWidth() { return 344; }
	@Override protected int minimumLayoutHeight() { return SharingUnavailableUi.minimumHeight(minimumPanelHeight + 24); }
	/** Read by the OneClient-native window that replaces this screen. */
	String dimensionKey() { return dimensionKey; }

	@Override
	protected void initModal() {
        if (SharingUnavailableUi.buildIfBlocked(this, null, "Sharing requests cannot be accepted, declined or cancelled while sharing is disabled.")) return;
		items = sharing.invitations(dimensionKey).stream()
			.sorted(Comparator.comparing(WaypointSharingService.Invitation::incoming).reversed())
			.toList();

		int footerY = panelY + panelHeight - padding - 20;
		listX = panelX + padding;
		listY = panelY + 48;
		listWidth = panelWidth - padding * 2;
		int availableHeight = Math.max(ROW_HEIGHT, footerY - listY - 8);
		visibleRows = Math.max(1, (availableHeight + ROW_GAP) / ROW_STRIDE);
		listHeight = visibleRows * ROW_STRIDE - ROW_GAP;
		scrollRow = UiListViewport.clampScrollRow(scrollRow, items.size(), visibleRows);

		int rowWidth = listWidth - SCROLLBAR_WIDTH;
		int end = Math.min(items.size(), scrollRow + visibleRows);
		for (int index = scrollRow; index < end; index++) {
			WaypointSharingService.Invitation invitation = items.get(index);
			int y = listY + (index - scrollRow) * ROW_STRIDE;
			int actionRight = listX + rowWidth - ACTION_RIGHT_INSET;
			if (invitation.incoming()) {
				addModalWidget(new UiButton(actionRight - 114, y + 8, 54, 22, Component.literal("Decline"),
					() -> respond(invitation, false)));
				addModalWidget(new UiButton(actionRight - 56, y + 8, 56, 22, Component.literal("Accept"),
					() -> respond(invitation, true), true, UiButton.Style.PRIMARY));
			} else {
				addModalWidget(new UiButton(actionRight - 64, y + 8, 64, 22, Component.literal("Cancel"),
					() -> cancel(invitation), true, UiButton.Style.DANGER));
			}
		}

		addModalWidget(new UiButton(panelX + panelWidth - padding - 76, footerY, 76, 20,
			Component.literal("Close"), this::closeToParent));
	}

	@Override
	protected void renderModalContent(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        if (SharingUnavailableUi.renderIfBlocked(this, graphics)) return;
		renderCountBadge(graphics);
		String subtitle = status.isBlank() ? "Incoming invitations and outgoing requests" : status;
		graphics.drawString(font, Component.literal(fit(subtitle, panelWidth - padding * 2)),
			panelX + padding, panelY + 31, UiTheme.TEXT_MUTED, false);

		if (items.isEmpty()) {
			graphics.drawCenteredString(font, Component.literal("No pending sharing requests"),
				panelX + panelWidth / 2, listY + 42, UiTheme.TEXT_MUTED);
			return;
		}

		int rowWidth = listWidth - SCROLLBAR_WIDTH;
		int end = Math.min(items.size(), scrollRow + visibleRows);
		for (int index = scrollRow; index < end; index++) {
			WaypointSharingService.Invitation invitation = items.get(index);
			int y = listY + (index - scrollRow) * ROW_STRIDE;
			renderRow(graphics, invitation, listX, y, rowWidth);
		}
		renderScrollbar(graphics);
	}

	@Override
	public void tick() {
		super.tick();
        if (com.wwaypoints.client.sharing.SharingAvailability.outdated()) return;
		long now = System.currentTimeMillis();
		if (items.stream().anyMatch(invitation -> invitation.expired(now))) init();
	}

	private void renderCountBadge(GuiGraphics graphics) {
		if (items.isEmpty()) return;
		String count = items.size() > 99 ? "99+" : Integer.toString(items.size());
		int titleWidth = font.width(title);
		int width = Math.max(12, font.width(count) + 6);
		int x = panelX + panelWidth / 2 + titleWidth / 2 + 5;
		int y = panelY + 5;
		graphics.fill(x, y, x + width, y + 14, 0xC03A4658);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, x, y, width, 14, 0x806F829D);
		graphics.drawCenteredString(font, count, x + width / 2, y + 3, UiTheme.TEXT);
	}

	private void renderRow(GuiGraphics graphics, WaypointSharingService.Invitation invitation, int x, int y, int width) {
		int accent = invitation.incoming() ? 0xFF58AFFF : 0xFF69D485;
		graphics.fill(x, y, x + width, y + ROW_HEIGHT, 0x88171B22);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, x, y, width, ROW_HEIGHT, 0x505B78A0);
		graphics.fill(x, y, x + 2, y + ROW_HEIGHT, accent);

		int tileX = x + 7;
		int tileY = y + (ROW_HEIGHT - ICON_TILE_SIZE) / 2;
		graphics.fill(tileX, tileY, tileX + ICON_TILE_SIZE, tileY + ICON_TILE_SIZE,
			invitation.incoming() ? 0xA0203C50 : 0xA01D3D2A);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, tileX, tileY, ICON_TILE_SIZE, ICON_TILE_SIZE,
			invitation.incoming() ? 0x8067B7EF : 0x8073D889);
		if (invitation.incoming()) {
			renderPlayerFace(graphics, invitation.sender(), invitation.senderUuid(), tileX + 2, tileY + 2, 24);
		} else {
			com.wwaypoints.client.compat.GuiCompat.blit(graphics, SENT_ICON, tileX + 6, tileY + 6,
				0.0F, 0.0F, 16, 16, 16, 16, 0xFF7DE39A);
		}

		int actionWidth = (invitation.incoming() ? 122 : 72) + ACTION_RIGHT_INSET;
		int textX = tileX + ICON_TILE_SIZE + 8;
		int maxTextWidth = Math.max(20, x + width - actionWidth - textX);
		graphics.drawString(font, Component.literal(fit(title(invitation), maxTextWidth)), textX, y + 7, UiTheme.TEXT, false);
		String countdown = invitation.expiresAtEpochMs() > 0L
			? " \u00b7 " + invitation.secondsRemaining(System.currentTimeMillis()) + "s"
			: "";
		graphics.drawString(font, Component.literal(fit(summary(invitation) + countdown, maxTextWidth)), textX, y + 21, UiTheme.TEXT_MUTED, false);
	}

	private void renderPlayerFace(GuiGraphics graphics, String username, String senderUuid, int x, int y, int size) {
		SharePlayerFace.render(graphics, username, senderUuid, x, y, size);
	}
	private void renderScrollbar(GuiGraphics graphics) {
		UiListViewport.ScrollbarThumb thumb = UiListViewport.scrollbarThumb(
			listY, listHeight, visibleRows, items.size(), scrollRow, 18
		);
		if (thumb == null) return;
		int x = listX + listWidth - 3;
		graphics.fill(x, listY, x + 2, listY + listHeight, 0x503A4658);
		graphics.fill(x, thumb.y(), x + 2, thumb.y() + thumb.height(), 0xFF718198);
	}

	@Override
	public boolean mouseScrolled(
		double mouseX,
		double mouseY,
		//? if >=1.20.2
		double deltaX,
		double deltaY
	) {
		//? if <1.20.2
		//double deltaX = 0.0;
		double mx = mouseX / screenScale;
		double my = mouseY / screenScale;
		if (UiListViewport.contains(mx, my, listX, listY, listWidth, listHeight)) {
			int next = UiListViewport.scrollRowByWheel(scrollRow, deltaY, items.size(), visibleRows);
			if (next != scrollRow) {
				scrollRow = next;
				init();
			}
			return true;
		}
		//? if >=1.20.2 {
		return super.mouseScrolled(mouseX, mouseY, deltaX, deltaY);
		//?} else {
		/*return super.mouseScrolled(mouseX, mouseY, deltaY);
		*///?}
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        if (com.wwaypoints.client.sharing.SharingAvailability.outdated()) return super.mouseClicked(event, doubleClick);
		if (event != null && event.button() == 0
			&& handleScrollbarClick(event.x() / screenScale, event.y() / screenScale)) {
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
		if (event != null && event.button() == 0 && draggingScrollbar) {
			scrollbarDragTo(event.y() / screenScale);
			return true;
		}
		return super.mouseDragged(event, dragX, dragY);
	}

	@Override
	public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
		if (event != null && event.button() == 0 && draggingScrollbar) {
			draggingScrollbar = false;
			return true;
		}
		return super.mouseReleased(event);
	}

	private boolean handleScrollbarClick(double mouseX, double mouseY) {
		if (items.size() <= visibleRows) return false;
		int trackX = listX + listWidth - 3;
		if (!UiListViewport.scrollbarTrackContains(mouseX, mouseY, trackX, listY, listHeight, 5)) return false;
		UiListViewport.ScrollbarThumb thumb = UiListViewport.scrollbarThumb(
			listY, listHeight, visibleRows, items.size(), scrollRow, 18
		);
		if (thumb == null) return false;
		if (mouseY >= thumb.y() && mouseY <= thumb.y() + thumb.height()) {
			scrollbarGrabOffset = mouseY - thumb.y();
		} else {
			scrollbarGrabOffset = thumb.height() / 2.0;
			scrollbarDragTo(mouseY);
		}
		draggingScrollbar = true;
		return true;
	}

	private void scrollbarDragTo(double mouseY) {
		int next = UiListViewport.scrollRowForScrollbarClick(
			mouseY, scrollbarGrabOffset, listY, listHeight, visibleRows, items.size(), 18
		);
		if (next != scrollRow) {
			scrollRow = next;
			init();
		}
	}

	private void respond(WaypointSharingService.Invitation invitation, boolean accept) {
		if (com.wwaypoints.client.sharing.SharingAvailability.blocked()) return;
		status = accept ? "Accepting..." : "Declining...";
		sharing.respondToInvitation(invitation, accept, result -> {
			status = result.successful() ? result.value() : result.error();
			init();
		});
	}

	private void cancel(WaypointSharingService.Invitation invitation) {
		if (com.wwaypoints.client.sharing.SharingAvailability.blocked()) return;
		status = "Cancelling...";
		sharing.cancelInvitation(invitation, result -> {
			status = result.successful() ? result.value() : result.error();
			init();
		});
	}

	private String fit(String value, int maxWidth) {
		if (value == null) return "";
		if (font.width(value) <= maxWidth) return value;
		String suffix = "...";
		return font.plainSubstrByWidth(value, Math.max(0, maxWidth - font.width(suffix))) + suffix;
	}

	private static String title(WaypointSharingService.Invitation invitation) {
		if (!invitation.incoming()) {
			return switch (invitation.type()) {
				case WAYPOINTS -> "You sent waypoints to " + invitation.recipient();
				case SHARED_FOLDER -> "You invited " + invitation.recipient() + " to a shared folder";
				case PARTY -> "You invited " + invitation.recipient() + " to a Waypoints party";
			};
		}
		return switch (invitation.type()) {
			case WAYPOINTS -> invitation.sender() + " sent you waypoints";
			case SHARED_FOLDER -> invitation.sender() + " invited you to a shared folder";
			case PARTY -> invitation.sender() + " invited you to a Waypoints party";
		};
	}

	private static String summary(WaypointSharingService.Invitation invitation) {
		if (invitation.type() == WaypointSharingService.InvitationType.PARTY) return "Party folder";
		JsonObject payload = invitation.payload();
		JsonArray items = payload != null ? payload.getAsJsonArray("items") : null;
		int count = items != null ? items.size() : 0;
		String name = invitation.name();
		if ((name == null || name.isBlank()) && items != null && !items.isEmpty()) {
			JsonElement first = items.get(0);
			if (first.isJsonObject() && first.getAsJsonObject().has("name")) name = first.getAsJsonObject().get("name").getAsString();
		}
		String contents = count + (count == 1 ? " waypoint" : " waypoints");
		return name == null || name.isBlank() ? contents : name + " \u00b7 " + contents;
	}
}
