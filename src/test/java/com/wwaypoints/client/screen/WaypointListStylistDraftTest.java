package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.screen.WaypointListStylistPresetActions.StylistDraft;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WaypointListStylistDraftTest {
	private static final int RED = 0xFF0000;

	private static Waypoint draftWaypoint(String name) {
		return new Waypoint("create-draft", BlockPos.ZERO, name, RED, "minecraft:stone", false, Waypoint.Type.NORMAL);
	}

	private static LabelPreset preset() {
		LabelPreset preset = new LabelPreset();
		preset.composition = LabelCompositions.defaultComposition();
		preset.globals = new LabelGlobals();
		return preset;
	}

	@Test
	void aNameAndColorChosenInTheStylistReachTheNewWaypoint() {
		Waypoint waypoint = draftWaypoint("Home");
		waypoint.setName("Castle");
		waypoint.setColorHsv(240, 1, 1);

		StylistDraft draft = StylistDraft.of(waypoint, "Home", RED, preset());

		assertEquals("Castle", draft.name());
		assertTrue(draft.recolored());
	}

	@Test
	void anUntouchedNameAndColorLeaveTheFormAlone() {
		StylistDraft unnamed = StylistDraft.of(draftWaypoint("New Waypoint"), "", RED, preset());
		assertEquals("", unnamed.name());
		assertFalse(unnamed.recolored());
		assertEquals(" Home ", StylistDraft.of(draftWaypoint("Home"), " Home ", RED, preset()).name());
	}

	@Test
	void restoringThePresetClearsTheDraftStyle() {
		StylistDraft draft = StylistDraft.of(draftWaypoint("Home"), "Home", RED, preset());
		assertNull(draft.composition());
		assertNull(draft.globals());
		assertFalse(draft.labelTouched());
	}

	@Test
	void aCustomStyleIsStillCarriedOver() {
		Waypoint waypoint = draftWaypoint("Home");
		var composition = LabelCompositions.defaultComposition();
		composition.groupOffsetX = 12;
		waypoint.setLabelComposition(composition);
		LabelGlobals globals = new LabelGlobals();
		waypoint.setLabelGlobals(globals);

		StylistDraft draft = StylistDraft.of(waypoint, "Home", RED, preset());

		assertTrue(LabelCompositions.equals(composition, draft.composition()));
		assertNotSame(composition, draft.composition());
		assertTrue(LabelGlobals.equals(globals, draft.globals()));
		assertTrue(draft.labelTouched());

		waypoint.setLabelComposition(LabelCompositions.defaultComposition());
		assertFalse(StylistDraft.of(waypoint, "Home", RED, preset()).labelTouched());
	}
}
