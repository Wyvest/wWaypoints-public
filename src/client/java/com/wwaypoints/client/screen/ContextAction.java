package com.wwaypoints.client.screen;

final class ContextAction {
	final String label;
	final boolean destructive;
	final int colorOverride;
	final Runnable action;

	ContextAction(String label, boolean destructive, Runnable action) {
		this(label, destructive, -1, action);
	}

	ContextAction(String label, boolean destructive, int colorOverride, Runnable action) {
		this.label = label;
		this.destructive = destructive;
		this.colorOverride = colorOverride;
		this.action = action;
	}
}
