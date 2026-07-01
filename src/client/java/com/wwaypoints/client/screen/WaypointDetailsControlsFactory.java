package com.wwaypoints.client.screen;

import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.Waypoint;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

final class WaypointDetailsControlsFactory {
	private WaypointDetailsControlsFactory() {
	}

	static LabelPresetControls labelPresetControls(
		int x,
		int y,
		int width,
		int buttonHeight,
		Font font,
		LabelPreset currentPreset,
		BooleanSupplier labelEnabled,
		Runnable toggleLabelEnabled,
		Function<LabelPreset, String> labeler,
		Consumer<LabelPreset> applyPreset,
		Runnable openPresetLibrary,
		Consumer<AbstractWidget> addWidget,
		BiConsumer<AbstractWidget, DetailsColumn> registerWidget
	) {
		int w = Math.max(0, width);
		SectionHeaderWidget labelHeaderWidget = new SectionHeaderWidget(x, y, w, 20, "Label");
		add(addWidget, registerWidget, labelHeaderWidget, DetailsColumn.LABEL);

		ToggleRowWidget labelToggleRow = new ToggleRowWidget(
			x,
			y,
			w,
			buttonHeight,
			"Visible",
			labelEnabled,
			toggleLabelEnabled,
			(guiGraphics, iconX, iconY, size, active) -> WaypointDetailsPanelRenderer.renderEyeToggleIcon(
				guiGraphics,
				iconX,
				iconY,
				size,
				active,
				labelEnabled != null && labelEnabled.getAsBoolean()
			)
		);
		add(addWidget, registerWidget, labelToggleRow, DetailsColumn.LABEL);

		CaptionWidget colorCaptionWidget = new CaptionWidget(x, y, w, font.lineHeight, "Waypoint Color");
		add(addWidget, registerWidget, colorCaptionWidget, DetailsColumn.LABEL);

		CaptionWidget presetCaptionWidget = new CaptionWidget(x, y, w, font.lineHeight, "Preset");
		add(addWidget, registerWidget, presetCaptionWidget, DetailsColumn.LABEL);

		LabelPresetStore.ensureLoaded();
		UiDropdown<LabelPreset> labelPresetDropdown = new UiDropdown<>(
			x,
			y,
			w,
			buttonHeight,
			LabelPresetStore.visiblePresets(),
			currentPreset,
			labeler,
			applyPreset,
			UiDropdown.Style.EMBEDDED_ROW
		);
		add(addWidget, registerWidget, labelPresetDropdown, DetailsColumn.LABEL);

		UiButton managePresetsButton = new UiButton(x, y, w, buttonHeight, Component.literal("Manage Presets"), openPresetLibrary, true);
		add(addWidget, registerWidget, managePresetsButton, DetailsColumn.LABEL);

		return new LabelPresetControls(
			labelHeaderWidget,
			labelToggleRow,
			colorCaptionWidget,
			presetCaptionWidget,
			labelPresetDropdown,
			managePresetsButton
		);
	}

	static LabelBehaviorControls labelBehaviorControls(
		int x,
		int y,
		int width,
		int buttonHeight,
		Runnable openCustomize,
		Waypoint.LabelType currentLabelType,
		Consumer<Waypoint.LabelType> setLabelType,
		Component iconLabel,
		Runnable toggleIcon,
		Supplier<String> currentIconId,
		Supplier<Float> iconScaleGetter,
		Consumer<Float> iconScaleSetter,
		Function<Float, Component> iconScaleLabel,
		float iconScaleDefault,
		BooleanSupplier showDistanceGetter,
		Runnable toggleShowDistance,
		Supplier<Float> labelFadeStartGetter,
		Supplier<Float> labelFadeEndGetter,
		BiConsumer<Float, Float> setLabelFadeRange,
		Supplier<Component> labelFadeRangeLabel,
		Supplier<Float> defaultLabelFadeStart,
		Supplier<Float> defaultLabelFadeEnd,
		Consumer<AbstractWidget> addWidget,
		BiConsumer<AbstractWidget, DetailsColumn> registerWidget
	) {
		int w = Math.max(0, width);
		UiButton labelCustomizeButton = new UiButton(
			x,
			y,
			w,
			buttonHeight,
			Component.literal("Customize"),
			openCustomize,
			true,
			UiButton.Style.DEFAULT
		);
		add(addWidget, registerWidget, labelCustomizeButton, DetailsColumn.LABEL);

		UiDropdown<Waypoint.LabelType> labelTypeDropdown = new UiDropdown<>(
			x,
			y,
			w,
			buttonHeight,
			List.of(Waypoint.LabelType.INITIAL, Waypoint.LabelType.TEXT, Waypoint.LabelType.ICON, Waypoint.LabelType.STYLIST),
			WaypointListRules.normalizeLabelType(currentLabelType),
			v -> "Label Type: " + switch (v) {
				case TEXT -> "Text";
				case ICON -> "Icon";
				case INITIAL -> "Initial";
				case STYLIST -> "Stylist";
				default -> "Initial";
			},
			v -> setLabelType.accept(WaypointListRules.normalizeLabelType(v)),
			UiDropdown.Style.EMBEDDED_ROW
		);
		add(addWidget, registerWidget, labelTypeDropdown, DetailsColumn.LABEL);

		IconPickerRowWidget iconButton = new IconPickerRowWidget(
			x,
			y,
			w,
			buttonHeight,
			iconLabel,
			toggleIcon,
			currentIconId
		);
		add(addWidget, registerWidget, iconButton, DetailsColumn.LABEL);

		WaypointRangedFloatSlider iconScaleSlider = new WaypointRangedFloatSlider(
			x,
			y,
			w,
			buttonHeight,
			iconScaleGetter,
			iconScaleSetter,
			0.5f,
			4.0f,
			0.1f,
			iconScaleLabel,
			iconScaleDefault
		);
		add(addWidget, registerWidget, iconScaleSlider, DetailsColumn.LABEL);

		ToggleRowWidget showDistanceRow = new ToggleRowWidget(x, y, w, buttonHeight, "Show Distance", showDistanceGetter, toggleShowDistance);
		add(addWidget, registerWidget, showDistanceRow, DetailsColumn.LABEL);

		UiRangeSlider labelFadeRangeSlider = new UiRangeSlider(
			x,
			y,
			w,
			buttonHeight,
			0.0f,
			10.0f,
			0.1f,
			2.0f,
			labelFadeStartGetter,
			labelFadeEndGetter,
			setLabelFadeRange,
			labelFadeRangeLabel,
			defaultLabelFadeStart,
			defaultLabelFadeEnd
		);
		add(addWidget, registerWidget, labelFadeRangeSlider, DetailsColumn.LABEL);

		return new LabelBehaviorControls(
			labelCustomizeButton,
			labelTypeDropdown,
			iconButton,
			iconScaleSlider,
			showDistanceRow,
			labelFadeRangeSlider
		);
	}

	static BlockAndFullControls blockAndFullControls(
		int x,
		int y,
		int width,
		int buttonHeight,
		BooleanSupplier blockEnabled,
		Runnable toggleBlockDisplay,
		BooleanSupplier renderThroughWalls,
		Runnable toggleRenderThroughBlocks,
		Supplier<Float> outlineThicknessGetter,
		Consumer<Float> outlineThicknessSetter,
		Function<Float, Component> outlineThicknessLabel,
		float outlineThicknessDefault,
		AbstractWidget openClumpToggleButton,
		FolderKeybindRowWidget folderKeybindRow,
		BooleanSupplier currentLockEnabled,
		Runnable toggleCurrentLock,
		ToggleRowWidget.IconRenderer lockIconRenderer,
		AbstractWidget groupCollapseDistanceSlider,
		Consumer<AbstractWidget> addWidget,
		BiConsumer<AbstractWidget, DetailsColumn> registerWidget
	) {
		int w = Math.max(0, width);
		SpacerWidget settingsGroupSpacer = new SpacerWidget(x, y, w, 0);
		add(addWidget, registerWidget, settingsGroupSpacer, DetailsColumn.BLOCK);

		SectionHeaderWidget blockHeaderWidget = new SectionHeaderWidget(x, y, w, 20, "Block Display");
		add(addWidget, registerWidget, blockHeaderWidget, DetailsColumn.BLOCK);

		ToggleRowWidget blockToggleRow = new ToggleRowWidget(x, y, w, buttonHeight, "Block Display", blockEnabled, toggleBlockDisplay);
		add(addWidget, registerWidget, blockToggleRow, DetailsColumn.BLOCK);

		ToggleRowWidget throughWallsRow = new ToggleRowWidget(x, y, w, buttonHeight, "Render Through Walls", renderThroughWalls, toggleRenderThroughBlocks);
		add(addWidget, registerWidget, throughWallsRow, DetailsColumn.BLOCK);

		WaypointRangedFloatSlider outlineThicknessSlider = new WaypointRangedFloatSlider(
			x,
			y,
			w,
			buttonHeight,
			outlineThicknessGetter,
			outlineThicknessSetter,
			0.5f,
			6.0f,
			0.1f,
			outlineThicknessLabel,
			outlineThicknessDefault
		);
		add(addWidget, registerWidget, outlineThicknessSlider, DetailsColumn.BLOCK);

		if (registerWidget != null) {
			registerWidget.accept(openClumpToggleButton, DetailsColumn.FULL);
		}
		add(addWidget, registerWidget, folderKeybindRow, DetailsColumn.FULL);

		ToggleRowWidget lockedToggleRow = new ToggleRowWidget(
			x,
			y,
			w,
			buttonHeight,
			"Locked",
			currentLockEnabled,
			toggleCurrentLock,
			lockIconRenderer
		);
		add(addWidget, registerWidget, lockedToggleRow, DetailsColumn.FULL);
		if (registerWidget != null) {
			registerWidget.accept(groupCollapseDistanceSlider, DetailsColumn.FULL);
		}

		return new BlockAndFullControls(
			settingsGroupSpacer,
			blockHeaderWidget,
			blockToggleRow,
			throughWallsRow,
			outlineThicknessSlider,
			folderKeybindRow,
			lockedToggleRow
		);
	}

	static LabelIconControls labelIconControls(
		int x,
		int y,
		int width,
		int buttonHeight,
		Font font,
		IconElement.Source currentSource,
		Consumer<IconElement.Source> setSource,
		List<String> pinnedBlockIconValues,
		String currentBlockIconValue,
		Function<String, String> blockIconLabeler,
		Function<String, ItemStack> blockIconer,
		Consumer<String> setBlockIcon,
		List<String> pinnedCustomIconValues,
		String currentCustomIconValue,
		Function<String, String> customIconLabeler,
		Consumer<String> setCustomIcon,
		Runnable openIconValuePicker,
		Consumer<AbstractWidget> addWidget,
		BiConsumer<AbstractWidget, DetailsColumn> registerWidget
	) {
		int w = Math.max(0, width);
		CaptionWidget iconTypeCaptionWidget = new CaptionWidget(x, y, w, font.lineHeight, "Icon Type");
		add(addWidget, registerWidget, iconTypeCaptionWidget, DetailsColumn.LABEL);

		UiDropdown<IconElement.Source> labelIconTypeDropdown = new UiDropdown<>(
			x,
			y,
			w,
			buttonHeight,
			List.of(IconElement.Source.BLOCK, IconElement.Source.FIRST_LETTER, IconElement.Source.CUSTOM),
			currentSource,
			v -> switch (v != null ? v : IconElement.Source.FIRST_LETTER) {
				case BLOCK -> "Block";
				case CUSTOM -> "Custom";
				default -> "Initial";
			},
			setSource,
			UiDropdown.Style.EMBEDDED_ROW
		);
		add(addWidget, registerWidget, labelIconTypeDropdown, DetailsColumn.LABEL);

		CaptionWidget blockIconCaptionWidget = new CaptionWidget(x, y, w, font.lineHeight, "Block");
		add(addWidget, registerWidget, blockIconCaptionWidget, DetailsColumn.LABEL);

		UiDropdown<String> blockIconDropdown = new UiDropdown<>(
			x,
			y,
			w,
			buttonHeight,
			pinnedBlockIconValues,
			currentBlockIconValue,
			blockIconLabeler,
			blockIconer,
			setBlockIcon,
			UiDropdown.Style.EMBEDDED_ROW
		).showHeaderIcon(false);
		add(addWidget, registerWidget, blockIconDropdown, DetailsColumn.LABEL);

		UiDropdown<String> customIconDropdown = new UiDropdown<>(
			x,
			y,
			w,
			buttonHeight,
			pinnedCustomIconValues,
			currentCustomIconValue,
			customIconLabeler,
			setCustomIcon,
			UiDropdown.Style.EMBEDDED_ROW
		).showHeaderIcon(false);
		add(addWidget, registerWidget, customIconDropdown, DetailsColumn.LABEL);

		SpacerWidget initialIconPreviewAnchor = new SpacerWidget(x, y, w, buttonHeight);
		add(addWidget, registerWidget, initialIconPreviewAnchor, DetailsColumn.LABEL);

		UiButton labelIconValueButton = new UiButton(
			x,
			y,
			w,
			buttonHeight,
			Component.literal("Browse"),
			openIconValuePicker,
			true
		);
		add(addWidget, registerWidget, labelIconValueButton, DetailsColumn.LABEL);

		return new LabelIconControls(
			iconTypeCaptionWidget,
			labelIconTypeDropdown,
			blockIconCaptionWidget,
			blockIconDropdown,
			customIconDropdown,
			initialIconPreviewAnchor,
			labelIconValueButton
		);
	}

	private static void add(Consumer<AbstractWidget> addWidget, BiConsumer<AbstractWidget, DetailsColumn> registerWidget, AbstractWidget widget, DetailsColumn column) {
		if (addWidget != null) {
			addWidget.accept(widget);
		}
		if (registerWidget != null) {
			registerWidget.accept(widget, column);
		}
	}

	record LabelPresetControls(
		SectionHeaderWidget labelHeaderWidget,
		ToggleRowWidget labelToggleRow,
		CaptionWidget colorCaptionWidget,
		CaptionWidget presetCaptionWidget,
		UiDropdown<LabelPreset> labelPresetDropdown,
		UiButton managePresetsButton
	) {
	}

	record LabelIconControls(
		CaptionWidget iconTypeCaptionWidget,
		UiDropdown<IconElement.Source> labelIconTypeDropdown,
		CaptionWidget blockIconCaptionWidget,
		UiDropdown<String> blockIconDropdown,
		UiDropdown<String> customIconDropdown,
		SpacerWidget initialIconPreviewAnchor,
		UiButton labelIconValueButton
	) {
	}

	record LabelBehaviorControls(
		UiButton labelCustomizeButton,
		UiDropdown<Waypoint.LabelType> labelTypeDropdown,
		AbstractWidget iconButton,
		WaypointRangedFloatSlider iconScaleSlider,
		ToggleRowWidget showDistanceRow,
		UiRangeSlider labelFadeRangeSlider
	) {
	}

	record BlockAndFullControls(
		AbstractWidget settingsGroupSpacer,
		SectionHeaderWidget blockHeaderWidget,
		ToggleRowWidget blockToggleRow,
		ToggleRowWidget throughWallsRow,
		WaypointRangedFloatSlider outlineThicknessSlider,
		FolderKeybindRowWidget folderKeybindRow,
		ToggleRowWidget lockedToggleRow
	) {
	}
}







