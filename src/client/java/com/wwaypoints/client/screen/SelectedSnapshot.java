package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import net.minecraft.core.BlockPos;

final class SelectedSnapshot {
	final String name;
	final BlockPos pos;
	final int color;

	private SelectedSnapshot(String name, BlockPos pos, int color) {
		this.name = name;
		this.pos = pos;
		this.color = color;
	}

	static SelectedSnapshot from(Waypoint waypoint) {
		String name = waypoint.getName() != null ? waypoint.getName() : "";
		BlockPos pos = waypoint.getPosition();
		int color = waypoint.getColor();
		return new SelectedSnapshot(name, pos, color);
	}
}
