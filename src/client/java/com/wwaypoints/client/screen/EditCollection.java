package com.wwaypoints.client.screen;

enum EditCollection {
	WAYPOINTS("waypoint", "waypoints"),
	GROUPS("group", "groups"),
	FOLDERS("folder", "folders"),
	MIXED("item", "items");

	final String singularLabel;
	final String pluralLabel;

	EditCollection(String singularLabel, String pluralLabel) {
		this.singularLabel = singularLabel;
		this.pluralLabel = pluralLabel;
	}
}
