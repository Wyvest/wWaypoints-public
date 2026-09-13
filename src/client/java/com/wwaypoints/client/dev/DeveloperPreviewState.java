package com.wwaypoints.client.dev;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Process-local visual preview only. Never participates in authentication or sharing permissions. */
public final class DeveloperPreviewState {
	public static final String ENABLE_PROPERTY = "wwaypoints.devCommands";
	public static final String FREE_TITLE = "Power this party for free";
	private static LocalDate freeUntil;
	private static Boolean trialPreview;
	private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("MMM d, uuuu", Locale.ENGLISH);
	private DeveloperPreviewState() { }

	public static boolean enabled() { return Boolean.getBoolean(ENABLE_PROPERTY); }
	public static LocalDate freeUntil() { return enabled() ? freeUntil : null; }
	static void setFreeUntil(LocalDate value) { freeUntil = value; }
	public static Boolean trialPreview() { return enabled() ? trialPreview : null; }
	static void setTrialPreview(Boolean value) { trialPreview = value; }
	public static String buttonLabel(LocalDate date) {
		return FREE_TITLE + " [" + (date == null ? "available during the current promotion" : "available until " + DISPLAY.format(date)) + "]";
	}
	public static String expiryLabel(LocalDate date) { return date == null ? "Available during the current promotion" : "Available until " + DISPLAY.format(date); }
}
