package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import com.wwaypoints.client.label.preset.LabelGlobals;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

class WaypointLabelAnchorTest {
	@Test
	void heightResolutionUsesPresetThenGlobalWithoutRetiredCreationPreferences() {
		ModConfig config = new ModConfig();
		config.labelEyeOffset = 3.0F;
		Waypoint waypoint = new Waypoint("height", BlockPos.ZERO, "height", 0xFFFFFF, "", false, Waypoint.Type.NORMAL);
		LabelGlobals globals = new LabelGlobals();
		globals.labelEyeOffset = Float.NaN;
		waypoint.setLabelGlobals(globals);
		assertEquals(3.0D, WaypointLabelAnchor.heightOffset(config, waypoint));
		config.legacySingleWaypointDefaults = com.google.gson.JsonParser.parseString("{\"overrideLabelStylist\":true,\"labelEyeOffset\":4.0}");
		assertEquals(3.0D, WaypointLabelAnchor.heightOffset(config, waypoint));
		globals.labelEyeOffset = 5.0F;
		waypoint.setLabelGlobals(globals);
		assertEquals(5.0D, WaypointLabelAnchor.heightOffset(config, waypoint));
		globals.labelEyeOffset = Float.NaN;
		waypoint.setLabelGlobals(globals);
		assertEquals(3.0D, WaypointLabelAnchor.heightOffset(config, waypoint));
	}

	@Test
	void fullCubePreservesExistingBaseAndHeightOffset() {
		assertAnchor(new AABB(0, 0, 0, 1, 1, 1), 10.5, 64, -4.5);
	}

	@Test
	void bottomSlabLowersLabelByHalfABlock() {
		assertAnchor(new AABB(0, 0, 0, 1, 0.5, 1), 10.5, 63.5, -4.5);
	}

	@Test
	void topSlabKeepsTheSameClearanceAboveItsTop() {
		assertAnchor(new AABB(0, 0.5, 0, 1, 1, 1), 10.5, 64, -4.5);
	}

	@Test
	void asymmetricModelMovesLabelToItsHorizontalCenter() {
		assertAnchor(new AABB(0, 0, 0.75, 0.25, 0.75, 1), 10.125, 63.75, -4.125);
	}

	@Test
	void tallModelRaisesLabelToKeepClearance() {
		assertAnchor(new AABB(0.375, 0, 0.375, 0.625, 1.5, 0.625), 10.5, 64.5, -4.5);
	}

	@Test
	void clumpUsesUnionCenterAndHighestModelInsteadOfMemberAverage() {
		double[] out = new double[3];
		WaypointLabelAnchor.modelBaseInto(List.of(new BlockPos(0, 10, 0), new BlockPos(1, 10, 0),
			new BlockPos(2, 12, 0)), pos -> pos.getX() == 2
				? new AABB(0, 0, 0.75, 0.25, 0.5, 1) : new AABB(0, 0, 0.75, 1, 0.5, 1), out);
		assertArrayEquals(new double[] {1.125, 11.5, 0.875}, out, 0.000001);
	}

	@Test
	void missingModelUsesCubeFallbackAlongsidePartialClumpMembers() {
		double[] out = new double[3];
		WaypointLabelAnchor.modelBaseInto(List.of(new BlockPos(0, 10, 0), new BlockPos(1, 11, 0)),
			pos -> pos.getX() == 0 ? new AABB(0, 0, 0, 1, 0.5, 1) : null, out);
		assertArrayEquals(new double[] {1, 11, 0.5}, out, 0.000001);
	}

	private static void assertAnchor(AABB bounds, double x, double y, double z) {
		double[] out = new double[3];
		WaypointLabelAnchor.modelBaseInto(List.of(new BlockPos(10, 64, -5)), pos -> bounds, out);
		assertArrayEquals(new double[] {x, y, z}, out, 0.000001);
	}
}
