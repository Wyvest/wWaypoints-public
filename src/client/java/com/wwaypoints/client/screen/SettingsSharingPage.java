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
		y = SettingsContentRows.addSectionSpacer(screen, y, 8);
		if (screen.searchIndexingMode) {
			y = addVerificationRow(screen, y, btnH, rowGap, "Sharing automatically uses your signed-in Minecraft account. Connect Patreon for extra features.");
			y = addMembershipRow(screen, y, btnH, rowGap, null);
			y = addReceivedAppearanceRow(screen, y, btnH, rowGap);
			addReceivePolicyRow(screen, y, btnH, rowGap);
			return;
		}

		SharingAuthService service = SharingAuthService.get();
		service.ensureValidated(() -> refreshIfVisible(screen));
		SharingAuthService.Snapshot state = service.snapshot();
		y = switch (state.status()) {
			case SIGNED_OUT -> addVerificationRow(screen, y, btnH, rowGap, state.message());
			case ERROR -> addRetryRow(screen, y, btnH, rowGap, state.message());
			case CHECKING -> addPendingRow(screen, y, btnH, rowGap, state);
			case STARTING, WAITING, SIGNED_IN -> y;
		};
		y = addMembershipRow(screen, y, btnH, rowGap, state);
		y = addReceivedAppearanceRow(screen, y, btnH, rowGap);
		addReceivePolicyRow(screen, y, btnH, rowGap);
	}

	private static int addMembershipRow(SettingsScreen screen, int y, int btnH, int rowGap, SharingAuthService.Snapshot state) {
		boolean linked = state != null && state.patreonConnected();
		boolean pending = membershipPending(state);
		String label = pending ? state.status() == SharingAuthService.Status.STARTING ? "Connecting…" : "Waiting for browser"
			: linked ? "Unlink" : "Explore benefits";
		UiButton benefits = new UiButton(0, 0, 10, btnH, Component.literal(label),
			linked ? () -> unlink(screen) : () -> MembershipOfferScreen.open(screen, MembershipOffer.GENERAL, "", ""),
			true, linked ? UiButton.Style.DANGER : UiButton.Style.PRIMARY);
		if (pending || linked) benefits.active = state.status() == SharingAuthService.Status.SIGNED_IN;
		return SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Patreon membership",
			pending ? state.message() : linked ? (state.paid() ? "Paid plan" : "Free plan") + ". Patreon is connected to this Minecraft account."
				: "Send to any player, own live shared folders, or power your Hoplite party. Compare tiers, then connect your account.", benefits);
	}

	static boolean membershipPending(SharingAuthService.Snapshot state) {
		return state != null && (state.status() == SharingAuthService.Status.STARTING
			|| state.status() == SharingAuthService.Status.WAITING);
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
		return SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Received label appearance",
			"Use exact appearance or find the best fit to your presets. Only labels adapt; block properties stay exactly as sent.", appearance);
	}

	private static int addReceivePolicyRow(SettingsScreen screen, int y, int btnH, int rowGap) {
		UiButton configure = new UiButton(0, 0, 10, btnH, Component.literal("Configure"),
			() -> ScreenPopupHost.open(screen, new SharingReceivePolicyScreen(screen)));
		if (!screen.searchIndexingMode) configure.active =
			SharingAuthService.get().snapshot().status() == SharingAuthService.Status.SIGNED_IN;
		return SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Whitelist / Blacklist",
			"Choose who can send you waypoints or folder invitations and find you in sharing search.", configure);
	}

	private static void verifyMinecraft(SettingsScreen screen) {
		SharingAuthService.get().retryMinecraftAuthentication(() -> refreshIfVisible(screen));
	}

	private static void unlink(SettingsScreen screen) {
		SharingAuthService.get().unlinkPatreon(() -> refreshIfVisible(screen));
	}

	private static void refreshIfVisible(SettingsScreen screen) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft != null && com.wwaypoints.client.compat.ClientScreenCompat.screen(minecraft) == screen
			&& (screen.page == SettingsScreen.Page.GENERAL || screen.page == SettingsScreen.Page.SHARING || screen.isSearchActive())) {
			screen.refreshPage();
		}
	}
}
