package com.wwaypoints.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;

import com.wwaypoints.client.label.preset.LabelGlobals;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

final class WaypointTemplatePreviewTest {
	@Test
	void previewUsesSavedAppearanceAndCopiesEditableLabelSettings() {
		var member = new WaypointTemplates.Member();
		member.type = Waypoint.Type.CLUMP;
		member.name = "Spawn";
		member.hueDeg = 120;
		member.saturation = 1;
		member.value = 1;
		member.iconId = "minecraft:grass_block";
		member.displayMode = Waypoint.DisplayMode.LABEL_ONLY;
		member.fillOpacityPercentOverride = 30;
		member.outlineOpacityPercentOverride = 65;
		member.sourcePresetId = "saved";
		member.labelGlobals = new LabelGlobals();

		var waypoint = WaypointTemplateService.previewMember(member, "preview", BlockPos.ZERO);

		assertEquals(Waypoint.Type.CLUMP, waypoint.getType());
		assertEquals("Spawn", waypoint.getName());
		assertEquals(0x00FF00, waypoint.getColor());
		assertEquals(member.iconId, waypoint.getIconId());
		assertEquals(Waypoint.DisplayMode.LABEL_ONLY, waypoint.getDisplayMode());
		assertEquals(30, waypoint.getFillOpacityPercentOverride());
		assertEquals(65, waypoint.getOutlineOpacityPercentOverride());
		assertEquals("saved", waypoint.getSourcePresetId());
		assertEquals(Waypoint.LabelType.STYLIST, waypoint.getLabelType());
		assertNotSame(member.labelGlobals, waypoint.getLabelGlobals());
	}
}
