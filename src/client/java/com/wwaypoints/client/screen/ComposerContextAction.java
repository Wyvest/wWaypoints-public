package com.wwaypoints.client.screen;

final class ComposerContextAction {
	final String label;
	final boolean destructive;
	final boolean enabled;
	final Runnable action;

	ComposerContextAction(String label, boolean destructive, boolean enabled, Runnable action) {
		this.label = label;
		this.destructive = destructive;
		this.enabled = enabled;
		this.action = action;
	}
}
