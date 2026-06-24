package com.wwaypoints.client.screen;

final class DropTarget {
	final ListEntry entry;
	final boolean dropAfter;

	DropTarget(ListEntry entry, boolean dropAfter) {
		this.entry = entry;
		this.dropAfter = dropAfter;
	}
}
