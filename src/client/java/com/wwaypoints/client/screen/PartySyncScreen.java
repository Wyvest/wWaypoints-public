package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.sharing.PartySyncService;
import com.wwaypoints.client.sharing.SharingAuthService;
import com.wwaypoints.client.sharing.WaypointSharingService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

final class PartySyncScreen extends ScaledModalScreen {
	private static final int PAGE_SIZE = 4;
	private static final int PLAYER_ROW_HEIGHT = 34;
	private static final int PLAYER_ROW_GAP = 4;
	private final Waypoint seed;
	private final PartySyncService party = PartySyncService.get();
	private final WaypointSharingService sharing = WaypointSharingService.get();
	private final Set<String> selectedPlayers = new LinkedHashSet<>();
	private List<WaypointSharingService.Player> players = List.of();
	private Mode mode;
	private boolean loading;
	private boolean playersLoaded;
	private boolean playerLoadFailed;
	private String notice = "";
	private int page;

	PartySyncScreen(Screen parent, Waypoint seed) {
		super(parent, Component.literal("Party Sync"), 420, 300, 250);
		this.seed = seed;
		this.mode = party.snapshot().present() ? Mode.MANAGE : Mode.CREATE;
	}

	@Override
	protected void initModal() {
		if (SharingAuthService.get().snapshot().status() != SharingAuthService.Status.SIGNED_IN) {
			addModalWidget(new UiButton(panelX + padding, panelY + 118, panelWidth - padding * 2, buttonHeight,
				Component.literal("Open Sharing Settings"), this::closeToParent, true, UiButton.Style.PRIMARY));
			addCloseButton();
			return;
		}
		if (mode == Mode.MANAGE && !party.snapshot().present()) mode = Mode.CREATE;
		switch (mode) {
			case CREATE -> {
				buildPlayerPicker(true);
				if (!playersLoaded && !loading) loadPlayers();
			}
			case INVITE -> {
				buildPlayerPicker(false);
				if (!playersLoaded && !loading) loadPlayers();
			}
			case MANAGE -> buildManage();
		}
	}

	@Override
	protected boolean renderPanelShadow() {
		return false;
	}

	private void buildPlayerPicker(boolean creating) {
		int x = panelX + padding;
		int width = panelWidth - padding * 2;
		int y = panelY + 82;
		int from = Math.min(page * PAGE_SIZE, players.size());
		int to = Math.min(from + PAGE_SIZE, players.size());
		for (int index = from; index < to; index++) {
			WaypointSharingService.Player player = players.get(index);
			SharePlayerRowButton row = new SharePlayerRowButton(
				x,
				y,
				width,
				PLAYER_ROW_HEIGHT,
				player.username(),
				() -> selectedPlayers.contains(player.username()),
				() -> choosePlayer(player, creating)
			);
			row.active = !loading;
			addModalWidget(row);
			y += PLAYER_ROW_HEIGHT + PLAYER_ROW_GAP;
		}
		if (!loading && players.isEmpty()) {
			UiButton empty = new UiButton(x, y, width, 24,
				Component.literal(playerLoadFailed
					? "Could not scan this world for party candidates"
					: "No signed-in party candidates are in this world"), () -> { });
			empty.active = false;
			addModalWidget(empty);
			y += 28;
			addModalWidget(new UiButton(x, y, width, 24, Component.literal("Retry player scan"), this::retryLoadPlayers,
				true, UiButton.Style.PRIMARY));
		}
		int footerY = panelY + panelHeight - padding - buttonHeight;
		addModalWidget(new UiButton(x, footerY, 72, buttonHeight, Component.literal("Back"), () -> {
			if (creating) closeToParent();
			else {
				mode = Mode.MANAGE;
				refresh();
			}
		}));
		if (page > 0) addModalWidget(new UiButton(x + 80, footerY, 58, buttonHeight,
			Component.literal("Prev"), () -> { page--; refresh(); }));
		if (to < players.size()) addModalWidget(new UiButton(x + 144, footerY, 58, buttonHeight,
			Component.literal("Next"), () -> { page++; refresh(); }));
		String actionLabel = creating ? startPartyLabel() : "Send Invite";
		UiButton action = new UiButton(panelX + panelWidth - padding - 112, footerY, 112, buttonHeight,
			Component.literal(actionLabel), creating ? this::startParty : this::inviteSelected,
			true, UiButton.Style.PRIMARY);
		action.active = !loading && (creating
			? SharingAuthService.get().snapshot().paid()
			: selectedPlayers.size() == 1);
		addModalWidget(action);
	}

	private void buildManage() {
		PartySyncService.Info current = party.snapshot();
		int x = panelX + padding;
		int width = panelWidth - padding * 2;
		int y = panelY + 82;
		if (current.owned()) {
			UiButton invite = new UiButton(x, y, width, 24, Component.literal("Invite Player"), () -> {
				mode = Mode.INVITE;
				selectedPlayers.clear();
				playersLoaded = false;
				players = List.of();
				page = 0;
				refresh();
			}, true, UiButton.Style.PRIMARY);
			invite.active = current.active() && !loading;
			addModalWidget(invite);
			y += 34;
		}
		List<String> members = current.members();
		int from = Math.min(page * 4, members.size());
		int to = Math.min(from + 4, members.size());
		for (int index = from; index < to; index++) {
			String username = members.get(index);
			boolean removable = current.owned();
			UiButton row = new UiButton(x, y, width, 24,
				Component.literal(username + (removable ? " · Remove" : "")),
				() -> confirmRemove(username), true, removable ? UiButton.Style.DANGER : UiButton.Style.DEFAULT);
			row.active = removable && !loading;
			addModalWidget(row);
			y += 28;
		}
		if (members.isEmpty()) {
			UiButton empty = new UiButton(x, y, width, 24, Component.literal("No other players are in this party"), () -> { });
			empty.active = false;
			addModalWidget(empty);
		}
		int footerY = panelY + panelHeight - padding - buttonHeight;
		addModalWidget(new UiButton(x, footerY, 72, buttonHeight, Component.literal("Done"), this::closeToParent));
		if (page > 0) addModalWidget(new UiButton(x + 80, footerY, 58, buttonHeight,
			Component.literal("Prev"), () -> { page--; refresh(); }));
		if (to < members.size()) addModalWidget(new UiButton(x + 144, footerY, 58, buttonHeight,
			Component.literal("Next"), () -> { page++; refresh(); }));
		String action = current.owned() ? "Disband Party" : "Leave Party";
		addModalWidget(new UiButton(panelX + panelWidth - padding - 112, footerY, 112, buttonHeight,
			Component.literal(action), this::confirmExit, true, UiButton.Style.DANGER));
	}

	private void choosePlayer(WaypointSharingService.Player player, boolean creating) {
		if (loading) return;
		if (creating) {
			if (!selectedPlayers.add(player.username())) selectedPlayers.remove(player.username());
		} else if (selectedPlayers.contains(player.username())) {
			selectedPlayers.clear();
		} else {
			selectedPlayers.clear();
			selectedPlayers.add(player.username());
		}
		refresh();
	}

	private void inviteSelected() {
		if (loading || selectedPlayers.size() != 1) return;
		String username = selectedPlayers.iterator().next();
		loading = true;
		notice = "Inviting " + username + "…";
		refresh();
		party.invite(username, result -> {
			loading = false;
			notice = result.successful() ? result.value() : result.error();
			if (result.successful()) {
				selectedPlayers.clear();
				mode = Mode.MANAGE;
			}
			refresh();
		});
	}

	private String startPartyLabel() {
		if (loading) return "Starting…";
		return selectedPlayers.isEmpty() ? "Start Party" : "Start Party (" + selectedPlayers.size() + ")";
	}

	private void startParty() {
		if (loading) return;
		loading = true;
		notice = "Starting Party Sync…";
		refresh();
		party.create(seed, new ArrayList<>(selectedPlayers), result -> {
			loading = false;
			notice = result.successful() ? result.value() : result.error();
			if (result.successful()) mode = Mode.MANAGE;
			if (parent instanceof WaypointListScreen list) list.requestRefresh();
			refresh();
		});
	}

	private void loadPlayers() {
		loading = true;
		playerLoadFailed = false;
		notice = "Checking this world…";
		refresh();
		sharing.loadPlayers(result -> {
			loading = false;
			playersLoaded = true;
			playerLoadFailed = !result.successful();
			if (result.successful()) {
				List<String> existing = party.snapshot().members();
				players = result.value().stream()
					.filter(player -> existing.stream().noneMatch(name -> name.equalsIgnoreCase(player.username())))
					.toList();
				notice = "";
			} else notice = result.error();
			refresh();
		});
	}

	private void retryLoadPlayers() {
		if (loading) return;
		playersLoaded = false;
		loadPlayers();
	}

	private void confirmRemove(String username) {
		ScreenPopupHost.open(this, new StyledConfirmPopupScreen(
			this,
			Component.literal("Remove " + username + "?"),
			Component.literal("They will immediately lose the transient party folder."),
			confirmed -> {
				if (!confirmed) return;
				loading = true;
				party.removeMember(username, result -> {
					loading = false;
					notice = result.successful() ? result.value() : result.error();
					refresh();
				});
			},
			Component.literal("Remove Player"),
			Component.literal("Keep Player")
		));
	}

	private void confirmExit() {
		PartySyncService.Info current = party.snapshot();
		boolean disband = current.owned();
		ScreenPopupHost.open(this, new StyledConfirmPopupScreen(
			this,
			Component.literal(disband ? "Disband Party?" : "Leave Party?"),
			Component.literal(disband
				? "The party roster and all transient party waypoints will be deleted."
				: "You will lose the transient party folder immediately."),
			confirmed -> {
				if (!confirmed) return;
				loading = true;
				ConsumerResult action = result -> {
					loading = false;
					notice = result.successful() ? result.value() : result.error();
					if (result.successful()) closeToParent();
					else refresh();
				};
				if (disband) party.disband(action::accept);
				else party.leave(action::accept);
			},
			Component.literal(disband ? "Disband Party" : "Leave Party"),
			Component.literal("Cancel")
		));
	}

	private void addCloseButton() {
		addModalWidget(new UiButton(panelX + panelWidth - padding - 90,
			panelY + panelHeight - padding - buttonHeight, 90, buttonHeight,
			Component.literal("Close"), this::closeToParent));
	}

	private void refresh() {
		Minecraft client = Minecraft.getInstance();
		if (client == null) return;
		client.execute(() -> {
			clearWidgets();
			initModal();
		});
	}

	@Override
	protected void renderModalContent(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		int textX = panelX + padding;
		int textWidth = panelWidth - padding * 2;
		PartySyncService.Info current = party.snapshot();
		String description = switch (mode) {
			case CREATE -> "Select players to invite. Party waypoints are discarded when the host changes worlds.";
			case INVITE -> "Select a signed-in player from this exact world.";
			case MANAGE -> statusDescription(current);
		};
		drawWrapped(graphics, description, textX, panelY + 42, textWidth, UiTheme.TEXT_MUTED, 3);
		if (!notice.isBlank()) drawWrapped(graphics, notice, textX, panelY + panelHeight - 50, textWidth - 128,
			notice.startsWith("Could") || notice.contains("required") ? 0xFFFF9A9A : UiTheme.TEXT_MUTED, 2);
	}

	private static String statusDescription(PartySyncService.Info current) {
		if (!current.present()) return "This party is no longer available.";
		return switch (current.status()) {
			case "active" -> current.owned()
				? "You are the host. Party waypoints are visible to members in this world."
				: "Host: " + current.owner() + " · Party waypoints are live in this world.";
			case "host_offline" -> "Host offline. Members are temporarily suspended; the party expires in "
				+ Math.max(0L, (current.graceSeconds() + 59L) / 60L) + " minutes.";
			default -> "The party is active, but its waypoints stay hidden until you join the host's world.";
		};
	}

	private void drawWrapped(GuiGraphics graphics, String value, int x, int y, int width, int color, int maxLines) {
		List<net.minecraft.util.FormattedCharSequence> lines = font.split(Component.literal(value), width);
		for (int index = 0; index < Math.min(lines.size(), maxLines); index++) {
			graphics.drawString(font, lines.get(index), x, y + index * (font.lineHeight + 2), color, false);
		}
	}

	private enum Mode {
		CREATE,
		INVITE,
		MANAGE
	}

	@FunctionalInterface
	private interface ConsumerResult {
		void accept(WaypointSharingService.Result<String> result);
	}
}
