package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.screen.SettingsConfigUndoModel.Setting;
import com.wwaypoints.client.sharing.ReceivedLabelAppearance;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SettingsConfigUndoModelTest {
	@Test
	void undoAndRedoLeaveOtherSettingsAlone() {
		ModConfig config = new ModConfig();
		config.useBlockModel = true;
		config.waypointMenuSortOrder = ModConfig.WaypointMenuSortOrder.PROXIMITY;
		var undo = new SettingsConfigUndoModel(10);
		undo.push(config, Setting.USE_BLOCK_MODEL);
		config.useBlockModel = false;
		config.waypointMenuSortOrder = ModConfig.WaypointMenuSortOrder.CUSTOM;

		assertEquals(Setting.USE_BLOCK_MODEL, undo.undo(config));
		assertTrue(config.useBlockModel);
		assertEquals(ModConfig.WaypointMenuSortOrder.CUSTOM, config.waypointMenuSortOrder);

		config.waypointMenuSortOrder = ModConfig.WaypointMenuSortOrder.ALPHABETICAL;
		assertEquals(Setting.USE_BLOCK_MODEL, undo.redo(config));
		assertFalse(config.useBlockModel);
		assertEquals(ModConfig.WaypointMenuSortOrder.ALPHABETICAL, config.waypointMenuSortOrder);
	}

	@Test
	void changesAreUndoneInOrderAndANewChangeEndsRedo() {
		ModConfig config = new ModConfig();
		config.useBlockModel = true;
		config.receivedLabelAppearance = ReceivedLabelAppearance.EXACT;
		var undo = new SettingsConfigUndoModel(10);
		assertNull(undo.undo(config));
		undo.push(config, Setting.USE_BLOCK_MODEL);
		config.useBlockModel = false;
		undo.push(config, Setting.RECEIVED_LABEL_APPEARANCE);
		config.receivedLabelAppearance = ReceivedLabelAppearance.BEST_FIT;

		assertEquals(Setting.RECEIVED_LABEL_APPEARANCE, undo.undo(config));
		assertEquals(ReceivedLabelAppearance.EXACT, config.receivedLabelAppearance);
		assertFalse(config.useBlockModel);
		assertEquals(Setting.USE_BLOCK_MODEL, undo.undo(config));
		assertTrue(config.useBlockModel);
		assertNull(undo.undo(config));

		undo.push(config, Setting.USE_BLOCK_MODEL);
		assertNull(undo.redo(config));
	}
}
