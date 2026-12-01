package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.GuiCompat;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Consumer;

/** Compact, on-demand player suggestions inside shared-folder management. */
final class AvailablePlayerInviteList {
	private static final int ROW_HEIGHT = 34;
	private static final int ROW_GAP = 4;
	private static final int HEADER_HEIGHT = 18;
	private static final int MAX_VISIBLE_ROWS = 2;
	private List<String> players = List.of();
	private int x;
	private int y;
	private int width;
	private int scrollRow;
	private boolean dragging;
	private double grabOffset;

	int preferredHeight() {
		return HEADER_HEIGHT + visibleRows() * (ROW_HEIGHT + ROW_GAP) - ROW_GAP;
	}

	void setPlayers(List<String> usernames) {
		LinkedHashMap<String, String> unique = new LinkedHashMap<>();
		if (usernames != null) {
			for (String username : usernames) {
				if (username == null || username.isBlank()) continue;
				unique.putIfAbsent(username.toLowerCase(java.util.Locale.ROOT), username.trim());
			}
		}
		ArrayList<String> sorted = new ArrayList<>(unique.values());
		sorted.sort(String.CASE_INSENSITIVE_ORDER);
		players = List.copyOf(sorted);
		SharePlayerFace.preload(players);
		scrollRow = UiListViewport.clampScrollRow(scrollRow, players.size(), visibleRows());
	}

	void remove(String username) {
		if (username == null) return;
		setPlayers(players.stream().filter(player -> !player.equalsIgnoreCase(username)).toList());
	}

	void build(ScaledModalScreen screen, int x, int y, int width, boolean busy, Consumer<String> invite) {
		this.x = x;
		this.y = y;
		this.width = width;
		scrollRow = UiListViewport.clampScrollRow(scrollRow, players.size(), visibleRows());
		int end = Math.min(players.size(), scrollRow + visibleRows());
		for (int index = scrollRow; index < end; index++) {
			String username = players.get(index);
			int rowY = rowY(index - scrollRow);
			UiButton button = new UiButton(x + width - 72, rowY + 5, 64, 24,
				Component.literal("Invite"), () -> invite.accept(username), false, UiButton.Style.PRIMARY)
				.withLeadingIcon(SharingInvitationButton.OUTGOING_ICON);
			button.active = !busy;
			screen.addModalWidget(button);
		}
	}

	void render(GuiGraphics graphics, Font font, boolean discovering, boolean failed) {
		String heading = discovering ? "Available players · Loading…" : "Available players";
		graphics.drawString(font, heading, x, y, UiTheme.textMuted(), false);
		int end = Math.min(players.size(), scrollRow + visibleRows());
		for (int index = scrollRow; index < end; index++) {
			String username = players.get(index);
			int rowY = rowY(index - scrollRow);
			graphics.fill(x, rowY, x + width, rowY + ROW_HEIGHT, UiTheme.controlBgStrong());
			GuiCompat.renderOutline(graphics, x, rowY, width, ROW_HEIGHT, UiTheme.controlBorder());
			SharePlayerFace.render(graphics, username, x + 8, rowY + 5, 24);
			graphics.drawString(font, font.plainSubstrByWidth(username, Math.max(20, width - 130)),
				x + 42, rowY + (ROW_HEIGHT - font.lineHeight) / 2 + 1, UiTheme.text(), false);
		}
		if (players.isEmpty() && !discovering) {
			String message = failed ? "Player suggestions unavailable." : "No other players are available here.";
			graphics.drawString(font, message, x + 8, rowY(0) + 12, UiTheme.textMuted(), false);
		}
		UiListViewport.ScrollbarThumb thumb = thumb();
		if (thumb != null) {
			int top = rowY(0);
			int height = listHeight();
			graphics.fill(x + width - 3, top, x + width - 1, top + height, 0x503A4658);
			graphics.fill(x + width - 3, thumb.y(), x + width - 1, thumb.y() + thumb.height(), 0xFF718198);
		}
	}

	boolean scroll(double mouseX, double mouseY, double deltaY) {
		if (!UiListViewport.contains(mouseX, mouseY, x, rowY(0), width, listHeight())) return false;
		scrollRow = UiListViewport.scrollRowByWheel(scrollRow, deltaY, players.size(), visibleRows());
		return true;
	}

	boolean click(double mouseX, double mouseY) {
		if (!UiListViewport.scrollbarTrackContains(mouseX, mouseY, x + width - 3, rowY(0), listHeight(), 5)) return false;
		UiListViewport.ScrollbarThumb thumb = thumb();
		if (thumb == null) return false;
		grabOffset = mouseY >= thumb.y() && mouseY <= thumb.y() + thumb.height()
			? mouseY - thumb.y() : thumb.height() / 2.0;
		dragging = true;
		drag(mouseY);
		return true;
	}

	boolean drag(double mouseY) {
		if (!dragging) return false;
		scrollRow = UiListViewport.scrollRowForScrollbarClick(mouseY, grabOffset, rowY(0), listHeight(),
			visibleRows(), players.size(), 18);
		return true;
	}

	boolean release() {
		boolean consumed = dragging;
		dragging = false;
		return consumed;
	}

	private int rowY(int visibleIndex) {
		return y + HEADER_HEIGHT + visibleIndex * (ROW_HEIGHT + ROW_GAP);
	}

	private int listHeight() {
		return visibleRows() * (ROW_HEIGHT + ROW_GAP) - ROW_GAP;
	}

	private UiListViewport.ScrollbarThumb thumb() {
		return UiListViewport.scrollbarThumb(rowY(0), listHeight(), visibleRows(), players.size(), scrollRow, 18);
	}

	private int visibleRows() {
		return Math.min(MAX_VISIBLE_ROWS, Math.max(1, players.size()));
	}
}
