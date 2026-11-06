package com.wwaypoints.client.screen;

import com.wwaypoints.client.sharing.SharingReceivePolicy;
import com.wwaypoints.client.sharing.SharingReceivePolicyService;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Account-wide receive-policy editor with optimistic, automatic backend saves. */
final class SharingReceivePolicyScreen extends ScaledModalScreen {
	private static final Identifier CLOSE_ICON = icon("close.png");
	private static final Identifier GROUP_ICON = icon("invite_group.png");
	private static final Identifier BLACKLIST_ICON = icon("invite_blacklist.png");
	private static final Identifier CHECK_ICON = icon("invite_check.png");
	private static final Identifier PLUS_ICON = icon("invite_plus.png");
	private static final Identifier INFO_ICON = icon("invite_info.png");
	private static final Identifier TRASH_ICON = icon("trash16.png");
	private static final int MODE_TOP = 68;
	private static final int MODE_HEIGHT = 48;
	private static final int INFO_TOP = 124;
	private static final int INFO_HEIGHT = 56;
	private static final int LIST_TOP = 188;
	private static final int ROW_HEIGHT = 36;
	private static final int ROW_STRIDE = 40;

	private final SharingReceivePolicyService service = new SharingReceivePolicyService();
	private SharingReceivePolicy policy;
	private boolean started;
	private boolean busy;
	private boolean dirty;
	private String status = "Loading invite settings…";
	private String query = "";
	private int scrollRow;
	private int visibleRows;
	private int listPanelY;
	private int listPanelHeight;
	private int listY;
	private int listHeight;
	private int listX;
	private int listWidth;
	private boolean draggingScrollbar;
	private double scrollbarGrabOffset;
	private final List<UiTextureIconButton> removeButtons = new ArrayList<>();
	private EditBox search;
	private UiButton add;

	SharingReceivePolicyScreen(SettingsScreen parent) {
		super(parent, Component.literal("Invite Settings"), 640, 500, 400);
		padding = 14;
	}

	@Override protected int minimumLayoutWidth() { return 500; }
	@Override protected int minimumLayoutHeight() { return 424; }
	@Override protected int modalHeaderBackground() { return modalPanelBackground(); }

	@Override
	protected void initModal() {
		removeButtons.clear();
		addModalWidget(new UiTextureButton(panelX + panelWidth - 22, panelY + 4, 16, 16,
			Component.literal("Close"), () -> CLOSE_ICON, 10, 3, this::closeToParent)
			.withIconTint(() -> UiTheme.TEXT_MUTED));
		int x = panelX + padding;
		int width = panelWidth - padding * 2;
		int statusY = panelY + panelHeight - 27;
		listPanelY = panelY + LIST_TOP;
		listPanelHeight = Math.max(92, statusY - 9 - listPanelY);

		if (policy != null) {
			int gap = 7;
			int modeWidth = (width - gap) / 2;
			addMode(x, panelY + MODE_TOP, modeWidth, false);
			addMode(x + modeWidth + gap, panelY + MODE_TOP, width - modeWidth - gap, true);

			listX = x + 8;
			listWidth = width - 16;
			int inputY = listPanelY + 8;
			int addWidth = 92;
			int inputGap = 8;
			search = addModalWidget(SearchEditBoxFactory.create(font, listX, inputY,
				listWidth - addWidth - inputGap, 32, Component.literal("Enter Minecraft username…")));
			search.setHint(Component.literal("Enter Minecraft username…"));
			search.setMaxLength(16);
			search.setValue(query);
			search.setResponder(value -> {
				query = value;
				if (add != null) add.active = canAdd();
			});
			search.active = !busy;
			add = addModalWidget(new UiButton(listX + listWidth - addWidth, inputY, addWidth, 32,
				Component.literal(busy ? "Working…" : "Add"), this::lookupAndAdd, true, UiButton.Style.PRIMARY)
				.withLeadingIcon(PLUS_ICON));
			add.active = canAdd();

			listY = inputY + 40;
			listHeight = Math.max(ROW_HEIGHT, listPanelY + listPanelHeight - 8 - listY);
			visibleRows = Math.max(1, listHeight / ROW_STRIDE);
			int maxScroll = Math.max(0, policy.players().size() - visibleRows);
			scrollRow = Math.max(0, Math.min(scrollRow, maxScroll));
			int end = Math.min(policy.players().size(), scrollRow + visibleRows);
			for (int index = scrollRow; index < end; index++) {
				SharingReceivePolicy.Player player = policy.players().get(index);
				int rowY = listY + (index - scrollRow) * ROW_STRIDE;
				UiTextureIconButton remove = new UiTextureIconButton(listX + listWidth - 36, rowY + 4,
					30, 28, Component.literal("Remove " + player.username()), () -> remove(player),
					TRASH_ICON, 0xFFFF5964, UiButton.Style.DANGER);
				remove.active = !busy;
				addModalWidget(remove);
				removeButtons.add(remove);
			}
			if (dirty && !busy) {
				addModalWidget(new UiButton(panelX + panelWidth - padding - 88, panelY + panelHeight - 31,
					88, 20, Component.literal("Retry save"), this::retrySave, true, UiButton.Style.PRIMARY));
			}
		} else if (!busy && started) {
			addModalWidget(new UiButton(panelX + panelWidth / 2 - 42, panelY + panelHeight / 2,
				84, 22, Component.literal("Retry load"), this::load, true, UiButton.Style.PRIMARY));
		}

		if (!started) {
			started = true;
			load();
		}
	}

	private void addMode(int x, int y, int width, boolean whitelist) {
		boolean selected = policy.whitelist() == whitelist;
		SharingPolicyModeButton button = new SharingPolicyModeButton(x, y, width, MODE_HEIGHT,
			Component.literal(whitelist ? "Whitelist" : "Blacklist"),
			Component.literal(whitelist ? "Only allow specific players" : "Block specific players"),
			whitelist ? CHECK_ICON : BLACKLIST_ICON, selected,
			() -> {
				if (!selected) persist(policy.withMode(whitelist));
			});
		button.active = !busy;
		addModalWidget(button);
	}

	private void load() {
		busy = true;
		status = "Loading invite settings…";
		init();
		service.load().whenComplete((value, error) -> Minecraft.getInstance().execute(() -> {
			busy = false;
			if (error != null) {
				status = SharingReceivePolicyService.errorMessage(error);
			} else {
				policy = value;
				dirty = false;
				status = "Changes are saved automatically";
			}
			refreshIfOpen();
		}));
	}

	private void lookupAndAdd() {
		if (!canAdd()) return;
		String requestedName = query.trim();
		busy = true;
		status = "Finding " + requestedName + "…";
		init();
		service.lookup(requestedName).whenComplete((player, error) -> Minecraft.getInstance().execute(() -> {
			if (error != null) {
				busy = false;
				status = SharingReceivePolicyService.errorMessage(error);
				refreshIfOpen();
				return;
			}
			SharingReceivePolicy updated = policy.add(player);
			if (updated == policy) {
				busy = false;
				status = player.username() + " is already on the list.";
				refreshIfOpen();
				return;
			}
			query = "";
			busy = false;
			persist(updated);
		}));
	}

	private void remove(SharingReceivePolicy.Player player) {
		persist(policy.remove(player));
	}

	private void retrySave() {
		persist(policy);
	}

	private void persist(SharingReceivePolicy updated) {
		policy = updated;
		dirty = true;
		busy = true;
		status = "Saving changes…";
		init();
		service.save(updated).whenComplete((saved, error) -> Minecraft.getInstance().execute(() -> {
			busy = false;
			if (error != null) {
				status = SharingReceivePolicyService.errorMessage(error);
			} else {
				policy = saved;
				dirty = false;
				status = "Changes are saved automatically";
				com.wwaypoints.client.sharing.WaypointSharingService.get().requestSync();
			}
			refreshIfOpen();
		}));
	}

	private boolean canAdd() {
		return policy != null && !busy && !query.trim().isEmpty()
			&& policy.players().size() < SharingReceivePolicy.MAX_PLAYERS;
	}

	private void refreshIfOpen() {
		if (ScreenPopupHost.isActive(this)) init();
	}

	@Override protected boolean submitOnEnter() { return true; }
	@Override protected void submitModal() { lookupAndAdd(); }

	@Override
	protected void renderModalHeaderTitle(GuiGraphics graphics) {
		int iconX = panelX + padding;
		int iconY = panelY + 17;
		com.wwaypoints.client.compat.GuiCompat.blit(graphics, GROUP_ICON, iconX, iconY,
			0.0F, 0.0F, 16, 16, 16, 16, 0xFFF2F5FA);
		graphics.drawString(font, title, iconX + 27, panelY + 12, UiTheme.TEXT, false);
		graphics.drawString(font, Component.literal("Control who can send you and your party invites."),
			iconX + 27, panelY + 29, UiTheme.TEXT_MUTED, false);
	}

	@Override
	protected void renderModalContent(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		if (policy == null) {
			graphics.drawCenteredString(font, Component.literal(status), panelX + panelWidth / 2,
				panelY + panelHeight / 2 - 18, UiTheme.TEXT_MUTED);
			return;
		}

		int x = panelX + padding;
		int width = panelWidth - padding * 2;
		drawCard(graphics, x, panelY + INFO_TOP, width, INFO_HEIGHT, 0x401A2026, 0x40586673);
		com.wwaypoints.client.compat.GuiCompat.blit(graphics, INFO_ICON, x + 13, panelY + INFO_TOP + 12,
			0.0F, 0.0F, 16, 16, 16, 16, 0xFF69B0FF);
		String heading = policy.whitelist()
			? "Only allowed players can send you invites."
			: "Blocked players cannot send you invites.";
		graphics.drawString(font, Component.literal(heading), x + 40, panelY + INFO_TOP + 9, UiTheme.TEXT, false);
		graphics.drawString(font, Component.literal(fit("Applies to one-time sends and folder invitations. You are hidden from sharing search for disallowed senders.",
				width - 52)),
			x + 40, panelY + INFO_TOP + 24, UiTheme.TEXT_MUTED, false);
		graphics.drawString(font, Component.literal("Hoplite parties: use the Party management setting."),
			x + 40, panelY + INFO_TOP + 39, UiTheme.TEXT_MUTED, false);

		drawCard(graphics, x, listPanelY, width, listPanelHeight, 0x30151A1F, 0x40515D69);
		int end = Math.min(policy.players().size(), scrollRow + visibleRows);
		for (int index = scrollRow; index < end; index++) {
			SharingReceivePolicy.Player player = policy.players().get(index);
			int rowY = listY + (index - scrollRow) * ROW_STRIDE;
			drawCard(graphics, listX, rowY, listWidth, ROW_HEIGHT, 0x45171C21, 0x304C5864);
			SharePlayerFace.render(graphics, player.username(), player.uuid(), listX + 7, rowY + 6, 24);
			graphics.drawString(font, Component.literal(player.username()), listX + 39, rowY + 14, UiTheme.TEXT, false);
		}
		if (policy.players().isEmpty()) {
			String empty = policy.whitelist()
				? "Nobody is allowed yet. Add a Minecraft username above."
				: "No blocked players. Anyone can send you an invite.";
			graphics.drawCenteredString(font, Component.literal(empty), panelX + panelWidth / 2,
				listY + Math.max(12, listHeight / 2 - 5), UiTheme.TEXT_MUTED);
		}
		renderScrollbar(graphics);
		renderStatus(graphics);
	}

	private void renderStatus(GuiGraphics graphics) {
		int y = panelY + panelHeight - 27;
		int color = busy ? 0xFFFFD479 : dirty ? 0xFFFF8B8B : 0xFF69DB93;
		Identifier icon = busy || dirty ? INFO_ICON : CHECK_ICON;
		com.wwaypoints.client.compat.GuiCompat.blit(graphics, icon, panelX + padding, y,
			0.0F, 0.0F, 16, 16, 16, 16, color);
		int maxWidth = panelWidth - padding * 2 - (dirty && !busy ? 112 : 24);
		graphics.drawString(font, Component.literal(fit(status, maxWidth)), panelX + padding + 23, y + 4, color, false);
	}

	@Override
	protected void renderScreenOverlay(GuiGraphics graphics, int mouseX, int mouseY) {
		for (UiTextureIconButton remove : removeButtons) {
			if (remove.visible && remove.isHovered()) {
				com.wwaypoints.client.compat.GuiCompat.tooltip(graphics, remove.getMessage(), mouseX, mouseY);
				return;
			}
		}
	}

	private void renderScrollbar(GuiGraphics graphics) {
		UiListViewport.ScrollbarThumb thumb = UiListViewport.scrollbarThumb(
			listY, listHeight, visibleRows, policy.players().size(), scrollRow, 18);
		if (thumb == null) return;
		int x = listX + listWidth - 3;
		graphics.fill(x, listY, x + 2, listY + listHeight, 0x503A4658);
		graphics.fill(x, thumb.y(), x + 2, thumb.y() + thumb.height(), 0xFF718198);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY,
		//? if >=1.20.2
		double deltaX,
		double deltaY) {
		//? if <1.20.2
		//double deltaX = 0.0;
		double x = mouseX / screenScale;
		double y = mouseY / screenScale;
		if (policy != null && UiListViewport.contains(x, y, listX, listY, listWidth, listHeight)) {
			int next = UiListViewport.scrollRowByWheel(scrollRow, deltaY, policy.players().size(), visibleRows);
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
		if (event != null && event.button() == 0
			&& handleScrollbarClick(event.x() / screenScale, event.y() / screenScale)) return true;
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
		if (policy == null || policy.players().size() <= visibleRows) return false;
		int trackX = listX + listWidth - 3;
		if (!UiListViewport.scrollbarTrackContains(mouseX, mouseY, trackX, listY, listHeight, 5)) return false;
		UiListViewport.ScrollbarThumb thumb = UiListViewport.scrollbarThumb(
			listY, listHeight, visibleRows, policy.players().size(), scrollRow, 18);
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
			mouseY, scrollbarGrabOffset, listY, listHeight, visibleRows, policy.players().size(), 18);
		if (next != scrollRow) {
			scrollRow = next;
			init();
		}
	}

	private static void drawCard(GuiGraphics graphics, int x, int y, int width, int height, int background, int border) {
		graphics.fill(x, y, x + width, y + height, background);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, x, y, width, height, border);
	}

	private String fit(String value, int maxWidth) {
		if (value == null || font.width(value) <= maxWidth) return value == null ? "" : value;
		String suffix = "…";
		return font.plainSubstrByWidth(value, Math.max(0, maxWidth - font.width(suffix))) + suffix;
	}

	private static Identifier icon(String name) {
		return com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/" + name);
	}
}
