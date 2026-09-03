package com.wwaypoints.client;

/** Session-only tuning state for the temporary shared-folder glint command. */
public final class SharedFolderGlintTuning {
	private static int strengthPercent = 100;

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
}
