package com.wwaypoints.client.dev;

/** Session-only diagnostic controls, separate from account presentation previews. */
public final class DeveloperDiagnostics {
	public static final String PARTY_TIMING_PROPERTY = "wwaypoints.partyTiming";
	private static volatile Boolean showPartyTiming;

	private DeveloperDiagnostics() { }

	public static boolean showPartyTiming() {
		Boolean override = showPartyTiming;
		return override != null ? override : Boolean.getBoolean(PARTY_TIMING_PROPERTY);
	}

	public static void setShowPartyTiming(boolean enabled) {
		if (DeveloperPreviewState.enabled()) showPartyTiming = enabled;
	}

	public static void reset() {
		showPartyTiming = null;
	}
}
