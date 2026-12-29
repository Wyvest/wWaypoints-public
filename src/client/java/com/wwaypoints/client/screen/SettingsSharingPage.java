package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.sharing.ReceivedLabelAppearance;
import com.wwaypoints.client.sharing.SharingAuthService;
import com.wwaypoints.client.sharing.SharingAvailability;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

final class SettingsSharingPage {
	private SettingsSharingPage() {
	}

	static void build(SettingsScreen screen, int startY, int btnH, int rowGap) {
		int y = screen.searchIndexingMode
            ? SettingsContentRows.addHeader(screen, startY, "Sharing") : startY;
		if (screen.searchIndexingMode) {
			y = addVerificationRow(screen, y, btnH, rowGap, "Sharing automatically uses your signed-in Minecraft account. Connect Patreon for extra features.");
			y = addMembershipRow(screen, y, btnH, rowGap, null);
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
		y = SharingAvailability.outdated() ? SharingUnavailableUi.settings(screen, y, btnH, rowGap)
			: addMembershipRow(screen, y, btnH, rowGap, state);
		y = addReceivedAppearanceRow(screen, y, btnH, rowGap);
		y = addReceivePolicyRow(screen, y, btnH, rowGap);
		addSharedFolders(screen, y, btnH, rowGap);
	}

	private static void addSharedFolders(SettingsScreen screen, int y, int btnH, int rowGap) {
		y = SettingsContentRows.addSectionSpacer(screen, y, 6);
		y = SettingsContentRows.addHeader(screen, y, "Shared folders");
		UiButton manage = new UiButton(0, 0, 10, btnH, Component.literal("Manage"),
			() -> ScreenPopupHost.open(screen, new CloudFoldersScreen(screen))).withSharingGate();
		manage.active = !SharingAvailability.outdated();
		SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Shared folders",
			"Manage your shared folders and invited members.", manage);
		screen.putTip(manage, SharingAvailability.outdated() ? SharingAvailability.hint()
			: "Stop sharing unused folders to free a slot.", "Existing local copies are kept.");
	}

	private static int addMembershipRow(SettingsScreen screen, int y, int btnH, int rowGap, SharingAuthService.Snapshot state) {
		if (!screen.searchIndexingMode) {
			if (state != null && state.patreonConnected()) {
                return SettingsSharingAccountHeader.add(screen, y, rowGap, state,
                    SettingsSharingMembershipCard::openPlans, () -> signOut(screen));
            }
            return SettingsSharingMembershipCard.add(screen, y, btnH, rowGap, state, () -> connect(screen));
		}
		UiButton connect = new UiButton(0, 0, 10, btnH, Component.literal("Sign in with Patreon"), () -> connect(screen), true, UiButton.Style.PRIMARY);
		return SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Patreon membership",
			"Sign in with Patreon for shared-folder access, waypoint and preset sharing, and live Hoplite party waypoints. View plans and membership benefits.", connect);
	}

	private static void connect(SettingsScreen screen) {
		if (SharingAvailability.outdated()) return;
		if (com.wwaypoints.client.dev.DeveloperPreviewState.membershipPreviewActive()) return;
		SharingAuthService service = SharingAuthService.get();
		if (service.snapshot().status() == SharingAuthService.Status.WAITING) {
			service.restartBrowserConnection(() -> refreshIfVisible(screen));
		} else if (service.snapshot().status() == SharingAuthService.Status.SIGNED_IN) {
			if (service.snapshot().patreonConnected()) service.refreshMembership(() -> refreshIfVisible(screen));
			else service.startSignIn("", () -> refreshIfVisible(screen));
		} else {
			service.retryMinecraftAuthentication(() -> {
				refreshIfVisible(screen);
				if (service.snapshot().status() == SharingAuthService.Status.SIGNED_IN && !service.snapshot().patreonConnected()) {
					service.startSignIn("", () -> refreshIfVisible(screen));
				}
			});
		}
	}

	static boolean membershipPending(SharingAuthService.Snapshot state) {
		return state != null && (state.status() == SharingAuthService.Status.STARTING
			|| state.status() == SharingAuthService.Status.WAITING);
	}

	/** Watches the local account snapshot updated by backend events; sends no requests. */
	static void tick(SettingsScreen screen) {
        if (!SharingAvailability.outdated()) screen.sharingAccount.invitePolicy.tick(screen);
		if (!visible(screen)) return;
		var state = com.wwaypoints.client.dev.DeveloperPreviewState.membershipPreview(SharingAuthService.get().snapshot());
		if (screen.sharingAccount.acknowledge(state, com.wwaypoints.client.sharing.SharingCreditPolicy.trialDescription())) screen.refreshPage();
	}

	static final class SnapshotObserver {
        final SettingsSharingInvitePolicy invitePolicy = new SettingsSharingInvitePolicy();
		private SharingAuthService.Snapshot rendered;
		private String renderedTrial = "";
		private boolean renderedOutdated;
		private boolean renderedUpdate;
        boolean checkoutOpened;
		void shown(SharingAuthService.Snapshot state) { shown(state, ""); }
		void shown(SharingAuthService.Snapshot state, String trial) {
			rendered = state; renderedTrial = trial; renderedOutdated = SharingAvailability.outdated();
			renderedUpdate = SharingAvailability.updateAvailable();
		}
		/** True once per change. General and search never call {@link #shown}, so the change is recorded here. */
		boolean acknowledge(SharingAuthService.Snapshot state, String trial) {
			boolean refresh = changed(state, trial) || renderedOutdated != SharingAvailability.outdated()
				|| renderedUpdate != SharingAvailability.updateAvailable();
			if (refresh) shown(state, trial);
			return refresh;
		}
		boolean changed(SharingAuthService.Snapshot state) { return changed(state, ""); }
		boolean changed(SharingAuthService.Snapshot state, String trial) {
			return rendered != null && (!rendered.equals(state) || !renderedTrial.equals(trial));
		}
	}

	private static int addVerificationRow(SettingsScreen screen, int y, int btnH, int rowGap, String description) {
		UiButton retry = new UiButton(0, 0, 10, btnH, Component.literal("Sign in"), () -> verifyMinecraft(screen), true, UiButton.Style.PRIMARY);
		return SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Minecraft account", description, retry);
	}

	private static int addReceivedAppearanceRow(SettingsScreen screen, int y, int btnH, int rowGap) {
		ModConfig cfg = WaypointsClient.getConfig();
		UiDropdown<ReceivedLabelAppearance> appearance = new UiDropdown<>(
			0, 0, 10, btnH,
			List.of(ReceivedLabelAppearance.EXACT, ReceivedLabelAppearance.BEST_FIT),
			cfg.receivedLabelAppearance != null ? cfg.receivedLabelAppearance : ReceivedLabelAppearance.EXACT,
			value -> value == ReceivedLabelAppearance.BEST_FIT ? "Match my presets" : "As received",
			value -> {
				SettingsConfigUndoModel.push(screen, cfg, SettingsConfigUndoModel.Setting.RECEIVED_LABEL_APPEARANCE);
				cfg.receivedLabelAppearance = value != null ? value : ReceivedLabelAppearance.EXACT;
				WaypointsClient.saveConfig();
			}
		);
		appearance.withDefault(SettingsDefaults.CONFIG.receivedLabelAppearance);
		return SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Received label appearance",
			"Keep received labels or match them to your presets. Block properties stay as sent.", appearance);
	}

	private static int addReceivePolicyRow(SettingsScreen screen, int y, int btnH, int rowGap) {
        return screen.sharingAccount.invitePolicy.build(screen, y, btnH, rowGap);
    }

	private static void verifyMinecraft(SettingsScreen screen) {
		SharingAuthService.get().retryMinecraftAuthentication(() -> refreshIfVisible(screen));
	}

	private static void signOut(SettingsScreen screen) {
		SharingAuthService service = SharingAuthService.get();
		String token = service.sessionToken();
		String username = service.snapshot().minecraftUsername();
		ScreenPopupHost.open(screen, new StyledConfirmPopupScreen(screen, Component.literal("Sign out of Patreon?"),
			Component.literal("Sign out of Patreon for " + username + "? This disconnects your membership from this Minecraft account and signs out browser sessions. Your Patreon subscription is unchanged."),
			confirmed -> {
				if (confirmed && token.equals(service.sessionToken())) service.unlinkPatreon(() -> refreshIfVisible(screen));
			}, Component.literal("Sign out"), Component.literal("Cancel")));
	}

	private static void refreshIfVisible(SettingsScreen screen) {
		if (visible(screen)) screen.refreshPage();
	}

	private static boolean visible(SettingsScreen screen) {
		Minecraft minecraft = Minecraft.getInstance();
		return minecraft != null && com.wwaypoints.client.compat.ClientScreenCompat.screen(minecraft) == screen
			&& (screen.page == SettingsScreen.Page.GENERAL || screen.page == SettingsScreen.Page.SHARING || screen.isSearchActive());
	}
}
