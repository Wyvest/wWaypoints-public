package com.wwaypoints.client;

import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import com.wwaypoints.client.screen.WaypointUndoHistoryStore;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import org.slf4j.Logger;

/** Owns the dynamically registered quick-create controllers for label presets. */
public final class PresetQuickWaypointService {
	public interface Context {
		WaypointManager waypointManager();
		ModConfig config();
		ModKeybindings keybindings();
		String foldedContextKey();
		String defaultIconId();
		boolean allowsWaypoint(String waypointId);
		int fallbackColor(Waypoint.Type type);
		void saveWaypoints();
		void notifyNavigationChanged();
		Logger logger();
	}

	private final Context context;
	private long restoreGeneration = LiveBackupRestore.generation();
	private long syncedPresetKeysRevision = -1L;
	private final Map<String, QuickWaypointController> controllers = new LinkedHashMap<>();
	private QuickWaypointController[] activeControllers = new QuickWaypointController[0];

	public PresetQuickWaypointService(Context context) {
		this.context = context;
	}

	public void tick(Minecraft client) {
		if (restoreGeneration != LiveBackupRestore.generation()) {
			controllers.clear();
			activeControllers = new QuickWaypointController[0];
			restoreGeneration = LiveBackupRestore.generation();
			syncedPresetKeysRevision = -1L;
		}
		ModKeybindings keybindings = context.keybindings();
		keybindings.syncPresetCreateKeybindings();
		long keysRevision = keybindings.presetKeysRevision();
		if (syncedPresetKeysRevision != keysRevision) {
			syncControllers(keybindings);
			syncedPresetKeysRevision = keysRevision;
		}
		for (QuickWaypointController controller : activeControllers) {
			controller.tick(client);
		}

		KeyMapping legacyCreate = keybindings.createWaypoint();
		while (legacyCreate != null && KeybindModifierGuard.consumeClick(legacyCreate)) {
			// The legacy mapping is no longer registered; clear any surviving in-memory clicks.
		}
	}

	private void syncControllers(ModKeybindings keybindings) {
		HashSet<String> activePresetIds = new HashSet<>();
		java.util.ArrayList<QuickWaypointController> next = new java.util.ArrayList<>();
		for (Map.Entry<String, KeyMapping> entry : keybindings.presetCreateKeys()) {
			String presetId = entry.getKey();
			if (presetId == null || presetId.isBlank() || entry.getValue() == null) {
				continue;
			}
			activePresetIds.add(presetId);
			next.add(controllerFor(presetId));
		}
		controllers.keySet().removeIf(id -> !activePresetIds.contains(id));
		activeControllers = next.toArray(new QuickWaypointController[0]);
	}

	private QuickWaypointController controllerFor(String presetId) {
		return controllers.computeIfAbsent(presetId, id -> new QuickWaypointController(new QuickWaypointController.Context() {
			@Override public WaypointManager waypointManager() { return context.waypointManager(); }
			@Override public ModConfig config() { return context.config(); }
			@Override public KeyMapping createWaypointKey() { return context.keybindings().presetCreateKey(id); }
			@Override public String foldedContextKeyForCurrent() { return context.foldedContextKey(); }
			@Override public String defaultIconId() { return context.defaultIconId(); }
			@Override public boolean allowsWaypointInWaypointMenuNavigationScope(String waypointId) { return context.allowsWaypoint(waypointId); }
			@Override public int pickNewWaypointColor(Waypoint.Type type) { return colorForPreset(id, type); }
			@Override public void initializeNewWaypoint(BlockPos pos, Waypoint waypoint) { applyPreset(waypoint, LabelPresetStore.findById(id)); }
			@Override public void placeNewUserWaypointInParty(Waypoint waypoint) {
				com.wwaypoints.client.sharing.PartyNewWaypointPlacement.placeCurrent(context.waypointManager(), context.config(), waypoint);
			}
			@Override public void saveWaypoints() { context.saveWaypoints(); }
			@Override public void notifyWaypointsChanged() {
				// A transfer may save the old world before the paint key is released.
				WaypointFileEdit.notePendingEdit();
				WaypointUndoHistoryStore.invalidateDimension(com.wwaypoints.WaypointsClient.getActiveDimensionId());
				com.wwaypoints.client.sharing.WaypointSharingService.get().onLocalWaypointsChanged();
			}
			@Override public void notifyWaypointMenuNavigationChangedIfOpen() { context.notifyNavigationChanged(); }
			@Override public Logger logger() { return context.logger(); }
		}));
	}

	private int colorForPreset(String presetId, Waypoint.Type type) {
		LabelPreset preset = LabelPresetStore.findById(presetId);
		return LabelPresetColorService.assignmentRgb(preset, () -> context.fallbackColor(type));
	}

	private static void applyPreset(Waypoint waypoint, LabelPreset preset) {
		if (waypoint == null || preset == null) {
			return;
		}
		WaypointLabelPresetService.applyPresetBlockProperties(waypoint, preset);
		if (LabelPresetStore.isBlockOnlyPreset(preset)) {
			waypoint.clearSourcePresetId();
			waypoint.clearLabelComposition();
			waypoint.clearLabelGlobals();
			waypoint.setDisplayMode(Waypoint.DisplayMode.BLOCK_ONLY);
			return;
		}
		waypoint.setSourcePresetId(preset.id);
		waypoint.clearLabelComposition();
		waypoint.clearLabelGlobals();
		waypoint.setLabelType(Waypoint.LabelType.STYLIST);
		waypoint.setDisplayMode(preset.blockRender ? Waypoint.DisplayMode.BOTH : Waypoint.DisplayMode.LABEL_ONLY);
	}
}
