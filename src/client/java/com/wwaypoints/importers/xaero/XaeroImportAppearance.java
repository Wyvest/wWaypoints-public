package com.wwaypoints.importers.xaero;

import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import com.wwaypoints.client.screen.*;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import java.util.ArrayList;
import java.util.List;

/** Optional inline appearance controls; import/source lifecycle stays with the screen. */
final class XaeroImportAppearance {
    private static final int ROW_H = 20, GAP = 6;
    private final XaeroImportScreen owner;
    boolean addBlockDisplays;
    String selectedLabelPresetId = "";
    XaeroWaypointImporter.IconMode iconMode = XaeroWaypointImporter.IconMode.INITIAL;
    XaeroWaypointImporter.BlockIconMode blockIconMode = XaeroWaypointImporter.BlockIconMode.WAYPOINT_BLOCK;
    String fixedBlockIconId = "minecraft:grass_block";
    String customIconFile = "";
    XaeroWaypointImporter.LabelHeightSource labelHeightSource = XaeroWaypointImporter.LabelHeightSource.PRESET;
    XaeroImportAppearance(XaeroImportScreen owner) { this.owner = owner; }
    String summary() { return LabelPresetStore.displayName(LabelPresetStore.findById(selectedLabelPresetId)); }

	int build(int x, int y, int w, int controlX, int controlW) {
		int toggleW = 28, toggleH = 12;
		int toggleX = controlX + controlW - toggleW;

		UiToggle blockDisplaysToggle = new UiToggle(toggleX, y + (ROW_H - toggleH) / 2, toggleW, toggleH,
			() -> addBlockDisplays,
			v -> addBlockDisplays = v != null && v
		);
		owner.addFormWidget(blockDisplaysToggle, y, ROW_H);
		owner.addFormLabel("Block markers", x, y + 6);
		owner.blockTipX = x;
		owner.blockTipY = y;
		owner.blockTipW = w;
		owner.blockTipH = ROW_H;
		y += ROW_H + GAP;

		LabelPreset selectedPreset = LabelPresetStore.findById(selectedLabelPresetId);
		List<LabelPreset> presets = visiblePresetChoices(selectedPreset);
		UiDropdown<LabelPreset> presetDd = new UiDropdown<>(controlX, y, controlW, ROW_H,
			presets,
			selectedPreset,
			p -> LabelPresetStore.displayName(p),
			p -> {
				if (p != null && p.id != null) {
					selectedLabelPresetId = p.id;
				}
				owner.rebuildForm();
			}
		);
		owner.addFormWidget(presetDd);
		owner.addFormLabel("Label preset", x, y + 6);
		y += ROW_H + GAP;

		UiDropdown<XaeroWaypointImporter.LabelHeightSource> heightDd = new UiDropdown<>(controlX, y, controlW, ROW_H,
			List.of(XaeroWaypointImporter.LabelHeightSource.PRESET, XaeroWaypointImporter.LabelHeightSource.XAERO),
			labelHeightSource,
			v -> v == XaeroWaypointImporter.LabelHeightSource.XAERO ? "Xaero default height" : "From label preset",
			v -> labelHeightSource = v != null ? v : XaeroWaypointImporter.LabelHeightSource.PRESET
		);
		owner.addFormWidget(heightDd);
		owner.addFormLabel("Label height", x, y + 6);
		return addIconImportOptions(x, y + ROW_H + GAP, controlX, controlW);
	}

	private int addIconImportOptions(int x, int y, int controlX, int controlW) {
		LabelPreset selectedPreset = LabelPresetStore.findById(selectedLabelPresetId);
		if (!XaeroWaypointImporter.presetHasVisibleIcon(selectedPreset)) {
			return y;
		}
		UiDropdown<XaeroWaypointImporter.IconMode> iconModeDd = new UiDropdown<>(controlX, y, controlW, ROW_H,
			List.of(XaeroWaypointImporter.IconMode.INITIAL, XaeroWaypointImporter.IconMode.BLOCK, XaeroWaypointImporter.IconMode.CUSTOM),
			iconMode,
			v -> switch (v != null ? v : XaeroWaypointImporter.IconMode.INITIAL) {
				case INITIAL -> "First letter";
				case BLOCK -> "Block icon";
				case CUSTOM -> "Custom image for all";
			},
			v -> {
				iconMode = v != null ? v : XaeroWaypointImporter.IconMode.INITIAL;
				owner.rebuildForm();
			}
		);
		owner.addFormWidget(iconModeDd);
		owner.addFormLabel("Icon source", x, y + 6);
		y += ROW_H + GAP;
		if (iconMode == XaeroWaypointImporter.IconMode.BLOCK) {
			return addBlockIconOptions(x, y, controlX, controlW);
		}
		if (iconMode == XaeroWaypointImporter.IconMode.CUSTOM) {
			UiButton customBtn = new UiButton(controlX, y, controlW, ROW_H, Component.literal(customIconFile == null || customIconFile.isBlank() ? "Choose custom image" : customIconFile), () -> {
				if (Minecraft.getInstance() != null) {
					ScreenPopupHost.open(owner, new CustomIconPickerScreen(owner, name -> {
						customIconFile = name != null ? name : "";
						owner.rebuildForm();
					}, customIconFile));
				}
			});
			owner.addFormWidget(customBtn);
			owner.addFormLabel("Custom image", x, y + 6);
			y += ROW_H + GAP;
		}
		return y;
	}

	private int addBlockIconOptions(int x, int y, int controlX, int controlW) {
		UiDropdown<XaeroWaypointImporter.BlockIconMode> blockModeDd = new UiDropdown<>(controlX, y, controlW, ROW_H,
			List.of(XaeroWaypointImporter.BlockIconMode.WAYPOINT_BLOCK, XaeroWaypointImporter.BlockIconMode.SET_BLOCK_FOR_ALL),
			blockIconMode,
			v -> v == XaeroWaypointImporter.BlockIconMode.SET_BLOCK_FOR_ALL ? "Set block for all" : "Use waypoint block",
			v -> {
				blockIconMode = v != null ? v : XaeroWaypointImporter.BlockIconMode.WAYPOINT_BLOCK;
				owner.rebuildForm();
			}
		);
		owner.addFormWidget(blockModeDd);
		owner.addFormLabel("Block source", x, y + 6);
		y += ROW_H + GAP;

		if (blockIconMode == XaeroWaypointImporter.BlockIconMode.SET_BLOCK_FOR_ALL) {
			UiIconButton blockBtn = new UiIconButton(controlX, y, controlW, ROW_H, () -> {
				if (Minecraft.getInstance() != null) {
					ScreenPopupHost.open(owner, new IconPickerScreen(owner, id -> {
						if (id != null && !id.isBlank()) fixedBlockIconId = id;
						owner.rebuildForm();
					}, false, null));
				}
			}, () -> fixedBlockIconId, () -> Component.literal(com.wwaypoints.client.WaypointIcons.displayName(fixedBlockIconId)));
			owner.addFormWidget(blockBtn);
			owner.addFormLabel("Block", x, y + 6);
			y += ROW_H + GAP;
		}
		return y;
	}

	void normalizePresetSelection() {
		LabelPreset preset = LabelPresetStore.findById(selectedLabelPresetId);
		if (preset == null) {
			preset = LabelPresetStore.defaultPreset();
		}
		if (preset == null) {
			List<LabelPreset> presets = LabelPresetStore.myPresets();
			preset = presets.isEmpty() ? null : presets.get(0);
		}
		selectedLabelPresetId = preset != null && preset.id != null ? preset.id : "";
	}

	private List<LabelPreset> visiblePresetChoices(LabelPreset selected) {
		ArrayList<LabelPreset> presets = new ArrayList<>(LabelPresetStore.visiblePresets());
		if (selected != null && selected.id != null) {
			boolean present = false;
			for (LabelPreset p : presets) {
				if (p != null && selected.id.equals(p.id)) {
					present = true;
					break;
				}
			}
			if (!present) presets.add(0, selected);
		}
		return presets;
	}

}
