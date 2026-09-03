package com.wwaypoints.client.screen;

import com.wwaypoints.client.sharing.SharingAuthService;
import com.wwaypoints.client.sharing.PartySyncService;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

final class SettingsSharingPage {
	private SettingsSharingPage() {
	}

	static void build(SettingsScreen screen, int startY, int btnH, int rowGap) {
		int y = SettingsContentRows.addHeader(screen, startY, "Sharing");
		y = SettingsContentRows.addSectionSpacer(screen, y, 8);
		if (screen.searchIndexingMode) {
			addVerificationRow(screen, y, btnH, rowGap, "Sharing automatically uses your signed-in Minecraft account. Patreon is optional.");
			return;
		}

		SharingAuthService service = SharingAuthService.get();
		service.ensureValidated(() -> refreshIfVisible(screen));
		SharingAuthService.Snapshot state = service.snapshot();
		switch (state.status()) {
			case SIGNED_OUT -> addVerificationRow(screen, y, btnH, rowGap, state.message());
			case ERROR -> addRetryRow(screen, y, btnH, rowGap, state.message());
			case CHECKING, STARTING, WAITING -> addPendingRow(screen, y, btnH, rowGap, state);
			case SIGNED_IN -> {
				y = addPlanRow(screen, y, btnH, rowGap, state);
				addPartyRow(screen, y, btnH, rowGap, state);
			}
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
		String label = state.status() == SharingAuthService.Status.WAITING ? "Waiting for browser" : "Verifying…";
		UiButton pending = new UiButton(0, 0, 10, btnH, Component.literal(label), () -> { });
		pending.active = false;
		return SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Sharing account", state.message(), pending);
	}

	private static int addPlanRow(SettingsScreen screen, int y, int btnH, int rowGap, SharingAuthService.Snapshot state) {
		String plan = state.paid() ? "Paid plan" : "Free plan";
		UiButton patreon = new UiButton(
			0,
			0,
			10,
			btnH,
			Component.literal(state.patreonConnected() ? "Unlink" : "Connect Patreon"),
			state.patreonConnected() ? () -> unlink(screen) : () -> connectPatreon(screen),
			true,
			state.patreonConnected() ? UiButton.Style.DANGER : UiButton.Style.PRIMARY
		);
		String description = state.patreonConnected()
			? plan + ". Patreon is connected to this Minecraft account."
			: plan + ". One-time sharing works now; connect Patreon only for supporter features.";
		return SettingsContentRows.addSettingRow(screen, y, btnH, rowGap,
			state.patreonConnected() ? "Patreon connected" : "Patreon optional", description, patreon);
	}

	private static int addPartyRow(SettingsScreen screen, int y, int btnH, int rowGap, SharingAuthService.Snapshot state) {
		PartySyncService.Info party = PartySyncService.get().snapshot();
		String label = party.present() ? "Manage Party Sync" : "Start Party Sync";
		String description = party.present()
			? "Party membership persists across lobbies; waypoints appear only in the host's current world."
			: "Create an ephemeral party folder for fast-paced servers and proxy networks.";
		UiButton open = new UiButton(0, 0, 10, btnH, Component.literal(label),
			() -> ScreenPopupHost.open(screen, new PartySyncScreen(screen, null)), true, UiButton.Style.PRIMARY);
		open.active = party.present() || state.paid();
		return SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Party Sync", description, open);
	}

	private static void verifyMinecraft(SettingsScreen screen) {
		SharingAuthService.get().retryMinecraftAuthentication(() -> refreshIfVisible(screen));
	}

	private static void connectPatreon(SettingsScreen screen) {
		SharingAuthService.get().startSignIn("", () -> refreshIfVisible(screen));
	}

	private static void unlink(SettingsScreen screen) {
		SharingAuthService.get().unlinkPatreon(() -> refreshIfVisible(screen));
	}

	private static void refreshIfVisible(SettingsScreen screen) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft != null && com.wwaypoints.client.compat.ClientScreenCompat.screen(minecraft) == screen && screen.page == SettingsScreen.Page.SHARING) {
			screen.refreshPage();
		}
	}
}
