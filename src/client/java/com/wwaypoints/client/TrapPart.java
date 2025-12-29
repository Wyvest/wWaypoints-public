package com.wwaypoints.client;

public enum TrapPart {
	LADDERS("Ladders"),
	PULL("Pull"),
	DROP("Drop"),
	BAIT("Bait"),
	MISC("Misc");

	private final String label;

	TrapPart(String label) {
		this.label = label;
	}

	public String getLabel() {
		return label;
	}
}
