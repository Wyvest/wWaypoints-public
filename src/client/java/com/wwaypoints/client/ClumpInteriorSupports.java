package com.wwaypoints.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;

/** Removes enclosed corner legs from outline geometry, never from the stored model or fill. */
final class ClumpInteriorSupports {
	private static final double EPS = 0.000001;
	private ClumpInteriorSupports() {}

	static List<AABB> outlineBoxes(Map<BlockPos, List<AABB>> members) {
		List<AABB> result = new ArrayList<>();
		members.forEach((pos, boxes) -> {
			for (AABB box : boxes) {
				int dx = near(box.minX, 0) ? -1 : near(box.maxX, 1) ? 1 : 0;
				int dz = near(box.minZ, 0) ? -1 : near(box.maxZ, 1) ? 1 : 0;
				double width = box.maxX - box.minX, depth = box.maxZ - box.minZ;
				double roof = roofHeight(boxes, box);
				boolean leg = dx != 0 && dz != 0 && width <= 0.25 && depth <= 0.25
					&& roof - box.minY > Math.max(width, depth);
				if (leg && matchingLeg(members.get(pos.offset(dx, 0, 0)), box, dx, 0, roof)
					&& matchingLeg(members.get(pos.offset(0, 0, dz)), box, 0, dz, roof)
					&& matchingLeg(members.get(pos.offset(dx, 0, dz)), box, dx, dz, roof)) {
					// Preserve the deck even when voxel decomposition combines it with a leg.
					if (roof < box.maxY - EPS) result.add(new AABB(box.minX, roof, box.minZ,
						box.maxX, box.maxY, box.maxZ).move(pos.getX(), pos.getY(), pos.getZ()));
				} else result.add(box.move(pos.getX(), pos.getY(), pos.getZ()));
			}
		});
		return result;
	}

	private static double roofHeight(List<AABB> boxes, AABB leg) {
		double roof = leg.maxY;
		for (AABB box : boxes) {
			if (box.maxX - box.minX > 0.25 && box.maxZ - box.minZ > 0.25
				&& box.minY > leg.minY && box.minY <= leg.maxY + EPS) roof = Math.min(roof, box.minY);
		}
		return roof;
	}

	private static boolean matchingLeg(List<AABB> neighbors, AABB leg, int dx, int dz, double roof) {
		if (neighbors == null) return false;
		for (AABB box : neighbors) {
			if (box.maxX - box.minX > 0.25 || box.maxZ - box.minZ > 0.25) continue;
			boolean x = dx < 0 ? near(box.maxX, 1) : dx > 0 ? near(box.minX, 0)
				: near(box.minX, leg.minX) && near(box.maxX, leg.maxX);
			boolean z = dz < 0 ? near(box.maxZ, 1) : dz > 0 ? near(box.minZ, 0)
				: near(box.minZ, leg.minZ) && near(box.maxZ, leg.maxZ);
			if (x && z && box.minY <= leg.minY + EPS && box.maxY >= roof - EPS) return true;
		}
		return false;
	}

	private static boolean near(double a, double b) { return Math.abs(a - b) < EPS; }
}
