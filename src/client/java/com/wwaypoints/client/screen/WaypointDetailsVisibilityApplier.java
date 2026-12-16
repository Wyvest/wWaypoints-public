package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.preset.LabelPreset;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

final class WaypointDetailsVisibilityApplier {
	private WaypointDetailsVisibilityApplier() {
	}

	static void updateSectionAndPresetControls(Controls controls, SectionState state) {
		if (state.bulkEditing()) {
			setWidgetVisibleAndActive(controls.createButton(), false, false);
			setWidgetVisibleAndActive(controls.deleteButton(), true, true);
		} else {
			WidgetVisibility.set(controls.createButton(), !state.hasSelection());
		}
		setWidgetVisibleAndActive(controls.blockHeaderWidget(), state.showBlockSection(), state.showBlockSection());
		setWidgetVisibleAndActive(controls.blockToggleRow(), state.showBlockSection(), state.showBlockSection());
		setWidgetVisibleAndActive(controls.settingsGroupSpacer(), state.showBlockSection(), state.showBlockSection());
		setWidgetVisibleAndActive(controls.propertiesHeaderWidget(), true, false);
		setWidgetVisibleAndActive(controls.labelHeaderWidget(), state.supportsLabels(), state.supportsLabels());
		setWidgetVisibleAndActive(controls.labelToggleRow(), state.supportsLabels(), state.supportsLabels());
		if (controls.labelPresetDropdown() != null) {
			boolean folderStyleTarget = state.displayedStyleTarget() != null
				&& state.displayedStyleTarget().getType() == Waypoint.Type.FOLDER;
			boolean lockedSpecialPreset = state.representativeUsesLockedSpecialPreset().getAsBoolean();
			String bulkPresetStatus = state.currentBulkWaypointStyleStatus().get();
			controls.labelPresetDropdown().setValues(state.visibleLabelPresetChoices().get());
			controls.labelPresetDropdown().setHeaderLabelOverride("Multiple presets".equals(bulkPresetStatus) ? "Multiple presets" : null);
			controls.labelPresetDropdown().setValue(state.currentSourcePreset().get());
			WidgetVisibility.set(controls.labelPresetDropdown(), state.supportsLabels() && !folderStyleTarget);
			controls.labelPresetDropdown().active = state.labelEnabled()
				&& !state.selectionLocked()
				&& !lockedSpecialPreset
				&& !folderStyleTarget;
		}
		setWidgetVisibleAndActive(
			controls.presetCaptionWidget(),
			controls.labelPresetDropdown() != null && WidgetVisibility.get(controls.labelPresetDropdown()),
			false
		);
		if (controls.managePresetsButton() != null) {
			WidgetVisibility.set(controls.managePresetsButton(), controls.labelPresetDropdown() != null && WidgetVisibility.get(controls.labelPresetDropdown()));
			controls.managePresetsButton().active = WidgetVisibility.get(controls.managePresetsButton()) && state.labelEnabled() && !state.selectionLocked();
		}
	}

	static void updateIconCustomizationControls(Controls controls, IconState state) {
		if (controls.labelIconTypeDropdown() != null) {
			controls.labelIconTypeDropdown().setHeaderLabelOverride(state.multipleIconTypes() ? "Multiple" : null);
			controls.labelIconTypeDropdown().setValue(state.source());
			WidgetVisibility.set(controls.labelIconTypeDropdown(), state.hasIconLayer() && !state.folderSelected());
			controls.labelIconTypeDropdown().active = WidgetVisibility.get(controls.labelIconTypeDropdown())
				&& state.canCustomize()
				&& state.labelControlsEnabled();
		}
		setWidgetVisibleAndActive(
			controls.iconTypeCaptionWidget(),
			controls.labelIconTypeDropdown() != null && WidgetVisibility.get(controls.labelIconTypeDropdown()),
			false
		);
		updateColorPickerControls(controls, state.colorState());
		updateIconSourceControls(controls, state);
		if (controls.labelCustomizeButton() != null) {
			WidgetVisibility.set(controls.labelCustomizeButton(), state.showCustomizeControls() && !state.folderSelected());
			controls.labelCustomizeButton().active = state.canCustomize() && state.labelControlsEnabled();
			controls.labelCustomizeButton().setMessage(Component.empty());
		}
		if (controls.labelTypeDropdown() != null) {
			controls.labelTypeDropdown().setValue(WaypointListRules.normalizeLabelType(state.labelType()));
			setWidgetVisibleAndActive(controls.labelTypeDropdown(), false, false);
		}
	}

	static void updatePropertyAndQuickControls(Controls controls, PropertyState state) {
		setWidgetVisibleAndActive(
			controls.openClumpToggleButton(),
			state.clumpSelected(),
			state.clumpSelected() && !state.selectionLocked()
		);
		setWidgetVisibleAndActive(controls.deleteOnArrivalToggleButton(), false, false);
		controls.deleteOnArrivalToggleButton().setMessage(state.deleteOnArrivalLabel().get());
		setWidgetVisibleAndActive(
			controls.groupCollapseDistanceSlider(),
			state.groupSelected(),
			state.groupSelected() && !state.selectionLocked()
		);
		if (state.groupSelected()) {
			controls.groupCollapseDistanceSlider().refresh();
		}
		setWidgetVisibleAndActive(
			controls.folderKeybindRow(),
			state.folderSelected() && state.hasSelection() && !state.bulkEditing(),
			state.folderSelected() && state.hasSelection() && !state.bulkEditing() && !state.selectionLocked()
		);
		setWidgetVisibleAndActive(controls.propertiesHeaderWidget(), false, false);
		setWidgetVisibleAndActive(
			controls.lockedToggleRow(),
			(state.hasSelection() || state.bulkEditing()) && !state.sharedFolderSelected(),
			(state.hasSelection() || state.bulkEditing()) && !state.sharedFolderSelected()
		);
		setWidgetVisibleAndActive(controls.iconButton(), false, false);
		controls.iconButton().setMessage(state.iconLabel().get());
		boolean showBlockSettings = state.supportsBlocks();
		if (controls.blockToggleRow() != null && state.blockSettingsLocked()) {
			controls.blockToggleRow().active = false;
		}
		setWidgetVisibleAndActive(controls.throughWallsRow(), showBlockSettings, showBlockSettings && state.blockEnabled() && !state.blockSettingsLocked());
		setWidgetVisibleAndActive(controls.outlineThicknessSlider(), false, false);
		controls.outlineThicknessSlider().refresh();
		setWidgetVisibleAndActive(controls.iconScaleSlider(), false, false);
		controls.iconScaleSlider().refresh();
		setWidgetVisibleAndActive(controls.showDistanceRow(), false, false);
		boolean showFade = state.showQuickLabelFadeRange()
			&& state.supportsLabels()
			&& !state.folderSelected()
			&& state.labelType() != Waypoint.LabelType.STYLIST;
		setWidgetVisibleAndActive(
			controls.labelFadeRangeSlider(),
			showFade,
			showFade && state.labelEnabled() && !state.selectionLocked()
		);
		if (state.selectionLocked()) {
			disableLockedDetailWidgets(controls);
		}
	}

	static void hideForMultiSelection(Controls controls) {
		setWidgetVisibleAndActive(controls.createButton(), false, false);
		setWidgetVisibleAndActive(controls.deleteButton(), false, false);
		setWidgetVisibleAndActive(controls.blockHeaderWidget(), false, false);
		setWidgetVisibleAndActive(controls.blockToggleRow(), false, false);
		setWidgetVisibleAndActive(controls.throughWallsRow(), false, false);
		setWidgetVisibleAndActive(controls.outlineThicknessSlider(), false, false);
		setWidgetVisibleAndActive(controls.settingsGroupSpacer(), false, false);
		setWidgetVisibleAndActive(controls.labelHeaderWidget(), false, false);
		setWidgetVisibleAndActive(controls.labelToggleRow(), false, false);
		setWidgetVisibleAndActive(controls.colorCaptionWidget(), false, false);
		setWidgetVisibleAndActive(controls.labelPresetDropdown(), false, false);
		setWidgetVisibleAndActive(controls.presetCaptionWidget(), false, false);
		setWidgetVisibleAndActive(controls.managePresetsButton(), false, false);
		setWidgetVisibleAndActive(controls.labelIconTypeDropdown(), false, false);
		setWidgetVisibleAndActive(controls.iconTypeCaptionWidget(), false, false);
		setWidgetVisibleAndActive(controls.blockIconDropdown(), false, false);
		setWidgetVisibleAndActive(controls.customIconDropdown(), false, false);
		setWidgetVisibleAndActive(controls.initialIconPreviewAnchor(), false, false);
		setWidgetVisibleAndActive(controls.blockIconCaptionWidget(), false, false);
		setWidgetVisibleAndActive(controls.labelIconValueButton(), false, false);
		setWidgetVisibleAndActive(controls.labelCustomizeButton(), false, false);
		setWidgetVisibleAndActive(controls.labelTypeDropdown(), false, false);
		setWidgetVisibleAndActive(controls.iconButton(), false, false);
		setWidgetVisibleAndActive(controls.labelFadeRangeSlider(), false, false);
		setWidgetVisibleAndActive(controls.showDistanceRow(), false, false);
		setWidgetVisibleAndActive(controls.iconScaleSlider(), false, false);
		setWidgetVisibleAndActive(controls.openClumpToggleButton(), false, false);
		setWidgetVisibleAndActive(controls.deleteOnArrivalToggleButton(), false, false);
		setWidgetVisibleAndActive(controls.propertiesHeaderWidget(), false, false);
		setWidgetVisibleAndActive(controls.groupCollapseDistanceSlider(), false, false);
		setWidgetVisibleAndActive(controls.folderKeybindRow(), false, false);
		setWidgetVisibleAndActive(controls.lockedToggleRow(), false, false);
	}

	private static void updateColorPickerControls(Controls controls, ColorState state) {
		if (controls.colorEyedropperButton() != null) {
			WidgetVisibility.set(controls.colorEyedropperButton(), state.hasSelection() || state.bulkEditing() || !state.bulkEditing());
			controls.colorEyedropperButton().active = WidgetVisibility.get(controls.colorEyedropperButton()) && !state.selectionLocked();
			if (state.selectionLocked()) {
				state.closeForLockedSelection().run();
			}
		}
		if (controls.colorCaptionWidget() != null) {
			WidgetVisibility.set(controls.colorCaptionWidget(), !state.commonBulkFieldsEditorActive().getAsBoolean()
				&& !state.groupSelected()
				&& !state.folderSelected()
				&& controls.colorEyedropperButton() != null
				&& WidgetVisibility.get(controls.colorEyedropperButton()));
			controls.colorCaptionWidget().active = false;
		}
	}

	private static void updateIconSourceControls(Controls controls, IconState state) {
		if (controls.blockIconDropdown() != null) {
			controls.blockIconDropdown().setValues(state.pinnedBlockIconValues().get());
			controls.blockIconDropdown().setValue(state.currentBlockIconDropdownValue().get());
			WidgetVisibility.set(controls.blockIconDropdown(), state.hasIconLayer()
				&& !state.multipleIconTypes()
				&& state.source() == IconElement.Source.BLOCK
				&& !state.folderSelected());
			controls.blockIconDropdown().active = WidgetVisibility.get(controls.blockIconDropdown())
				&& state.canCustomize()
				&& state.labelControlsEnabled();
		}
		if (controls.customIconDropdown() != null) {
			controls.customIconDropdown().setValues(state.pinnedCustomIconValues().get());
			controls.customIconDropdown().setValue(state.currentCustomIconDropdownValue().get());
			WidgetVisibility.set(controls.customIconDropdown(), state.hasIconLayer()
				&& !state.multipleIconTypes()
				&& state.source() == IconElement.Source.CUSTOM
				&& !state.folderSelected());
			controls.customIconDropdown().active = WidgetVisibility.get(controls.customIconDropdown())
				&& state.canCustomize()
				&& state.labelControlsEnabled();
		}
		if (controls.initialIconPreviewAnchor() != null) {
			WidgetVisibility.set(controls.initialIconPreviewAnchor(), state.hasIconLayer()
				&& (state.multipleIconTypes() || state.source() == IconElement.Source.FIRST_LETTER)
				&& !state.folderSelected());
			controls.initialIconPreviewAnchor().active = false;
		}
		updateIconSourceCaption(controls, state.bulkEditing(), state.multipleIconTypes(), state.source());
		if (controls.labelIconValueButton() != null) {
			WidgetVisibility.set(controls.labelIconValueButton(), state.hasIconLayer()
				&& !state.multipleIconTypes()
				&& state.source() != IconElement.Source.FIRST_LETTER
				&& !state.folderSelected());
			controls.labelIconValueButton().active = WidgetVisibility.get(controls.labelIconValueButton())
				&& state.canCustomize()
				&& state.labelControlsEnabled();
			controls.labelIconValueButton().setMessage(Component.literal("Browse"));
		}
	}

	private static void updateIconSourceCaption(
		Controls controls,
		boolean bulkEditing,
		boolean multipleIconTypes,
		IconElement.Source source
	) {
		if (controls.blockIconCaptionWidget() == null) {
			return;
		}
		WidgetVisibility.set(controls.blockIconCaptionWidget(), (controls.blockIconDropdown() != null && WidgetVisibility.get(controls.blockIconDropdown()))
			|| (controls.customIconDropdown() != null && WidgetVisibility.get(controls.customIconDropdown()))
			|| (controls.initialIconPreviewAnchor() != null && WidgetVisibility.get(controls.initialIconPreviewAnchor())));
		boolean genericBulkPreview = bulkEditing
			&& controls.initialIconPreviewAnchor() != null
			&& WidgetVisibility.get(controls.initialIconPreviewAnchor());
		String caption = (multipleIconTypes || genericBulkPreview) ? "Preview" : switch (source) {
			case CUSTOM -> "Image";
			case FIRST_LETTER -> "Initial Preview";
			default -> "Block";
		};
		controls.blockIconCaptionWidget().setText(caption);
		controls.blockIconCaptionWidget().active = false;
	}

	private static void disableLockedDetailWidgets(Controls controls) {
		for (AbstractWidget widget : controls.detailsScrollState().widgets()) {
			if (widget != null
				&& WidgetVisibility.get(widget)
				&& widget != controls.createButton()
				&& widget != controls.deleteButton()
				&& widget != controls.lockedToggleRow()) {
				widget.active = false;
			}
		}
	}

	private static void setWidgetVisibleAndActive(AbstractWidget widget, boolean visible, boolean active) {
		if (widget != null) {
			WidgetVisibility.set(widget, visible);
			widget.active = active;
		}
	}

	record Controls(
		AbstractWidget createButton,
		AbstractWidget deleteButton,
		SectionHeaderWidget blockHeaderWidget,
		ToggleRowWidget blockToggleRow,
		AbstractWidget settingsGroupSpacer,
		SectionHeaderWidget propertiesHeaderWidget,
		SectionHeaderWidget labelHeaderWidget,
		ToggleRowWidget labelToggleRow,
		UiDropdown<LabelPreset> labelPresetDropdown,
		CaptionWidget presetCaptionWidget,
		UiButton managePresetsButton,
		UiDropdown<IconElement.Source> labelIconTypeDropdown,
		CaptionWidget iconTypeCaptionWidget,
		AbstractWidget colorEyedropperButton,
		CaptionWidget colorCaptionWidget,
		UiDropdown<String> blockIconDropdown,
		UiDropdown<String> customIconDropdown,
		AbstractWidget initialIconPreviewAnchor,
		CaptionWidget blockIconCaptionWidget,
		AbstractWidget labelIconValueButton,
		AbstractWidget labelCustomizeButton,
		UiDropdown<Waypoint.LabelType> labelTypeDropdown,
		AbstractWidget openClumpToggleButton,
		AbstractWidget deleteOnArrivalToggleButton,
		WaypointRangedFloatSlider groupCollapseDistanceSlider,
		AbstractWidget folderKeybindRow,
		ToggleRowWidget lockedToggleRow,
		AbstractWidget iconButton,
		ToggleRowWidget throughWallsRow,
		WaypointRangedFloatSlider outlineThicknessSlider,
		WaypointRangedFloatSlider iconScaleSlider,
		ToggleRowWidget showDistanceRow,
		UiRangeSlider labelFadeRangeSlider,
		DetailsScrollState detailsScrollState
	) {
	}

	record SectionState(
		boolean bulkEditing,
		boolean hasSelection,
		boolean showBlockSection,
		boolean supportsLabels,
		boolean labelEnabled,
		boolean selectionLocked,
		Waypoint displayedStyleTarget,
		Supplier<List<LabelPreset>> visibleLabelPresetChoices,
		Supplier<LabelPreset> currentSourcePreset,
		BooleanSupplier representativeUsesLockedSpecialPreset,
		Supplier<String> currentBulkWaypointStyleStatus
	) {
	}

	record IconState(
		boolean bulkEditing,
		boolean folderSelected,
		boolean showCustomizeControls,
		boolean canCustomize,
		boolean hasIconLayer,
		boolean labelControlsEnabled,
		boolean multipleIconTypes,
		Waypoint.LabelType labelType,
		IconElement.Source source,
		ColorState colorState,
		Supplier<List<String>> pinnedBlockIconValues,
		Supplier<String> currentBlockIconDropdownValue,
		Supplier<List<String>> pinnedCustomIconValues,
		Supplier<String> currentCustomIconDropdownValue
	) {
	}

	record ColorState(
		boolean hasSelection,
		boolean bulkEditing,
		boolean groupSelected,
		boolean folderSelected,
		boolean selectionLocked,
		BooleanSupplier commonBulkFieldsEditorActive,
		Runnable closeForLockedSelection
	) {
	}

	record PropertyState(
		boolean hasSelection,
		boolean bulkEditing,
		boolean groupSelected,
		boolean supportsLabels,
		boolean supportsBlocks,
		boolean blockEnabled,
		boolean labelEnabled,
		boolean selectionLocked,
		boolean folderSelected,
		boolean sharedFolderSelected,
		Waypoint.LabelType labelType,
		boolean showQuickLabelFadeRange,
		boolean showQuickRenderThroughWalls,
		boolean clumpSelected,
		boolean blockSettingsLocked,
		Supplier<Component> deleteOnArrivalLabel,
		Supplier<Component> iconLabel
	) {
	}
}







