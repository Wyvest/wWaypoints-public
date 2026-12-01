package com.wwaypoints.client.screen;

import com.wwaypoints.client.dev.DeveloperDiagnostics;
import com.wwaypoints.client.dev.DeveloperPreviewState;
import com.wwaypoints.client.ServerFeaturePolicy;
import com.wwaypoints.client.ServerPolicyEnforcement;
import com.wwaypoints.client.WUtilityRestrictions;
import com.wwaypoints.protocol.WaypointsFeature;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/** Owns development controls and the settings instance that exposes them. */
final class SettingsDevPage {
	private LocalDate promotionDate = defaultDate();
	private String dateText = promotionDate.toString();
	private SendingPreview sending = SendingPreview.NORMAL;

	static boolean visible(SettingsScreen screen) {
		return screen.developerPage != null && DeveloperPreviewState.enabled();
	}

	static void open() {
		if (!DeveloperPreviewState.enabled()) return;
		Runnable open = () -> {
			if (!DeveloperPreviewState.enabled()) return;
			SettingsScreen screen = new SettingsScreen(null);
			screen.developerPage = new SettingsDevPage();
			screen.page = SettingsScreen.Page.DEV;
			screen.lastPage = SettingsScreen.Page.DEV;
			Minecraft.getInstance().setScreen(screen);
		};
		// Chat closes after command dispatch, so open settings on the next client task.
		//? if >=1.21.2
		Minecraft.getInstance().schedule(open);
		//? if <1.21.2
		//Minecraft.getInstance().tell(open);
	}

	static boolean resetIfActive(SettingsScreen screen) {
		if (screen.page != SettingsScreen.Page.DEV) return false;
		if (visible(screen)) {
			DeveloperPreviewState.reset();
			DeveloperDiagnostics.reset();
			ServerFeaturePolicy.resetDeveloperRestrictions();
			screen.developerPage = new SettingsDevPage();
			screen.reinitializeFromLifecycle();
		}
		return true;
	}

	static void build(SettingsScreen screen, int startY, int btnH, int rowGap) {
		if (!visible(screen)) return;
		SettingsDevPage state = screen.developerPage;
		int y = SettingsContentRows.addHeader(screen, startY, "W Utilities restrictions");
		for (WaypointsFeature feature : WaypointsFeature.values()) {
			y = SettingsContentRows.addToggleRow(screen, y, btnH, rowGap, WUtilityRestrictions.label(feature),
				"Apply this restriction immediately for local testing. Real server restrictions still apply. Use /wutility for status.",
				() -> (ServerFeaturePolicy.developerDisabledMask() & feature.mask()) != 0,
				restricted -> {
					ServerFeaturePolicy.setDeveloperRestriction(feature, restricted);
					ServerPolicyEnforcement.apply(Minecraft.getInstance());
				}, true);
		}
		y = SettingsContentRows.addHeader(screen, SettingsContentRows.addSectionSpacer(screen, y, 8), "Account previews");
		y = SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Patreon membership",
			"Preview the real account, Free, or Patreon tiers 1–3. Session only; backend access is unchanged.",
			new UiDropdown<>(0, 0, 10, btnH, List.of(AccountPreview.values()), AccountPreview.current(),
				choice -> choice.label, choice -> DeveloperPreviewState.setMembershipPreview(choice.membership)));
		y = SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Trial button",
			"Use backend policy, show the trial offer, or hide it. No trial is activated.",
			new UiDropdown<>(0, 0, 10, btnH, List.of(TrialPreview.values()), TrialPreview.current(),
				choice -> choice.label, choice -> DeveloperPreviewState.setTrialPreview(choice.value)));
		y = button(screen, y, btnH, rowGap, "Membership benefits", "Inspect the membership offer with these previews.",
			"Open", () -> MembershipOfferScreen.open(screen, MembershipOffer.GENERAL, "", ""));
		y = SettingsContentRows.addHeader(screen, SettingsContentRows.addSectionSpacer(screen, y, 8), "Party promotion");
		y = SettingsContentRows.addToggleRow(screen, y, btnH, rowGap, "Free party offer",
			"Show the dated free-party promotion. This grants no party access.",
			() -> DeveloperPreviewState.freeUntil() != null,
			enabled -> DeveloperPreviewState.setFreeUntil(enabled ? state.promotionDate : null), true);
		EditBox date = new EditBox(screen.screenFont(), 0, 0, 10, btnH, Component.literal("Promotion expiry"));
		date.setMaxLength(10);
		date.setValue(state.dateText);
		date.setTextColor(validDate(state.dateText) != null ? UiTheme.text() : 0xFFFF7777);
		date.setResponder(text -> {
			state.dateText = text;
			LocalDate parsed = validDate(text);
			date.setTextColor(parsed != null ? UiTheme.text() : 0xFFFF7777);
			if (parsed != null) {
				state.promotionDate = parsed;
				if (DeveloperPreviewState.freeUntil() != null) DeveloperPreviewState.setFreeUntil(parsed);
			}
		});
		y = SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Promotion expiry",
			"YYYY-MM-DD. Invalid dates appear red; the preview keeps the last valid date.", date);
		y = button(screen, y, btnH, rowGap, "Party membership benefits", "Inspect the party offer with these previews.",
			"Open", () -> MembershipOfferScreen.openParty(screen));
		y = SettingsContentRows.addHeader(screen, SettingsContentRows.addSectionSpacer(screen, y, 8), "Sending popup");
		y = SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Sending credits",
			"Choose the normal sending offer or the credits-exhausted popup. Actual credits are unchanged.",
			new UiDropdown<>(0, 0, 10, btnH, List.of(SendingPreview.values()), state.sending,
				choice -> choice.label, choice -> state.sending = choice));
		y = button(screen, y, btnH, rowGap, "Sending membership benefits", "Inspect the selected sending popup.",
			"Open", () -> MembershipOfferScreen.openCreditPreview(screen, state.sending == SendingPreview.EXHAUSTED));
		y = SettingsContentRows.addHeader(screen, SettingsContentRows.addSectionSpacer(screen, y, 8), "Diagnostics");
		SettingsContentRows.addToggleRow(screen, y, btnH, rowGap, "Show party timing",
			"Show party update timings in local chat. Applies immediately for this session; adds no requests.",
			DeveloperDiagnostics::showPartyTiming, DeveloperDiagnostics::setShowPartyTiming, true);
	}

	private static int button(SettingsScreen screen, int y, int btnH, int rowGap, String label,
		String description, String buttonLabel, Runnable action) {
		return SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, label, description,
			new UiButton(0, 0, 10, btnH, Component.literal(buttonLabel), () -> {
				if (visible(screen)) action.run();
			}));
	}

	static LocalDate validDate(String text) {
		try {
			return LocalDate.parse(text);
		} catch (DateTimeParseException exception) {
			return null;
		}
	}

	private static LocalDate defaultDate() {
		LocalDate preview = DeveloperPreviewState.freeUntil();
		return preview != null ? preview : LocalDate.now().plusDays(30);
	}

	private enum AccountPreview {
		REAL("Real account", null),
		FREE("Free", DeveloperPreviewState.MembershipPreview.FREE),
		TIER1("Tier 1: Sharing", DeveloperPreviewState.MembershipPreview.TIER1),
		TIER2("Tier 2: Early Access", DeveloperPreviewState.MembershipPreview.TIER2),
		TIER3("Tier 3: Both", DeveloperPreviewState.MembershipPreview.TIER3);
		final String label;
		final DeveloperPreviewState.MembershipPreview membership;
		AccountPreview(String label, DeveloperPreviewState.MembershipPreview membership) {
			this.label = label;
			this.membership = membership;
		}
		static AccountPreview current() {
			for (AccountPreview choice : values()) {
				if (choice.membership == DeveloperPreviewState.membershipPreview()) return choice;
			}
			return REAL;
		}
	}

	private enum TrialPreview {
		BACKEND("Backend policy", null), ON("Show trial", true), OFF("Hide trial", false);
		final String label;
		final Boolean value;
		TrialPreview(String label, Boolean value) { this.label = label; this.value = value; }
		static TrialPreview current() {
			Boolean value = DeveloperPreviewState.trialPreview();
			return value == null ? BACKEND : value ? ON : OFF;
		}
	}

	private enum SendingPreview {
		NORMAL("Normal"), EXHAUSTED("Credits exhausted");
		final String label;
		SendingPreview(String label) { this.label = label; }
	}
}
