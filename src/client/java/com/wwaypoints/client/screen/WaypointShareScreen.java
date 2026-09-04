package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointSharingCodec;
import com.wwaypoints.client.sharing.SharingAuthService;
import com.wwaypoints.client.sharing.PartySyncService;
import com.wwaypoints.client.sharing.WaypointSharingService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

final class WaypointShareScreen extends ScaledModalScreen {
	private static final int PAGE_SIZE = 5;
	private static final int PLAYER_ROW_HEIGHT = 34;
	private static final int PLAYER_ROW_GAP = 3;
	private static final int PLAYER_ROW_STRIDE = PLAYER_ROW_HEIGHT + PLAYER_ROW_GAP;
	private static final int PLAYER_SCROLLBAR_WIDTH = 8;
	private static final ResourceLocation SHARE_ICON = SharingInvitationButton.OUTGOING_ICON;
	private static final ResourceLocation SHARE_APPEARANCE_ICON = icon("apply_to_all.png");
	private static final ResourceLocation DEFAULT_APPEARANCE_ICON = icon("nav_global.png");
	private static final ResourceLocation CLOSE_ICON = icon("close.png");
	private final Waypoint waypoint;
	private final List<Waypoint> selection;
	private final WaypointSharingService sharing = WaypointSharingService.get();
	private final SharingAuthService auth = SharingAuthService.get();
	private final Set<String> selectedPlayers = new LinkedHashSet<>();
	private List<WaypointSharingService.Player> players = List.of();
	private List<String> members = List.of();
	private WaypointSharingService.SharedFolderInfo sharedFolder;
	private WaypointSharingCodec.AppearancePolicy appearancePolicy = WaypointSharingCodec.AppearancePolicy.SHARE_APPEARANCE;
	private Mode mode = Mode.ONE_TIME;
	private String owner = "";
	private String notice = "";
	private boolean loading;
	private boolean peopleLoaded;
	private boolean playersLoaded;
	private boolean playerLoadFailed;
	private int page;
	private String playerQuery = "";
	private EditBox playerSearch;
	private final List<SharePlayerRowButton> playerRows = new ArrayList<>();
	private UiButton sendButton;
	private int playerListX;
	private int playerListY;
	private int playerListWidth;
	private int playerListHeight;
	private int visiblePlayerRows;
	private int playerScrollRow;
	private boolean draggingPlayerScrollbar;
	private double playerScrollbarGrabOffset;

	WaypointShareScreen(Screen parent, Waypoint waypoint) {
		this(parent, waypoint != null ? List.of(waypoint) : List.of());
	}

	WaypointShareScreen(Screen parent, List<Waypoint> selection) {
		super(parent, Component.literal(
			selection != null && selection.size() == 1
				&& WaypointSharingService.get().sharedFolderFor(selection.get(0)) != null
				? "Shared Folder People" : "Share"
		), 500, 440, 320);
		this.selection = selection != null ? List.copyOf(selection) : List.of();
		this.waypoint = this.selection.size() == 1 ? this.selection.get(0) : null;
		this.sharedFolder = sharing.sharedFolderFor(waypoint);
		if (waypoint != null && waypoint.getType() == Waypoint.Type.FOLDER && sharedFolder != null) {
			mode = Mode.MANAGE;
		}
	}

	@Override
	protected void initModal() {
		SharingAuthService.Snapshot account = auth.snapshot();
		auth.ensureValidated(this::refresh);
		if (account.status() != SharingAuthService.Status.SIGNED_IN) {
			buildSignedOut(account);
			return;
		}
		switch (mode) {
			case HOME -> buildHome(account);
			case ONE_TIME -> {
				buildPlayerPicker(account);
				if (!playersLoaded && !loading) loadPlayers();
			}
			case CREATE_FOLDER, INVITE -> buildPlayerPicker(account);
			case MANAGE -> {
				buildManage(account);
				if (!peopleLoaded && !loading) loadPeople();
			}
		}
	}

	@Override
	protected boolean renderPanelShadow() {
		return false;
	}

	private void buildSignedOut(SharingAuthService.Snapshot account) {
		int y = panelY + 112;
		String label = switch (account.status()) {
			case CHECKING, STARTING -> "Verifying…";
			case WAITING -> "Waiting for browser";
			case ERROR -> "Try again";
			default -> "Verify Minecraft";
		};
		UiButton signIn = new UiButton(panelX + padding, y, panelWidth - padding * 2, buttonHeight, Component.literal(label), this::verifyMinecraft,
			true, UiButton.Style.PRIMARY);
		signIn.active = account.status() == SharingAuthService.Status.SIGNED_OUT || account.status() == SharingAuthService.Status.ERROR;
		addModalWidget(signIn);
		addCloseButton("Close");
		if (mode == Mode.ONE_TIME) addHeaderCloseButton();
	}

	private void buildHome(SharingAuthService.Snapshot account) {
		if (!account.paid()) appearancePolicy = WaypointSharingCodec.AppearancePolicy.SHARE_APPEARANCE;
		int x = panelX + padding;
		int width = panelWidth - padding * 2;
		int y = panelY + 74;
		addModalWidget(new UiButton(x, y, width, 28, Component.literal("One-time Share"), () -> openPlayers(Mode.ONE_TIME),
			true, UiButton.Style.PRIMARY));
		if (account.paid()) {
			int choiceY = y + 50;
			int choiceGap = 6;
			int choiceWidth = (width - choiceGap) / 2;
			addModalWidget(new UiButton(x, choiceY, choiceWidth, 24, Component.literal("Share appearance"),
				() -> selectAppearance(WaypointSharingCodec.AppearancePolicy.SHARE_APPEARANCE), true,
				appearancePolicy == WaypointSharingCodec.AppearancePolicy.SHARE_APPEARANCE ? UiButton.Style.PRIMARY : UiButton.Style.DEFAULT));
			addModalWidget(new UiButton(x + choiceWidth + choiceGap, choiceY, width - choiceWidth - choiceGap, 24,
				Component.literal("Use their defaults"),
				() -> selectAppearance(WaypointSharingCodec.AppearancePolicy.RECIPIENT_DEFAULTS), true,
				appearancePolicy == WaypointSharingCodec.AppearancePolicy.RECIPIENT_DEFAULTS ? UiButton.Style.PRIMARY : UiButton.Style.DEFAULT));
			y += 90;
		} else {
			y += 64;
		}
		String folderLabel = sharedFolder == null ? "Create Shared Folder" : "Manage Shared Folder";
		UiButton folder = new UiButton(x, y, width, 28, Component.literal(folderLabel), () -> {
			if (sharedFolder != null) {
				mode = Mode.MANAGE;
				refresh();
			} else if (account.paid()) {
				openPlayers(Mode.CREATE_FOLDER);
			} else {
				notice = "A paid plan is required to create shared folders.";
				refresh();
			}
		}, true, sharedFolder != null || account.paid() ? UiButton.Style.PRIMARY : UiButton.Style.DEFAULT);
		addModalWidget(folder);
		y += 38;
		PartySyncService.Info party = PartySyncService.get().snapshot();
		String partyLabel = party.present() ? "Manage Party Sync" : "Start Party Sync";
		UiButton partyButton = new UiButton(x, y, width, 28, Component.literal(partyLabel),
			() -> ScreenPopupHost.open(this, new PartySyncScreen(this, waypoint)), true,
			party.present() || account.paid() ? UiButton.Style.PRIMARY : UiButton.Style.DEFAULT);
		partyButton.active = party.present() || account.paid();
		addModalWidget(partyButton);
		addCloseButton("Done");
	}

	private void buildPlayerPicker(SharingAuthService.Snapshot account) {
		if (mode == Mode.ONE_TIME) {
			buildOneTimePlayerPicker();
			return;
		}
		int x = panelX + padding;
		int width = panelWidth - padding * 2;
		int y = panelY + 76;
		int from = Math.min(page * PAGE_SIZE, players.size());
		int to = Math.min(from + PAGE_SIZE, players.size());
		for (int index = from; index < to; index++) {
			WaypointSharingService.Player player = players.get(index);
			String plan = player.paid() ? "Paid" : "Free";
			String suffix = mode == Mode.CREATE_FOLDER && selectedPlayers.contains(player.username()) ? " · Selected"
				: mode == Mode.ONE_TIME ? "" : " · " + plan;
			UiButton row = new UiButton(x, y, width, 24, Component.literal(player.username() + suffix), () -> choosePlayer(player),
				mode != Mode.ONE_TIME, UiButton.Style.DEFAULT);
			row.active = !loading;
			addModalWidget(row);
			y += 28;
		}
		if (!loading && players.isEmpty()) {
			UiButton empty = new UiButton(x, y, width, 24, Component.literal(playerLoadFailed
				? "Could not scan this world for wWaypoints players"
				: "No wWaypoints players are in this world"), () -> { });
			empty.active = false;
			addModalWidget(empty);
			y += 28;
			addModalWidget(new UiButton(x, y, width, 24, Component.literal("Retry player scan"), this::retryLoadPlayers,
				true, UiButton.Style.PRIMARY));
		}
		int footerY = panelY + panelHeight - padding - buttonHeight;
		addModalWidget(new UiButton(x, footerY, 72, buttonHeight,
			Component.literal(mode == Mode.ONE_TIME ? "Close" : "Back"), () -> {
				if (mode == Mode.ONE_TIME) closeToParent();
				else {
					mode = sharedFolder != null && mode == Mode.INVITE ? Mode.MANAGE : Mode.HOME;
					refresh();
				}
			}));
		if (page > 0) addModalWidget(new UiButton(x + 80, footerY, 58, buttonHeight, Component.literal("Prev"), () -> { page--; refresh(); }));
		if (to < players.size()) addModalWidget(new UiButton(x + 144, footerY, 58, buttonHeight, Component.literal("Next"), () -> { page++; refresh(); }));
		if (mode == Mode.CREATE_FOLDER) {
			UiButton create = new UiButton(panelX + panelWidth - padding - 118, footerY, 118, buttonHeight,
				Component.literal(loading ? "Creating…" : "Create Folder"), this::createFolder, true, UiButton.Style.PRIMARY);
			create.active = !loading && !selectedPlayers.isEmpty() && account.paid();
			addModalWidget(create);
		}
	}

	private void buildOneTimePlayerPicker() {
		int x = panelX + padding;
		int width = panelWidth - padding * 2;
		int choiceY = panelY + 68;
		int labelWidth = 92;
		int choiceGap = 7;
		int choiceWidth = Math.min(154, (width - labelWidth - choiceGap) / 2);
		int choiceX = x + labelWidth;
		addModalWidget(new UiButton(choiceX, choiceY, choiceWidth, 28, Component.literal("Share appearance"),
			() -> selectAppearance(WaypointSharingCodec.AppearancePolicy.SHARE_APPEARANCE), true,
			appearancePolicy == WaypointSharingCodec.AppearancePolicy.SHARE_APPEARANCE ? UiButton.Style.PRIMARY : UiButton.Style.DEFAULT)
			.withLeadingIcon(SHARE_APPEARANCE_ICON));
		addModalWidget(new UiButton(choiceX + choiceWidth + choiceGap, choiceY, choiceWidth, 28,
			Component.literal("Use their defaults"),
			() -> selectAppearance(WaypointSharingCodec.AppearancePolicy.RECIPIENT_DEFAULTS), true,
			appearancePolicy == WaypointSharingCodec.AppearancePolicy.RECIPIENT_DEFAULTS ? UiButton.Style.PRIMARY : UiButton.Style.DEFAULT)
			.withLeadingIcon(DEFAULT_APPEARANCE_ICON));

		int searchY = panelY + 132;
		playerSearch = SearchEditBoxFactory.create(font, x, searchY, width, 25, Component.literal("Search players"));
		playerSearch.setHint(Component.literal("Search players…"));
		playerSearch.setValue(playerQuery);
		playerSearch.setResponder(value -> {
			playerQuery = value != null ? value : "";
			playerScrollRow = 0;
			updatePlayerRows();
		});
		addModalWidget(playerSearch);

		int footerY = panelY + panelHeight - padding - 24;
		playerListX = x;
		playerListY = searchY + 31;
		playerListWidth = width;
		playerListHeight = Math.max(PLAYER_ROW_HEIGHT, footerY - playerListY - 17);
		visiblePlayerRows = Math.max(1, (playerListHeight + PLAYER_ROW_GAP) / PLAYER_ROW_STRIDE);
		playerListHeight = visiblePlayerRows * PLAYER_ROW_STRIDE - PLAYER_ROW_GAP;
		playerRows.clear();
		int rowWidth = playerListWidth - PLAYER_SCROLLBAR_WIDTH;
		for (WaypointSharingService.Player player : players) {
			SharePlayerRowButton row = new SharePlayerRowButton(
				playerListX,
				playerListY,
				rowWidth,
				PLAYER_ROW_HEIGHT,
				player.username(),
				() -> selectedPlayers.contains(player.username()),
				() -> choosePlayer(player)
			);
			row.active = !loading;
			playerRows.add(row);
			addModalWidget(row);
		}
		updatePlayerRows();
		if (!loading && players.isEmpty() && playerLoadFailed) {
			addModalWidget(new UiButton(
				playerListX + (rowWidth - 120) / 2,
				playerListY + 34,
				120,
				22,
				Component.literal("Retry player scan"),
				this::retryLoadPlayers,
				true,
				UiButton.Style.PRIMARY
			));
		}

		addModalWidget(new UiButton(x, footerY, 84, 24, Component.literal("Close"), this::closeToParent));
		sendButton = new UiButton(panelX + panelWidth - padding - 150, footerY, 150, 24,
			Component.literal(sendButtonLabel()), this::sendSelectedPlayers, true, UiButton.Style.PRIMARY)
			.withLeadingIcon(SHARE_ICON);
		sendButton.active = !loading && !selectedPlayers.isEmpty();
		addModalWidget(sendButton);
		addHeaderCloseButton();
	}

	private void buildManage(SharingAuthService.Snapshot account) {
		int x = panelX + padding;
		int width = panelWidth - padding * 2;
		int y = panelY + 80;
		if (sharedFolder != null && sharedFolder.owned() && account.paid()) {
			addModalWidget(new UiButton(x, y, width, 24, Component.literal("Add Player"), () -> openPlayers(Mode.INVITE),
				true, UiButton.Style.PRIMARY));
		}
		y += 34;
		int from = Math.min(page * 4, members.size());
		int to = Math.min(from + 4, members.size());
		for (int index = from; index < to; index++) {
			String username = members.get(index);
			boolean removable = sharedFolder != null && sharedFolder.owned() && account.paid();
			UiButton row = new UiButton(x, y, width, 24,
				Component.literal(username + (removable ? " · Remove" : "")),
				() -> confirmRemoveMember(username), true, removable ? UiButton.Style.DANGER : UiButton.Style.DEFAULT);
			row.active = removable && !loading;
			addModalWidget(row);
			y += 28;
		}
		if (!loading && members.isEmpty()) {
			UiButton empty = new UiButton(x, y, width, 24, Component.literal("No other players are in this folder"), () -> { });
			empty.active = false;
			addModalWidget(empty);
		}
		int footerY = panelY + panelHeight - padding - buttonHeight;
		addModalWidget(new UiButton(x, footerY, 72, buttonHeight, Component.literal("Done"), this::closeToParent));
		if (page > 0) addModalWidget(new UiButton(x + 80, footerY, 58, buttonHeight, Component.literal("Prev"), () -> { page--; refresh(); }));
		if (to < members.size()) addModalWidget(new UiButton(x + 144, footerY, 58, buttonHeight, Component.literal("Next"), () -> { page++; refresh(); }));
		if (sharedFolder != null && sharedFolder.owned()) {
			UiButton stop = new UiButton(panelX + panelWidth - padding - 112, footerY, 112, buttonHeight,
				Component.literal("Stop Sharing"), this::confirmStopSharing, true, UiButton.Style.DANGER);
			stop.active = !loading;
			addModalWidget(stop);
		}
	}

	private void choosePlayer(WaypointSharingService.Player player) {
		if (loading) return;
		if (mode == Mode.ONE_TIME) {
			if (!selectedPlayers.add(player.username())) selectedPlayers.remove(player.username());
			updateSendButtonState();
			return;
		}
		if (mode == Mode.INVITE) {
			loading = true;
			notice = "Inviting " + player.username() + "…";
			refresh();
			sharing.invite(sharedFolder, player.username(), result -> {
				loading = false;
				notice = result.successful() ? result.value() : result.error();
				mode = Mode.MANAGE;
				if (result.successful()) {
					peopleLoaded = false;
					page = 0;
				}
				refresh();
			});
			return;
		}
		if (!selectedPlayers.add(player.username())) selectedPlayers.remove(player.username());
		refresh();
	}

	private void sendSelectedPlayers() {
		if (loading || selectedPlayers.isEmpty()) return;
		List<String> recipients = List.copyOf(selectedPlayers);
		loading = true;
		notice = recipients.size() == 1
			? "Sending to " + recipients.get(0) + "…"
			: "Sending to " + recipients.size() + " players…";
		refresh();
		AtomicInteger remaining = new AtomicInteger(recipients.size());
		AtomicInteger successful = new AtomicInteger();
		List<String> failures = java.util.Collections.synchronizedList(new ArrayList<>());
		for (String username : recipients) {
			sharing.sendOneTime(selection, username, appearancePolicy, result -> {
				if (result.successful()) successful.incrementAndGet();
				else failures.add(username + ": " + result.error());
				if (remaining.decrementAndGet() == 0) finishMultiShare(recipients.size(), successful.get(), failures);
			});
		}
	}

	private void finishMultiShare(int total, int successful, List<String> failures) {
		loading = false;
		if (successful == total) {
			notice = total == 1 ? "Waypoint sent." : "Sent to " + total + " players.";
		} else if (successful > 0) {
			notice = "Sent to " + successful + " of " + total + " players. " + failures.get(0);
		} else {
			notice = failures.isEmpty() ? "Could not send the selection." : failures.get(0);
		}
		refresh();
	}

	private String sendButtonLabel() {
		if (loading) return "Sending…";
		int count = selectedPlayers.size();
		return count > 1 ? "Share with " + count : "Share";
	}

	private void updateSendButtonState() {
		if (sendButton == null) return;
		sendButton.active = !loading && !selectedPlayers.isEmpty();
		sendButton.setMessage(Component.literal(sendButtonLabel()));
	}

	private List<WaypointSharingService.Player> filteredPlayers() {
		String query = playerQuery == null ? "" : playerQuery.strip().toLowerCase(Locale.ROOT);
		if (query.isEmpty()) return players;
		return players.stream()
			.filter(player -> player.username().toLowerCase(Locale.ROOT).contains(query))
			.toList();
	}

	private void updatePlayerRows() {
		if (mode != Mode.ONE_TIME || playerRows.isEmpty()) return;
		List<WaypointSharingService.Player> filtered = filteredPlayers();
		playerScrollRow = UiListViewport.clampScrollRow(playerScrollRow, filtered.size(), visiblePlayerRows);
		Set<String> visibleNames = new LinkedHashSet<>();
		int end = Math.min(filtered.size(), playerScrollRow + visiblePlayerRows);
		for (int index = playerScrollRow; index < end; index++) {
			visibleNames.add(filtered.get(index).username());
		}
		int visibleIndex = 0;
		for (SharePlayerRowButton row : playerRows) {
			String username = row.getMessage().getString();
			boolean visible = visibleNames.contains(username);
			row.visible = visible;
			if (visible) {
				row.setY(playerListY + visibleIndex * PLAYER_ROW_STRIDE);
				visibleIndex++;
			}
		}
	}

	private void createFolder() {
		if (loading || selectedPlayers.isEmpty()) return;
		loading = true;
		notice = "Creating Shared Folder…";
		refresh();
		sharing.createSharedFolder(waypoint, new ArrayList<>(selectedPlayers), appearancePolicy, result -> {
			finishAction(result, Mode.HOME);
			sharedFolder = sharing.sharedFolderFor(waypoint);
			if (parent instanceof WaypointListScreen list) list.requestRefresh();
		});
	}

	private void selectAppearance(WaypointSharingCodec.AppearancePolicy policy) {
		appearancePolicy = policy != null ? policy : WaypointSharingCodec.AppearancePolicy.SHARE_APPEARANCE;
		refresh();
	}

	private void confirmStopSharing() {
		ScreenPopupHost.open(this, new StyledConfirmPopupScreen(
			this,
			Component.literal("Stop Sharing"),
			Component.literal("Everyone keeps a local copy, but this folder will stop syncing and will be removed from the backend."),
			confirmed -> {
				if (!confirmed) return;
				loading = true;
				sharing.stopSharing(sharedFolder, result -> {
					finishAction(result, Mode.HOME);
					if (result.successful()) {
						sharedFolder = null;
						if (parent instanceof WaypointListScreen list) list.requestRefresh();
						closeToParent();
					}
				});
			},
			Component.literal("Stop Sharing"),
			Component.literal("Keep Sharing")
		));
	}

	private void openPlayers(Mode nextMode) {
		mode = nextMode;
		page = 0;
		players = List.of();
		loadPlayers();
	}

	private void loadPlayers() {
		Mode requestedMode = mode;
		loading = true;
		playerLoadFailed = false;
		notice = "Checking who is in this world…";
		refresh();
		sharing.loadPlayers(result -> finishPlayerLoad(requestedMode, result));
	}

	private void retryLoadPlayers() {
		if (loading) return;
		page = 0;
		playerScrollRow = 0;
		playersLoaded = false;
		loading = true;
		playerLoadFailed = false;
		notice = "Checking who is in this world…";
		refresh();
		Mode requestedMode = mode;
		sharing.reloadPlayers(result -> finishPlayerLoad(requestedMode, result));
	}

	private void finishPlayerLoad(
		Mode requestedMode,
		WaypointSharingService.Result<List<WaypointSharingService.Player>> result
	) {
		loading = false;
		playersLoaded = true;
		playerLoadFailed = !result.successful();
		if (result.successful()) {
			players = requestedMode == Mode.INVITE
				? result.value().stream().filter(player -> members.stream().noneMatch(member -> member.equalsIgnoreCase(player.username()))).toList()
				: result.value();
			notice = players.isEmpty() ? "Other players must be signed in to wWaypoints on this world." : "";
		} else {
			notice = result.error();
		}
		refresh();
	}

	private void loadPeople() {
		if (sharedFolder == null) return;
		loading = true;
		notice = "Loading folder people…";
		refresh();
		sharing.loadFolderPeople(sharedFolder, result -> {
			loading = false;
			peopleLoaded = result.successful();
			if (result.successful()) {
				owner = result.value().owner();
				members = result.value().members();
				notice = "";
			} else {
				notice = result.error();
			}
			refresh();
		});
	}

	private void confirmRemoveMember(String username) {
		ScreenPopupHost.open(this, new StyledConfirmPopupScreen(
			this,
			Component.literal("Remove " + username + "?"),
			Component.literal("They will keep a local copy, but will no longer receive shared-folder updates."),
			confirmed -> {
				if (!confirmed) return;
				loading = true;
				notice = "Removing " + username + "…";
				refresh();
				sharing.removeMember(sharedFolder, username, result -> {
					loading = false;
					notice = result.successful() ? result.value() : result.error();
					if (result.successful()) {
						members = members.stream().filter(member -> !member.equalsIgnoreCase(username)).toList();
						page = Math.min(page, Math.max(0, (members.size() - 1) / 4));
					}
					refresh();
				});
			},
			Component.literal("Remove Player"),
			Component.literal("Keep Player")
		));
	}

	static void confirmStopSharing(Screen parent, Waypoint waypoint, Runnable onSuccess) {
		WaypointSharingService sharing = WaypointSharingService.get();
		WaypointSharingService.SharedFolderInfo folder = sharing.sharedFolderFor(waypoint);
		if (folder == null || !folder.owned()) return;
		ScreenPopupHost.open(parent, new StyledConfirmPopupScreen(
			parent,
			Component.literal("Stop Sharing"),
			Component.literal("Everyone keeps a local copy, but this folder will stop syncing and will be removed from the backend."),
			confirmed -> {
				if (!confirmed) return;
				sharing.stopSharing(folder, result -> {
					WaypointsClient.toast(result.successful() ? result.value() : result.error());
					if (result.successful() && onSuccess != null) onSuccess.run();
				});
			},
			Component.literal("Stop Sharing"),
			Component.literal("Keep Sharing")
		));
	}

	private void finishAction(WaypointSharingService.Result<String> result, Mode successMode) {
		loading = false;
		notice = result.successful() ? result.value() : result.error();
		if (result.successful()) mode = successMode;
		refresh();
	}

	private void verifyMinecraft() {
		auth.retryMinecraftAuthentication(this::refresh);
		refresh();
	}

	private void addCloseButton(String label) {
		addModalWidget(new UiButton(panelX + panelWidth - padding - 90, panelY + panelHeight - padding - buttonHeight,
			90, buttonHeight, Component.literal(label), mode == Mode.HOME ? this::closeToParent : () -> { mode = Mode.HOME; refresh(); }));
	}

	private void addHeaderCloseButton() {
		addModalWidget(new UiTextureButton(
			panelX + panelWidth - 22,
			panelY + 4,
			16,
			16,
			Component.literal("Close"),
			() -> CLOSE_ICON,
			10,
			3,
			this::closeToParent
		).withIconTint(() -> UiTheme.TEXT_MUTED));
	}

	@Override
	protected boolean submitOnEnter() {
		return mode == Mode.ONE_TIME && !selectedPlayers.isEmpty() && !loading;
	}

	@Override
	protected void submitModal() {
		if (mode == Mode.ONE_TIME) sendSelectedPlayers();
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
	protected void renderModalHeaderTitle(GuiGraphics graphics) {
		if (mode != Mode.ONE_TIME) {
			super.renderModalHeaderTitle(graphics);
			return;
		}
		int iconX = panelX + padding;
		int iconY = panelY + 4;
		com.wwaypoints.client.compat.GuiCompat.blit(
			graphics, SHARE_ICON, iconX, iconY, 0.0F, 0.0F, 16, 16, 16, 16, 0xFF5EA4FF
		);
		graphics.drawString(font, Component.literal("Share"), iconX + 22, panelY + 8, UiTheme.TEXT, false);
	}

	@Override
	protected void renderModalContent(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		SharingAuthService.Snapshot account = auth.snapshot();
		int textX = panelX + padding;
		int textWidth = panelWidth - padding * 2;
		if (account.status() != SharingAuthService.Status.SIGNED_IN) {
			drawWrapped(graphics, account.message(), textX, panelY + 48, textWidth, UiTheme.TEXT_MUTED, 4);
			return;
		}
		if (mode == Mode.ONE_TIME) {
			renderOneTimeContent(graphics);
			return;
		}
		String description = switch (mode) {
			case HOME -> "Send once, synchronize a durable folder, or start an ephemeral party.";
			case ONE_TIME -> selection.size() == 1
				? "Choose how it looks, then send it to a player."
				: "Share " + selection.size() + " selected items with a player.";
			case CREATE_FOLDER -> "Choose the players who should receive and edit this folder.";
			case INVITE -> "Choose one player to invite to this shared folder.";
			case MANAGE -> sharedFolder != null && sharedFolder.owned()
				? (owner.isBlank() ? "Manage who receives updates from this folder." : "Owner: " + owner + " · Manage who receives updates.")
				: "This folder is synchronized. Only its owner can invite players or stop sharing.";
		};
		drawWrapped(graphics, description, textX, panelY + 38, textWidth, UiTheme.TEXT_MUTED, 2);
		if (mode == Mode.ONE_TIME) {
			graphics.drawString(font, "Appearance", textX, panelY + 62, UiTheme.TEXT_MUTED, false);
			graphics.drawString(font, "Players in this world", textX, panelY + 104, UiTheme.TEXT_MUTED, false);
		}
		if (mode == Mode.HOME && account.paid()) {
			graphics.drawString(font, "Waypoint appearance", textX, panelY + 108, UiTheme.TEXT_MUTED, false);
		}
		if (!notice.isBlank()) drawWrapped(graphics, notice, textX, panelY + panelHeight - 50, textWidth - 128,
			notice.startsWith("Could") || notice.contains("required") || notice.contains("maximum") ? 0xFFFF9A9A : UiTheme.TEXT_MUTED, 2);
	}

	private void renderOneTimeContent(GuiGraphics graphics) {
		int x = panelX + padding;
		int width = panelWidth - padding * 2;
		String description = selection.size() == 1
			? "Choose how it looks, then send it to one or more players."
			: "Choose how " + selection.size() + " items look, then send them to players.";
		graphics.drawString(font, Component.literal(description), x, panelY + 38, UiTheme.TEXT_MUTED, false);
		graphics.drawString(font, Component.literal("Appearance"), x, panelY + 78, UiTheme.TEXT_MUTED, false);
		graphics.hLine(x, x + width - 1, panelY + 108, UiTheme.PANEL_BORDER);
		graphics.drawString(font, Component.literal("Players in this world"), x, panelY + 116, UiTheme.TEXT, false);

		List<WaypointSharingService.Player> filtered = filteredPlayers();
		if (loading || filtered.isEmpty()) {
			String message;
			if (loading) message = "Checking who is in this world…";
			else if (!playerQuery.isBlank()) message = "No players match your search";
			else if (playerLoadFailed) message = "Could not scan this world for wWaypoints players";
			else message = "No wWaypoints players are in this world";
			graphics.drawCenteredString(font, Component.literal(message),
				playerListX + (playerListWidth - PLAYER_SCROLLBAR_WIDTH) / 2, playerListY + 18, UiTheme.TEXT_MUTED);
		}
		renderPlayerScrollbar(graphics, filtered.size());
		int footerLineY = panelY + panelHeight - padding - 32;
		graphics.hLine(x, x + width - 1, footerLineY, UiTheme.PANEL_BORDER);
		if (!notice.isBlank() && !loading) {
			graphics.drawString(font, Component.literal(fit(notice, width - 250)), x + 92,
				panelY + panelHeight - padding - 18, UiTheme.TEXT_MUTED, false);
		}
	}

	private void renderPlayerScrollbar(GuiGraphics graphics, int itemCount) {
		UiListViewport.ScrollbarThumb thumb = UiListViewport.scrollbarThumb(
			playerListY, playerListHeight, visiblePlayerRows, itemCount, playerScrollRow, 18
		);
		if (thumb == null) return;
		int x = playerListX + playerListWidth - 3;
		graphics.fill(x, playerListY, x + 2, playerListY + playerListHeight, 0x503A4658);
		graphics.fill(x, thumb.y(), x + 2, thumb.y() + thumb.height(), 0xFF718198);
	}

	private String fit(String value, int maxWidth) {
		String safe = value != null ? value : "";
		if (font.width(safe) <= maxWidth) return safe;
		String ellipsis = "…";
		return maxWidth <= font.width(ellipsis) ? ellipsis : font.plainSubstrByWidth(safe, maxWidth - font.width(ellipsis)) + ellipsis;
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
		double scaledX = mouseX / screenScale;
		double scaledY = mouseY / screenScale;
		if (mode == Mode.ONE_TIME && UiListViewport.contains(
			scaledX, scaledY, playerListX, playerListY, playerListWidth, playerListHeight
		)) {
			List<WaypointSharingService.Player> filtered = filteredPlayers();
			int next = UiListViewport.scrollRowByWheel(playerScrollRow, deltaY, filtered.size(), visiblePlayerRows);
			if (next != playerScrollRow) {
				playerScrollRow = next;
				updatePlayerRows();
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
		if (event != null && event.button() == 0 && mode == Mode.ONE_TIME
			&& handlePlayerScrollbarClick(event.x() / screenScale, event.y() / screenScale)) {
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
		if (event != null && event.button() == 0 && draggingPlayerScrollbar) {
			dragPlayerScrollbarTo(event.y() / screenScale);
			return true;
		}
		return super.mouseDragged(event, dragX, dragY);
	}

	@Override
	public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
		if (event != null && event.button() == 0 && draggingPlayerScrollbar) {
			draggingPlayerScrollbar = false;
			return true;
		}
		return super.mouseReleased(event);
	}

	private boolean handlePlayerScrollbarClick(double mouseX, double mouseY) {
		List<WaypointSharingService.Player> filtered = filteredPlayers();
		if (filtered.size() <= visiblePlayerRows) return false;
		int trackX = playerListX + playerListWidth - 3;
		if (!UiListViewport.scrollbarTrackContains(mouseX, mouseY, trackX, playerListY, playerListHeight, 5)) return false;
		UiListViewport.ScrollbarThumb thumb = UiListViewport.scrollbarThumb(
			playerListY, playerListHeight, visiblePlayerRows, filtered.size(), playerScrollRow, 18
		);
		if (thumb == null) return false;
		if (mouseY >= thumb.y() && mouseY <= thumb.y() + thumb.height()) {
			playerScrollbarGrabOffset = mouseY - thumb.y();
		} else {
			playerScrollbarGrabOffset = thumb.height() / 2.0;
			dragPlayerScrollbarTo(mouseY);
		}
		draggingPlayerScrollbar = true;
		return true;
	}

	private void dragPlayerScrollbarTo(double mouseY) {
		List<WaypointSharingService.Player> filtered = filteredPlayers();
		int next = UiListViewport.scrollRowForScrollbarClick(
			mouseY,
			playerScrollbarGrabOffset,
			playerListY,
			playerListHeight,
			visiblePlayerRows,
			filtered.size(),
			18
		);
		if (next != playerScrollRow) {
			playerScrollRow = next;
			updatePlayerRows();
		}
	}

	private static ResourceLocation icon(String fileName) {
		return com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/" + fileName);
	}

	private void drawWrapped(GuiGraphics graphics, String value, int x, int y, int width, int color, int maxLines) {
		List<net.minecraft.util.FormattedCharSequence> lines = font.split(Component.literal(value), width);
		for (int index = 0; index < Math.min(lines.size(), maxLines); index++) {
			graphics.drawString(font, lines.get(index), x, y + index * (font.lineHeight + 2), color, false);
		}
	}

	private enum Mode {
		HOME,
		ONE_TIME,
		CREATE_FOLDER,
		INVITE,
		MANAGE
	}
}
