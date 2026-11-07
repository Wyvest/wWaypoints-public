package com.wwaypoints.client.dev;

import com.wwaypoints.client.sharing.SharingAuthService;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Process-local visual preview only. Never participates in authentication or sharing permissions. */
public final class DeveloperPreviewState {
	public static final String ENABLE_PROPERTY = "wwaypoints.devCommands";
	public static final String FREE_TITLE = "Power this party for free";
	private static LocalDate freeUntil;
	private static Boolean trialPreview;
	private static MembershipPreview membershipPreview;
	private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("MMM d, uuuu", Locale.ENGLISH);
	private DeveloperPreviewState() { }

	public static boolean enabled() { return Boolean.getBoolean(ENABLE_PROPERTY); }
	public static LocalDate freeUntil() { return enabled() ? freeUntil : null; }
	public static void setFreeUntil(LocalDate value) { if (enabled()) freeUntil = value; }
	public static Boolean trialPreview() { return enabled() ? trialPreview : null; }
	public static void setTrialPreview(Boolean value) { if (enabled()) trialPreview = value; }
	public static MembershipPreview membershipPreview() { return enabled() ? membershipPreview : null; }
	public static boolean membershipPreviewActive() { return membershipPreview() != null; }
	public static void setMembershipPreview(MembershipPreview value) { if (enabled()) membershipPreview = value; }

	public static void reset() {
		TemplatePreviewDevState.reset();
		freeUntil = null;
		trialPreview = null;
		membershipPreview = null;
	}

	/** Use only for UI presentation. Authentication and sharing must keep the real snapshot. */
	public static SharingAuthService.Snapshot membershipPreview(SharingAuthService.Snapshot real) {
		MembershipPreview preview = membershipPreview();
		if (preview == null) return real;
		return new SharingAuthService.Snapshot(SharingAuthService.Status.SIGNED_IN,
			preview.paid(), preview.connected(), preview.tier(), real.displayName(), real.minecraftUsername(),
			"Developer preview: " + preview.label() + ". Backend access is unchanged.");
	}

	public enum MembershipPreview {
		FREE("Free", "", false, false),
		TIER1("wWaypoint Sharing", "wWaypoint Sharing", true, true),
		TIER2("Early Access", "Early Access", false, true),
		TIER3("Early Access + wWaypoint Sharing", "Early Access + wWaypoint Sharing", true, true);

		private final String label, tier;
		private final boolean paid, connected;
		MembershipPreview(String label, String tier, boolean paid, boolean connected) {
			this.label = label;
			this.tier = tier;
			this.paid = paid;
			this.connected = connected;
		}
		public String label() { return label; }
		public String tier() { return tier; }
		public boolean paid() { return paid; }
		public boolean connected() { return connected; }
	}
	public static String buttonLabel(LocalDate date) {
		return FREE_TITLE + " [" + (date == null ? "available during the current promotion" : "available until " + DISPLAY.format(date)) + "]";
	}
	public static String expiryLabel(LocalDate date) { return date == null ? "Available during the current promotion" : "Available until " + DISPLAY.format(date); }
}
