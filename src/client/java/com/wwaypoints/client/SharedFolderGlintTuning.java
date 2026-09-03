package com.wwaypoints.client;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Session-only tuning state for the temporary shared-folder glint command. */
public final class SharedFolderGlintTuning {
	public enum Style {
		ENCHANTED("enchanted"),
		AURORA("aurora"),
		SPARKLES("sparkles");

		private final String commandName;

		Style(String commandName) {
			this.commandName = commandName;
		}

		public String commandName() {
			return commandName;
		}
	}

	private static int strengthPercent = 100;
	private static Style style = Style.ENCHANTED;

	private SharedFolderGlintTuning() {
	}

	public static int strengthPercent() {
		return strengthPercent;
	}

	public static float strengthScale() {
		return strengthPercent / 100.0F;
	}

	public static void setStrengthPercent(int strengthPercent) {
		SharedFolderGlintTuning.strengthPercent = Math.max(0, Math.min(1000, strengthPercent));
	}

	public static Style style() {
		return style;
	}

	public static void setStyle(Style style) {
		if (style != null) SharedFolderGlintTuning.style = style;
	}

	public static Optional<Style> parseStyle(String value) {
		if (value == null) return Optional.empty();
		String normalized = value.trim().toLowerCase(Locale.ROOT);
		return Arrays.stream(Style.values())
			.filter(candidate -> candidate.commandName.equals(normalized))
			.findFirst();
	}

	public static List<String> styleNames() {
		return Arrays.stream(Style.values()).map(Style::commandName).toList();
	}
}
