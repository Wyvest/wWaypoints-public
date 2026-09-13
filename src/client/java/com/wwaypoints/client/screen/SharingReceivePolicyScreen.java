package com.wwaypoints.client.screen;

import com.wwaypoints.client.sharing.SharingReceivePolicy;
import com.wwaypoints.client.sharing.SharingReceivePolicyService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/** Small account-wide editor; changes take effect only after the backend confirms Save. */
final class SharingReceivePolicyScreen extends ScaledModalScreen {
	private final SharingReceivePolicyService service = new SharingReceivePolicyService();
	private SharingReceivePolicy policy;
	private SharingReceivePolicy.Player result;
	private boolean started;
	private boolean busy;
	private boolean dirty;
	private String status = "Loading receive settings…";
	private String query = "";
	private int page;
	private int visibleRows;
	private EditBox search;
	private UiButton add;

	SharingReceivePolicyScreen(SettingsScreen parent) {
		super(parent, Component.literal("Whitelist / Blacklist"), 440, 374, 350);
	}

	@Override protected int minimumLayoutWidth() { return 464; }
	@Override protected int minimumLayoutHeight() { return 374; }

	@Override protected void initModal() {
		int x = panelX + padding;
		int w = panelWidth - padding * 2;
		int footer = panelY + panelHeight - padding - 20;
		if (policy != null) {
			addMode(x, panelY + 34, (w - 6) / 2, false);
			addMode(x + (w - 6) / 2 + 6, panelY + 34, (w - 6) / 2, true);
			search = addModalWidget(SearchEditBoxFactory.create(font, x, panelY + 119, w - 82, 22,
				Component.literal("Minecraft username")));
			search.setMaxLength(16);
			search.setValue(query);
			search.setResponder(value -> {
				query = value; result = null;
				if (add != null) add.visible = false;
			});
			search.active = !busy;
			button(x + w - 76, panelY + 119, 76, "Search", this::lookup, !busy);
			add = addModalWidget(new UiButton(x + w - 76, panelY + 147, 76, 20, Component.literal("Add"), this::addResult));
			add.visible = result != null;
			add.active = !busy && policy.players().size() < SharingReceivePolicy.MAX_PLAYERS;
			int listY = panelY + 184;
			visibleRows = Math.max(1, (footer - 46 - listY) / 26);
			int pages = Math.max(1, (policy.players().size() + visibleRows - 1) / visibleRows);
			page = Math.max(0, Math.min(page, pages - 1));
			int end = Math.min(policy.players().size(), (page + 1) * visibleRows);
			for (int i = page * visibleRows; i < end; i++) {
				var player = policy.players().get(i);
				button(x + w - 76, listY + (i % visibleRows) * 26, 76, "Remove", () -> {
					policy = policy.remove(player); dirty = true; status = "Unsaved changes"; init();
				}, !busy);
			}
			button(x, footer - 42, 64, "Previous", () -> { page--; init(); }, page > 0 && !busy);
			button(x + w - 64, footer - 42, 64, "Next", () -> { page++; init(); }, page + 1 < pages && !busy);
			button(x + w - 150, footer, 72, "Save", this::save, dirty && !busy);
		} else if (!busy && started) {
			button(x, footer, 76, "Retry", this::load, true);
		}
		button(x + w - 72, footer, 72, dirty ? "Cancel" : "Close", this::closeToParent, !busy);
		if (!started) { started = true; load(); }
	}

	private void button(int x, int y, int width, String text, Runnable action, boolean active) {
		UiButton button = addModalWidget(new UiButton(x, y, width, 20, Component.literal(text), action));
		button.active = active;
	}

	private void addMode(int x, int y, int width, boolean whitelist) {
		UiButton button = addModalWidget(new UiButton(x, y, width, 22,
			Component.literal(whitelist ? "Whitelist" : "Blacklist (default)"), () -> {
				policy = policy.withMode(whitelist); dirty = true; status = "Unsaved changes"; init();
			}, true, policy.whitelist() == whitelist ? UiButton.Style.PRIMARY : UiButton.Style.DEFAULT));
		button.active = !busy;
	}

	private void load() {
		request(service.load(), "Loading receive settings…", value -> {
			policy = value; dirty = false; status = "Settings apply to your Minecraft account.";
		});
	}

	private void lookup() {
		result = null;
		request(service.lookup(query.trim()), "Searching…", value -> {
			result = value;
			status = "Player found. Select Add to include them.";
		});
	}

	private void addResult() {
		if (result == null) return;
		SharingReceivePolicy updated = policy.add(result);
		if (updated == policy) status = "That player is already on the list.";
		else { policy = updated; dirty = true; status = "Unsaved changes"; }
		result = null;
		init();
	}

	private void save() {
		request(service.save(policy), "Saving…", value -> {
			policy = value; dirty = false; status = "Saved. Your receive rules are now active.";
			com.wwaypoints.client.sharing.WaypointSharingService.get().requestSync();
		});
	}

	private <T> void request(CompletableFuture<T> future, String pending, Consumer<T> success) {
		busy = true; status = pending; init();
		future.whenComplete((value, error) -> Minecraft.getInstance().execute(() -> {
			busy = false;
			if (error != null) status = SharingReceivePolicyService.errorMessage(error);
			else success.accept(value);
			if (ScreenPopupHost.isActive(this)) init();
		}));
	}

	@Override protected void renderModalContent(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		int x = panelX + padding;
		int w = panelWidth - padding * 2;
		if (policy != null) {
			line(graphics, policy.whitelist() ? "Only listed players can send to you." : "Listed players cannot send to you.", x, panelY + 64, w);
			line(graphics, "Applies to one-time sends and folder invitations.", x, panelY + 77, w);
			line(graphics, "You are hidden from sharing search for disallowed senders.", x, panelY + 90, w);
			line(graphics, "Hoplite parties: use the Party management setting.", x, panelY + 103, w);
			if (result != null) {
				SharePlayerFace.render(graphics, result.username(), result.uuid(), x, panelY + 149, 16);
				line(graphics, result.username(), x + 24, panelY + 153, w - 110);
			}
			line(graphics, (policy.whitelist() ? "Allowed players" : "Blocked players") + " · " + policy.players().size() + "/100", x, panelY + 172, w);
			int listY = panelY + 184;
			int end = Math.min(policy.players().size(), (page + 1) * visibleRows);
			for (int i = page * visibleRows; i < end; i++) {
				var player = policy.players().get(i);
				int y = listY + (i % visibleRows) * 26;
				SharePlayerFace.render(graphics, player.username(), player.uuid(), x, y + 2, 16);
				line(graphics, player.username(), x + 24, y + 6, w - 110);
			}
			if (policy.players().isEmpty()) line(graphics,
				policy.whitelist() ? "Nobody can send to you until you add players." : "No blocked players. Anyone can send to you.", x, listY + 6, w);
			int pages = Math.max(1, (policy.players().size() + visibleRows - 1) / visibleRows);
			graphics.drawCenteredString(font, (page + 1) + " / " + pages, panelX + panelWidth / 2,
				panelY + panelHeight - padding - 56, UiTheme.TEXT_MUTED);
		}
		line(graphics, status, x, panelY + panelHeight - padding - 34, w);
	}

	private void line(GuiGraphics graphics, String text, int x, int y, int width) {
		graphics.drawString(font, font.plainSubstrByWidth(text, width), x, y, UiTheme.TEXT_MUTED, false);
	}
}
