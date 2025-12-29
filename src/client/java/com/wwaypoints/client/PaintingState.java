package com.wwaypoints.client;

public final class PaintingState {
	private static boolean active = false;
	private static String trapId = null;
	private static TrapPart selectedPart = TrapPart.LADDERS;

	private PaintingState() {
	}

	public static boolean isActive() {
		return active && trapId != null;
	}

	public static String getTrapId() {
		return trapId;
	}

	public static TrapPart getSelectedPart() {
		return selectedPart;
	}

	public static void setSelectedPart(TrapPart part) {
		if (part != null) {
			selectedPart = part;
		}
	}

	public static void start(String trapWaypointId) {
		trapId = trapWaypointId;
		active = trapWaypointId != null;
	}

	public static void stop() {
		active = false;
		trapId = null;
	}
}

