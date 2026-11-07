package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.sharing.ReceivedLabelAppearance;
import com.wwaypoints.client.sharing.SharingAuthService;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

final class SettingsSharingPage {
	private SettingsSharingPage() {
	}

	static void build(SettingsScreen screen, int startY, int btnH, int rowGap) {
		int y = SettingsContentRows.addHeader(screen, startY, "Sharing");
		if (screen.searchIndexingMode) {
			y = addVerificationRow(screen, y, btnH, rowGap, "Sharing automatically uses your signed-in Minecraft account. Connect Patreon for extra features.");
			y = addMembershipRow(screen, y, btnH, rowGap, null);
			y = addPresetRequestsRow(screen, y, btnH, rowGap);
		y = addReceivedAppearanceRow(screen, y, btnH, rowGap);
			y = addReceivePolicyRow(screen, y, btnH, rowGap);
			addSharedFolders(screen, y, btnH, rowGap);
			return;
		}

		SharingAuthService service = SharingAuthService.get();
		service.ensureValidated(() -> refreshIfVisible(screen));
		SharingAuthService.Snapshot state = com.wwaypoints.client.dev.DeveloperPreviewState.membershipPreview(service.snapshot());
		if (state.status() == SharingAuthService.Status.SIGNED_IN
			&& !com.wwaypoints.client.dev.DeveloperPreviewState.membershipPreviewActive()) {
			com.wwaypoints.client.sharing.SharingOfferService.get().refresh();
		}
		screen.sharingAccount.shown(state, com.wwaypoints.client.sharing.SharingCreditPolicy.trialDescription());
		y = switch (state.status()) {
			case SIGNED_OUT -> addVerificationRow(screen, y, btnH, rowGap, state.message());
			case ERROR -> addRetryRow(screen, y, btnH, rowGap, state.message());
			case CHECKING -> addPendingRow(screen, y, btnH, rowGap, state);
			case STARTING, WAITING, SIGNED_IN -> y;
		};
		y = addMembershipRow(screen, y, btnH, rowGap, state);
		y = addPresetRequestsRow(screen, y, btnH, rowGap);
		y = addReceivedAppearanceRow(screen, y, btnH, rowGap);
		y = addReceivePolicyRow(screen, y, btnH, rowGap);
		addSharedFolders(screen, y, btnH, rowGap);
	}

    private static int addPresetRequestsRow(SettingsScreen screen, int y, int btnH, int rowGap) {
        UiButton requests = new UiButton(0, 0, 10, btnH, Component.literal("Open requests"),
            () -> ScreenPopupHost.open(screen, new PresetRequestsScreen(screen)));
        return SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Preset sharing requests",
            "Accept or decline presets sent to your Minecraft account. Available here from the main menu, across all worlds and servers.", requests);
    }

	private static void addSharedFolders(SettingsScreen screen, int y, int btnH, int rowGap) {
		y = SettingsContentRows.addSectionSpacer(screen, y, 6);
		y = SettingsContentRows.addHeader(screen, y, "Shared folders");
		UiButton manage = new UiButton(0, 0, 10, btnH, Component.literal("Manage"),
			() -> ScreenPopupHost.open(screen, new CloudFoldersScreen(screen)));
		SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Shared folders",
			"Manage shared folders across all worlds. Free: 1 owned folder. Paid: 10.", manage);
		screen.putTip(manage, "Stop sharing unused folders to free a slot.", "Existing local copies are kept.");
	}

	private static int addMembershipRow(SettingsScreen screen, int y, int btnH, int rowGap, SharingAuthService.Snapshot state) {
		boolean linked = state != null && state.patreonConnected();
		boolean pending = membershipPending(state);
		boolean upgrade = linked && !state.paid() && !pending;
		String label = pending ? state.status() == SharingAuthService.Status.STARTING ? "Connectingâ€¦" : "Restart connection"
			: upgrade ? "Upgrade plan" : linked ? "Unlink" : "Explore benefits";
		UiButton benefits = new UiButton(0, 0, 10, btnH, Component.literal(label),
			pending ? () -> SharingAuthService.get().restartBrowserConnection(() -> refreshIfVisible(screen))
				: linked && !upgrade ? () -> unlink(screen) : () -> MembershipOfferScreen.open(screen, MembershipOffer.GENERAL, "", ""),
			true, linked && !upgrade && !pending ? UiButton.Style.DANGER : UiButton.Style.PRIMARY);
		if (pending || linked) benefits.active = state.status() == SharingAuthService.Status.SIGNED_IN
			|| state.status() == SharingAuthService.Status.WAITING;
		if (com.wwaypoints.client.dev.DeveloperPreviewState.membershipPreviewActive() && label.equals("Unlink")) benefits.active = false;
		y = SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Patreon membership",
			pending || state != null && state.message().startsWith("Browser check ended.") ? state.message()
				: linked ? com.wwaypoints.client.sharing.SharingMembershipStatus.description(state)
				: "Send presets across worlds, send waypoints to any player, own live shared folders, or power your Hoplite party. Compare tiers, then connect your account.", benefits,
			() -> MembershipOfferScreen.open(screen, MembershipOffer.GENERAL, "", ""));
		if (upgrade) {
			UiButton unlink = new UiButton(0, 0, 10, btnH, Component.literal("Unlink"), () -> unlink(screen), true, UiButton.Style.DANGER);
			unlink.active = state.status() == SharingAuthService.Status.SIGNED_IN
				&& !com.wwaypoints.client.dev.DeveloperPreviewState.membershipPreviewActive();
			y = SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Patreon connection",
				"Patreon is connected. Upgrade your membership above or disconnect this account.", unlink);
		}
		return y;
	}

	static boolean membershipPending(SharingAuthService.Snapshot state) {
		return state != null && (state.status() == SharingAuthService.Status.STARTING
			|| state.status() == SharingAuthService.Status.WAITING);
	}

	/** Watches the local account snapshot updated by backend events; sends no requests. */
	static void tick(SettingsScreen screen) {
		if (screen.page != SettingsScreen.Page.GENERAL && screen.page != SettingsScreen.Page.SHARING && !screen.isSearchActive()) return;
		var state = com.wwaypoints.client.dev.DeveloperPreviewState.membershipPreview(SharingAuthService.get().snapshot());
		if (screen.sharingAccount.changed(state, com.wwaypoints.client.sharing.SharingCreditPolicy.trialDescription())) refreshIfVisible(screen);
	}

	static final class SnapshotObserver {
		private SharingAuthService.Snapshot rendered;
		private String renderedTrial = "";
		void shown(SharingAuthService.Snapshot state) { shown(state, ""); }
		void shown(SharingAuthService.Snapshot state, String trial) { rendered = state; renderedTrial = trial; }
		boolean changed(SharingAuthService.Snapshot state) { return changed(state, ""); }
		boolean changed(SharingAuthService.Snapshot state, String trial) {
			return rendered != null && (!rendered.equals(state) || !renderedTrial.equals(trial));
		}
	}

	private static int addVerificationRow(SettingsScreen screen, int y, int btnH, int rowGap, String description) {
		UiButton retry = new UiButton(0, 0, 10, btnH, Component.literal("Verify Minecraft"), () -> verifyMinecraft(screen), true, UiButton.Style.PRIMARY);
		return SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Minecraft account", description, retry);
	}

	private static int addRetryRow(SettingsScreen screen, int y, int btnH, int rowGap, String description) {
		UiButton retry = new UiButton(0, 0, 10, btnH, Component.literal("Try again"), () -> verifyMinecraft(screen), true, UiButton.Style.PRIMARY);
		return SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Verification failed", description, retry);
	}

	private static int addPendingRow(SettingsScreen screen, int y, int btnH, int rowGap, SharingAuthService.Snapshot state) {
		String label = state.status() == SharingAuthService.Status.WAITING ? "Waiting for browser" : "Verifyingâ€¦";
		UiButton pending = new UiButton(0, 0, 10, btnH, Component.literal(label), () -> { });
		pending.active = false;
		return SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Sharing account", state.message(), pending);
	}

	private static int addReceivedAppearanceRow(SettingsScreen screen, int y, int btnH, int rowGap) {
		ModConfig cfg = WaypointsClient.getConfig();
		UiDropdown<ReceivedLabelAppearance> appearance = new UiDropdown<>(
			0, 0, 10, btnH,
			List.of(ReceivedLabelAppearance.EXACT, ReceivedLabelAppearance.BEST_FIT),
			cfg.receivedLabelAppearance != null ? cfg.receivedLabelAppearance : ReceivedLabelAppearance.EXACT,
			value -> value == ReceivedLabelAppearance.BEST_FIT ? "Best fit to my presets" : "Use exact appearance",
			value -> {
				SettingsConfigUndoModel.push(screen, cfg);
				cfg.receivedLabelAppearance = value != null ? value : ReceivedLabelAppearance.EXACT;
				WaypointsClient.saveConfig();
			}
		);
		appearance.withDefault(SettingsDefaults.CONFIG.receivedLabelAppearance);
		return SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Received label appearance",
			"Use exact appearance or find the best fit to your presets. Only labels adapt; block properties stay exactly as sent.", appearance);
	}

	private static int addReceivePolicyRow(SettingsScreen screen, int y, int btnH, int rowGap) {
		UiTextureButton configure = SettingsMenuButtons.create(screen, 0, 0, btnH, "Configure invite settings",
			() -> ScreenPopupHost.open(screen, new SharingReceivePolicyScreen(screen)));
		if (!screen.searchIndexingMode) configure.active =
			SharingAuthService.get().snapshot().status() == SharingAuthService.Status.SIGNED_IN;
		return SettingsRowControls.addActionRow(screen, y, btnH, rowGap, "Invite Settings",
			"Choose who can send you presets, waypoints or folder invitations and find you in sharing search.", configure, null);
	}

	private static void verifyMinecraft(SettingsScreen screen) {
		SharingAuthService.get().retryMinecraftAuthentication(() -> refreshIfVisible(screen));
	}

	private static void unlink(SettingsScreen screen) {
		SharingAuthService service = SharingAuthService.get();
		String token = service.sessionToken();
		String username = service.snapshot().minecraftUsername();
		ScreenPopupHost.open(screen, new StyledConfirmPopupScreen(screen, Component.literal("Unlink Patreon?"),
			Component.literal("Unlink Patreon from " + username + "? This ends supporter features and signs out browsers. Folders above the free allowance and paid Party hosting may lose access. Your Minecraft account and free sharing remain."),
			confirmed -> {
				if (confirmed && token.equals(service.sessionToken())) service.unlinkPatreon(() -> refreshIfVisible(screen));
			}, Component.literal("Unlink Patreon"), Component.literal("Cancel")));
	}

	private static void refreshIfVisible(SettingsScreen screen) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft != null && com.wwaypoints.client.compat.ClientScreenCompat.screen(minecraft) == screen
			&& (screen.page == SettingsScreen.Page.GENERAL || screen.page == SettingsScreen.Page.SHARING || screen.isSearchActive())) {
			screen.refreshPage();
		}
	}
}
