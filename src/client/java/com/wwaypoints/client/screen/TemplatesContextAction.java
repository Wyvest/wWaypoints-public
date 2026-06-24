package com.wwaypoints.client.screen;

final class TemplatesContextAction {
	final String label;
	final boolean destructive;
	final Runnable action;

	TemplatesContextAction(String label, boolean destructive, Runnable action) {
		this.label = label;
		this.destructive = destructive;
		this.action = action;
	}
}
