package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.SharedFolderFixture;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointSharingCodec;
import com.wwaypoints.client.label.compose.DistanceElement;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.compose.TextElement;
import com.wwaypoints.client.label.preset.LabelGlobals;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SettingsDetachedStylistBaseTest {
	private final WaypointManager friend = SharedFolderFixture.folder("Base");
	private final WaypointManager player = new WaypointManager();
	private final ModConfig cfg = new ModConfig();
	private final SettingsComposerUndoModel history = new SettingsComposerUndoModel(10);
	private final SettingsDetachedStylistBase base = new SettingsDetachedStylistBase();
	private Waypoint waypoint;

	@BeforeEach void openTheEditor() {
		LabelComposition style = new LabelComposition();
		style.icon = new IconElement();
		style.icon.iconId = "minecraft:stone";
		style.text = new TextElement();
		style.distance = new DistanceElement();
		friend.getById("home").setLabelComposition(style);
		friend.getById("home").setLabelGlobals(new LabelGlobals());
		friend.getById("home").setLabelType(Waypoint.LabelType.STYLIST);
		sync();
		waypoint = player.getById("home");
		cfg.defaultLabelComposition = LabelCompositions.deepCopy(waypoint.getLabelComposition());
		LabelGlobals.copy(waypoint.getLabelGlobals()).applyToConfig(cfg);
		base.remember(cfg, cfg.defaultLabelComposition);
		history.ensureBaseline(state());
	}

	@Test void aFriendsIconSurvivesMovingTheDistance() {
		friendPicks("minecraft:diamond");
		IconElement openControl = cfg.defaultLabelComposition.icon;

		moveDistance(5);

		assertEquals("minecraft:diamond", waypoint.getLabelComposition().icon.iconId);
		assertEquals(5, waypoint.getLabelComposition().distance.offsetX);
		assertSame(openControl, cfg.defaultLabelComposition.icon, "Open controls keep editing the shown layer");
	}

	@Test void thePlayersOwnIconStillWins() {
		friendPicks("minecraft:diamond");
		cfg.defaultLabelComposition.icon.iconId = "minecraft:gold_block";
		save();
		assertEquals("minecraft:gold_block", waypoint.getLabelComposition().icon.iconId);
	}

	@Test void undoTakesBackOnlyThePlayersEdit() {
		moveDistance(5);
		friendPicks("minecraft:diamond");
		moveDistance(9);

		undo();
		assertEquals(5, waypoint.getLabelComposition().distance.offsetX);
		assertEquals("minecraft:diamond", waypoint.getLabelComposition().icon.iconId);
		undo();
		assertEquals(0, waypoint.getLabelComposition().distance.offsetX);
		assertEquals("minecraft:diamond", waypoint.getLabelComposition().icon.iconId);
	}

	@Test void aFriendsFadeSurvivesAnotherLabelHeight() {
		LabelGlobals globals = friend.getById("home").getLabelGlobals();
		globals.labelFadeStartBlocks = 40F;
		globals.labelFadeEndBlocks = 20F;
		sync();
		cfg.labelEyeOffset = 4F;
		save();
		assertEquals(40F, waypoint.getLabelGlobals().labelFadeStartBlocks);
		assertEquals(4F, waypoint.getLabelGlobals().labelEyeOffset);
	}

	@Test void editingAloneChangesNothingElse() {
		LabelComposition before = LabelCompositions.deepCopy(waypoint.getLabelComposition());
		moveDistance(5);
		before.distance.offsetX = 5;
		assertTrue(LabelCompositions.equals(before, waypoint.getLabelComposition()));
	}

	private void friendPicks(String icon) {
		friend.getById("home").setLabelComposition(LabelCompositions.deepCopy(waypoint.getLabelComposition()));
		friend.getById("home").getLabelComposition().icon.iconId = icon;
		sync();
	}

	private void sync() {
		WaypointSharingCodec.replaceSharedFolder(player, player.getById("root") == null ? null : "root",
			WaypointSharingCodec.snapshotFolder(friend, "root"));
	}

	private void moveDistance(int x) {
		cfg.defaultLabelComposition.distance.offsetX = x;
		save();
	}

	/** The same order as the editor's save and undo. */
	private void save() {
		base.takeOthersChanges(waypoint, cfg, history);
		history.recordIfChanged(state());
		persist();
	}

	private void undo() {
		base.takeOthersChanges(waypoint, cfg, history);
		history.undo(state()).applyTo(cfg);
		persist();
	}

	private void persist() {
		waypoint.setLabelComposition(LabelCompositions.deepCopy(cfg.defaultLabelComposition));
		waypoint.setLabelGlobals(LabelGlobals.fromConfig(cfg));
		base.remember(cfg, cfg.defaultLabelComposition);
	}

	private SettingsComposerUndoModel.State state() {
		return SettingsComposerUndoModel.State.of(cfg, cfg.defaultLabelComposition);
	}
}
