package com.wwaypoints.client.screen;

import com.wwaypoints.client.WaypointIcons;
import com.wwaypoints.client.WaypointIconDropdownService;
import com.wwaypoints.client.WaypointCustomIconDropdownService;
import com.wwaypoints.client.WaypointLabelPresetService;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.preset.LabelPreset;

import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

final class WaypointListIconDropdownModel {
	private WaypointListIconDropdownModel() {
	}

	static String blockLabel(
		String iconId,
		String multipleDropdownId,
		String defaultDropdownId,
		Supplier<String> defaultPreviewIconId,
		String fallbackIconId
	) {
		if (multipleDropdownId.equals(iconId)) {
			return "Multiple Blocks";
		}
		if (defaultDropdownId.equals(iconId)) {
			return UiDropdown.isRenderingHeader() ? WaypointIcons.displayName(defaultPreviewIconId.get()) : "Default Block";
		}
		return WaypointIcons.displayName(iconId != null && !iconId.isBlank() ? iconId : fallbackIconId);
	}

	static String customLabel(String name, String multipleDropdownId) {
		if (multipleDropdownId.equals(name)) {
			return "Multiple";
		}
		return name != null && !name.isBlank() ? name : "(none)";
	}

	static boolean isDefaultBlock(String iconId, String defaultDropdownId) {
		return defaultDropdownId.equals(iconId);
	}

	static boolean isMultipleBlock(String iconId, String multipleDropdownId) {
		return multipleDropdownId.equals(iconId);
	}

	static boolean isMultipleCustom(String name, String multipleDropdownId) {
		return multipleDropdownId.equals(name);
	}

	static List<String> pinnedBlockIconValues(
		String defaultDropdownId,
		String multipleDropdownId,
		String currentValue,
		List<String> pinnedBlockIcons
	) {
		return WaypointIconDropdownService.pinnedBlockIconValues(
			defaultDropdownId,
			multipleDropdownId,
			currentValue,
			pinnedBlockIcons
		);
	}

	static String blockDropdownValue(String mixedBulkValue, IconElement currentQuickIcon, String defaultDropdownId) {
		return WaypointIconDropdownService.blockDropdownValue(
			mixedBulkValue,
			currentQuickIcon,
			defaultDropdownId,
			WaypointListRules::isDefaultIconId
		);
	}

	static String resolveBlockDropdownIconId(
		String iconId,
		String multipleDropdownId,
		String defaultDropdownId,
		String mixedBulkPreviewIconId,
		String defaultPreviewIconId,
		String fallbackIconId
	) {
		return WaypointIconDropdownService.resolveBlockDropdownIconId(
			iconId,
			multipleDropdownId,
			defaultDropdownId,
			mixedBulkPreviewIconId,
			defaultPreviewIconId,
			fallbackIconId
		);
	}

	static IconElement quickBlockIconElement(
		Waypoint displayedWaypoint,
		boolean createDraftActive,
		Function<Waypoint, IconElement> effectiveIcon,
		Supplier<LabelComposition> draftComposition,
		Supplier<LabelPreset> sourcePreset
	) {
		return WaypointLabelPresetService.currentQuickIconElement(
			displayedWaypoint != null ? effectiveIcon.apply(displayedWaypoint) : null,
			displayedWaypoint == null && createDraftActive && draftComposition != null ? draftComposition.get() : null,
			sourcePreset != null ? sourcePreset.get() : null
		);
	}

	static String mixedBulkBlockDropdownValue(
		List<Waypoint> bulkSelection,
		boolean bulkEditing,
		Function<Waypoint, IconElement> effectiveIcon,
		String multipleDropdownId
	) {
		return WaypointIconDropdownService.mixedBulkDropdownValue(
			explicitBulkBlockIconIds(bulkSelection, bulkEditing, effectiveIcon),
			multipleDropdownId
		);
	}

	static String mixedBulkBlockPreviewIconId(
		List<Waypoint> bulkSelection,
		boolean bulkEditing,
		Function<Waypoint, IconElement> effectiveIcon,
		String fallbackIconId
	) {
		return WaypointIconDropdownService.rotatingValue(
			explicitBulkBlockIconIds(bulkSelection, bulkEditing, effectiveIcon),
			fallbackIconId,
			System.currentTimeMillis()
		);
	}

	static List<String> explicitBulkBlockIconIds(
		List<Waypoint> bulkSelection,
		boolean bulkEditing,
		Function<Waypoint, IconElement> effectiveIcon
	) {
		if (bulkSelection == null || bulkSelection.isEmpty() || !bulkEditing) {
			return List.of();
		}
		return WaypointIconDropdownService.explicitBulkBlockIconIds(
			bulkSelection,
			effectiveIcon,
			WaypointListRules::isDefaultIconId
		);
	}

	static String currentBlockIconId(
		String dropdownValue,
		String multipleDropdownId,
		String defaultDropdownId,
		String mixedBulkPreviewIconId,
		String defaultPreviewIconId,
		String worldBlockIconId,
		IconElement currentQuickIcon,
		String rememberedBlockIconId,
		String defaultBlockIconId
	) {
		return WaypointIconDropdownService.currentBlockIconId(
			dropdownValue,
			multipleDropdownId,
			defaultDropdownId,
			mixedBulkPreviewIconId,
			defaultPreviewIconId,
			worldBlockIconId,
			currentQuickIcon,
			rememberedBlockIconId,
			defaultBlockIconId,
			WaypointListRules::isDefaultIconId
		);
	}

	static String defaultBlockPreviewIconId(
		List<Waypoint> bulkSelection,
		boolean bulkEditing,
		Waypoint displayedStyleTarget,
		Function<Waypoint, String> currentWorldBlockIconId,
		Function<Waypoint, String> rememberedBlockIconId,
		String defaultBlockIconId
	) {
		return WaypointIconDropdownService.rotatingValue(
			defaultBlockPreviewIconIds(
				bulkSelection,
				bulkEditing,
				displayedStyleTarget,
				currentWorldBlockIconId,
				rememberedBlockIconId,
				defaultBlockIconId
			),
			defaultBlockIconId,
			System.currentTimeMillis()
		);
	}

	static List<String> defaultBlockPreviewIconIds(
		List<Waypoint> bulkSelection,
		boolean bulkEditing,
		Waypoint displayedStyleTarget,
		Function<Waypoint, String> currentWorldBlockIconId,
		Function<Waypoint, String> rememberedBlockIconId,
		String defaultBlockIconId
	) {
		return WaypointIconDropdownService.defaultBlockPreviewIconIds(
			bulkSelection,
			bulkEditing,
			displayedStyleTarget,
			currentWorldBlockIconId,
			rememberedBlockIconId,
			defaultBlockIconId
		);
	}

	static String customDropdownValue(String mixedBulkValue, String currentFile) {
		return WaypointCustomIconDropdownService.customDropdownValue(mixedBulkValue, currentFile);
	}

	static List<String> pinnedCustomIconValues(
		String multipleDropdownId,
		String currentValue,
		List<String> availableIcons,
		List<String> pinnedCustomIcons
	) {
		return WaypointCustomIconDropdownService.pinnedCustomIconValues(
			multipleDropdownId,
			currentValue,
			availableIcons,
			pinnedCustomIcons
		);
	}

	static String mixedBulkCustomDropdownValue(
		List<Waypoint> bulkSelection,
		boolean bulkEditing,
		Function<Waypoint, IconElement> effectiveIcon,
		String multipleDropdownId
	) {
		return WaypointCustomIconDropdownService.mixedBulkDropdownValue(
			explicitBulkCustomIconFiles(bulkSelection, bulkEditing, effectiveIcon),
			multipleDropdownId
		);
	}

	static String mixedBulkCustomPreviewFile(
		List<Waypoint> bulkSelection,
		boolean bulkEditing,
		Function<Waypoint, IconElement> effectiveIcon
	) {
		return WaypointCustomIconDropdownService.rotatingNonBlankValue(
			explicitBulkCustomIconFiles(bulkSelection, bulkEditing, effectiveIcon),
			"",
			System.currentTimeMillis()
		);
	}

	static List<String> explicitBulkCustomIconFiles(
		List<Waypoint> bulkSelection,
		boolean bulkEditing,
		Function<Waypoint, IconElement> effectiveIcon
	) {
		if (bulkSelection == null || bulkSelection.isEmpty() || !bulkEditing) {
			return List.of();
		}
		return WaypointCustomIconDropdownService.explicitBulkCustomIconFiles(bulkSelection, effectiveIcon);
	}

	static String customPreviewFile(
		String dropdownValue,
		String multipleDropdownId,
		Supplier<String> mixedPreviewFile,
		Supplier<String> currentFile
	) {
		if (isMultipleCustom(dropdownValue, multipleDropdownId)) {
			return mixedPreviewFile != null ? mixedPreviewFile.get() : "";
		}
		return currentFile != null ? currentFile.get() : "";
	}

	static String customFile(IconElement icon, Supplier<LabelComposition> draft, Supplier<LabelPreset> preset) {
		IconElement resolved = icon;
		if (resolved == null && draft != null) {
			LabelComposition draftComposition = draft.get();
			resolved = draftComposition != null ? draftComposition.icon : null;
		}
		if (resolved == null) {
			LabelPreset sourcePreset = preset != null ? preset.get() : null;
			resolved = sourcePreset != null && sourcePreset.composition != null ? sourcePreset.composition.icon : null;
		}
		return resolved != null && resolved.customIconFile != null ? resolved.customIconFile : "";
	}
}







