package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.GroupData;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;

final class WaypointListTemplateActions {
	private WaypointListTemplateActions() {
	}

	static void openTemplatePicker(Minecraft minecraft, WaypointListScreen parent, Runnable refreshWaypointsList) {
		if (minecraft == null) {
			return;
		}
		ScreenPopupHost.open(parent, new TemplateEditorScreen(parent, refreshWaypointsList));
	}

	static void createTemplateFromGroup(
		Minecraft minecraft,
		WaypointListScreen parent,
		Waypoint group,
		int contextMenuX,
		int contextMenuY
	) {
		if (minecraft == null || group == null) {
			return;
		}
		final int mx = contextMenuX;
		final int my = contextMenuY;
		String base = group.getName() != null ? WaypointListRules.stripTrailingCountSuffix(group.getName().trim()) : "";
		if (base.isBlank()) {
			base = "Group";
		}
		ScreenPopupHost.open(parent, new TemplateCreateScreen(parent, base, entered -> {
			String name = WaypointsClient.createTemplateFromGroup(group, entered);
			if (name != null && !name.isBlank()) {
				parent.showStatusToastAtMouse("Template saved: " + name, mx, my);
			}
		}));
	}

	static boolean canCreateTemplateFromGroup(Minecraft minecraft, Waypoint group, ModConfig config, WaypointManager manager) {
		if (group == null || group.getType() != Waypoint.Type.GROUP || minecraft == null || minecraft.player == null) {
			return false;
		}
		double cutoff = config != null ? Math.max(0.0, config.groupCollapseDistance) : 0.0;
		if (group.hasGroupCollapseDistanceOverride()) {
			cutoff = Math.max(0.0, group.getGroupCollapseDistanceOverride());
		}
		if (cutoff <= 0.0) {
			return false;
		}
		GroupData data = manager.getGroupData(group.getId());
		if (data == null || data.size() <= 0) {
			return false;
		}
		double px = minecraft.player.getX();
		double py = minecraft.player.getY();
		double pz = minecraft.player.getZ();
		double cutoffSq = cutoff * cutoff;
		for (String memberId : data.getMemberIds()) {
			Waypoint waypoint = manager.getById(memberId);
			if (waypoint == null || waypoint.getType() == Waypoint.Type.GROUP) continue;
			BlockPos pos = waypoint.getPosition();
			double dx = (pos.getX() + 0.5) - px;
			double dy = (pos.getY() + 0.5) - py;
			double dz = (pos.getZ() + 0.5) - pz;
			double distSq = dx * dx + dy * dy + dz * dz;
			if (distSq <= cutoffSq) {
				return true;
			}
		}
		return false;
	}
}







