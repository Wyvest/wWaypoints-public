package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

final class SettingsDefaultsPage {
	private SettingsDefaultsPage() {
	}

	static void buildLanding(SettingsScreen screen, int startY, int btnH) {
		int y = SettingsContentRows.addHeader(screen, startY, "Defaults");
		SettingsContentRows.addRowText(screen, y, "Select a Defaults page in the sidebar", "Defaults affect newly created items.", screen.panelLeft() + 14, screen.panelWidth() - 28, btnH);
	}

	static void buildUnified(SettingsScreen screen, int startY, int btnH, int rowGap) {
		ModConfig cfg = WaypointsClient.getConfig();
		if (cfg == null) return;
		if (cfg.defaultsMode != ModConfig.DefaultsMode.UNIFIED) {
			cfg.defaultsMode = ModConfig.DefaultsMode.UNIFIED;
			cfg.clumpDefaults.copyFrom(cfg.singleWaypointDefaults);
			cfg.groupDefaults.copyFrom(cfg.singleWaypointDefaults);
			WaypointsClient.saveConfig();
		}
		buildCompactSection(screen, startY, btnH, rowGap, "Defaults", cfg.singleWaypointDefaults, true);
	}

	static int buildCompactSection(SettingsScreen screen, int y, int btnH, int rowGap, String title, ModConfig.TypeDefaults d, boolean showClumpEdit) {
		ModConfig cfg = WaypointsClient.getConfig();
		if (cfg == null || d == null) return y;
		y = SettingsContentRows.addHeader(screen, y, title);
		y = SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Default Label Preset", "Preset applied to newly created items.", defaultLabelPresetDropdown(screen, d, btnH));
		ModConfig.DefaultColorRule crValue = d.colorRule != null && d.colorRule != ModConfig.DefaultColorRule.INHERIT ? d.colorRule : ModConfig.DefaultColorRule.RANDOM;
		UiDropdown<ModConfig.DefaultColorRule> colorRule = new UiDropdown<>(
			0, 0, 10, btnH,
			List.of(ModConfig.DefaultColorRule.FIXED, ModConfig.DefaultColorRule.RANDOM),
			crValue,
			v -> v == ModConfig.DefaultColorRule.FIXED ? "Fixed" : "Random",
			v -> {
				d.colorRule = v == ModConfig.DefaultColorRule.FIXED ? ModConfig.DefaultColorRule.FIXED : ModConfig.DefaultColorRule.RANDOM;
				saveDefaultsAndMirrorIfUnified(d);
				screen.openChildScreen(screen.reopenCurrentPage());
			}
		);
		y = SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Color rule", "How colors are chosen for new items.", colorRule);
		if (crValue == ModConfig.DefaultColorRule.FIXED) {
			Runnable openPicker = () -> ScreenPopupHost.open(screen, new HsvColorPickerScreen(screen, Component.literal("Pick Fixed Color"), d.fixedColorRgb, rgb -> {
				d.fixedColorRgb = rgb;
				saveDefaultsAndMirrorIfUnified(d);
			}));
			int rowPad = 14;
			int innerX = screen.panelLeft() + rowPad;
			int innerW = Math.max(1, screen.panelWidth() - rowPad * 2);
			int controlW = Math.min(SettingsContentRows.controlWidthForRows(screen), innerW);
			int gap = 12;
			boolean stackControl = innerW < controlW + gap + 160;
			int labelW = Math.min(380, Math.max(200, innerW - controlW - gap));
			int controlX = innerX + labelW + gap;
			if (controlX + controlW > screen.panelRight() - rowPad) {
				controlX = screen.panelRight() - rowPad - controlW;
				labelW = Math.max(0, controlX - innerX - gap);
			}
			if (stackControl) {
				labelW = innerW;
				controlX = innerX;
			}
			int sw = Math.min(btnH, 18);
			int pickW = Math.max(60, controlW - sw - 6);
			String hex = String.format(Locale.ROOT, "#%06X", d.fixedColorRgb & 16777215);
			int extra = SettingsContentRows.addRowText(screen, y, "Fixed color", "Pick a fixed color for new items.", innerX, labelW, btnH);
			int controlY = stackControl ? y + btnH + extra + 4 : y;
			UiButton pick = new UiButton(controlX, controlY, pickW, btnH, Component.literal(hex), openPicker);
			ColorSwatchButton swatch = new ColorSwatchButton(controlX + controlW - sw, controlY + (btnH - sw) / 2, sw, () -> d.fixedColorRgb, openPicker);
			screen.addSettingsWidget(pick);
			screen.addSettingsWidget(swatch);
			y += (stackControl ? controlY + btnH - y : btnH + extra) + rowGap;
		}
		if (showClumpEdit && title.equals("Clumps")) {
			y = SettingsContentRows.addToggleRow(screen, y, btnH, rowGap, "Edit clumps by default", "When ON, clumps open in the clump editor by default.", () -> cfg.clumpEditDefault, v -> {
				cfg.clumpEditDefault = v;
				WaypointsClient.saveConfig();
			}, true);
		}
		boolean blockEnabled = true;
		y = SettingsContentRows.addToggleRow(screen, y, btnH, rowGap, "Block through walls", "Only affects block rendering.", () -> d.blockThroughWalls, v -> {
			d.blockThroughWalls = v;
			saveDefaultsAndMirrorIfUnified(d);
		}, blockEnabled);
		int globalOutlineOpacity = cfg.outlineOpacityPercent;
		int globalFillOpacity = cfg.fillOpacityPercent;
		DefaultPercentSlider outlineOpacity = new DefaultPercentSlider(0, 0, 10, btnH, () -> d.outlineOpacityPercent, () -> globalOutlineOpacity, v -> {
			d.outlineOpacityPercent = v;
			saveDefaultsAndMirrorIfUnified(d);
		}, v -> Component.literal(v + "%"));
		outlineOpacity.active = blockEnabled;
		y = SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Outline opacity", null, outlineOpacity);
		DefaultPercentSlider fillOpacity = new DefaultPercentSlider(0, 0, 10, btnH, () -> d.fillOpacityPercent, () -> globalFillOpacity, v -> {
			d.fillOpacityPercent = v;
			saveDefaultsAndMirrorIfUnified(d);
		}, v -> Component.literal(v + "%"));
		fillOpacity.active = blockEnabled;
		y = SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Fill opacity", null, fillOpacity);
		DefaultRangedFloatSlider outlineThickness = new DefaultRangedFloatSlider(0, 0, 10, btnH, () -> d.outlineThickness, v -> {
			d.outlineThickness = v;
			saveDefaultsAndMirrorIfUnified(d);
		}, 0.0F, 10.0F, 0.5F, v -> Component.literal(String.format(Locale.ROOT, "%.1f", v)), 2.0F);
		outlineThickness.active = blockEnabled;
		y = SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Outline thickness", null, outlineThickness);
		if ("Groups".equals(title)) {
			AbstractSliderButton groupCollapseDistanceSlider = new RangedFloatSlider(0, 0, 10, btnH, () -> cfg.groupCollapseDistance, v -> {
				cfg.groupCollapseDistance = v;
				WaypointsClient.saveConfig();
			}, 8.0F, 128.0F, 1.0F, v -> Component.literal(String.format(Locale.ROOT, "%.0f", v)), 32.0F);
			y = SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Collapse Distance", "Beyond this distance, group members collapse into the group label.", groupCollapseDistanceSlider);
		}
		return y;
	}

	static void saveDefaultsAndMirrorIfUnified(ModConfig.TypeDefaults changed) {
		ModConfig cfg = WaypointsClient.getConfig();
		if (cfg != null) {
			cfg.defaultsMode = ModConfig.DefaultsMode.UNIFIED;
			cfg.singleWaypointDefaults.copyFrom(changed);
			cfg.clumpDefaults.copyFrom(changed);
			cfg.groupDefaults.copyFrom(changed);
		}
		WaypointsClient.saveConfig();
	}

	static void buildType(SettingsScreen screen, int startY, int btnH, int rowGap, DefaultsKind kind) {
		ModConfig cfg = WaypointsClient.getConfig();
		ModConfig.TypeDefaults d = defaultsFor(kind);
		String title = "Defaults: " + switch (kind) {
			case SINGLE -> "Single";
			case CLUMP -> "Clumps";
			case GROUP -> "Groups";
		};
		int y = SettingsContentRows.addHeader(screen, startY, title);
		if (kind == DefaultsKind.GROUP) {
			buildGroupDefaultsTypeRows(screen, y, btnH, rowGap, cfg, d);
		} else {
			Waypoint.DisplayMode dmValue = d.displayMode != null ? d.displayMode : Waypoint.DisplayMode.BOTH;
			if (dmValue == Waypoint.DisplayMode.HIDDEN) {
				dmValue = Waypoint.DisplayMode.BOTH;
			}
			boolean labelEnabled = dmValue.includesLabel();
			boolean blockEnabled = dmValue.includesBlock();
			UiDropdown<Waypoint.DisplayMode> displayMode = new UiDropdown<>(
				0, 0, 10, btnH, List.of(Waypoint.DisplayMode.BOTH, Waypoint.DisplayMode.LABEL_ONLY, Waypoint.DisplayMode.BLOCK_ONLY), dmValue, v -> {
					return switch (v) {
						case BOTH -> "Block + Label";
						case LABEL_ONLY -> "Label only";
						case BLOCK_ONLY -> "Block only";
						case HIDDEN -> "Hidden";
					};
				}, v -> {
					d.displayMode = v == Waypoint.DisplayMode.HIDDEN ? Waypoint.DisplayMode.BOTH : v;
					if (v != null && v.includesLabel() && (d.labelType == null || d.labelType == Waypoint.LabelType.NONE)) {
						d.labelType = Waypoint.LabelType.INITIAL;
					}
					WaypointsClient.saveConfig();
					screen.refreshPage();
				}
			);
			y += 10;
			y = SettingsContentRows.addHeader(screen, y, "Properties");
			y = SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Display mode", "How new items render in-world.", displayMode);
			ModConfig.DefaultColorRule crValuex = d.colorRule != null ? d.colorRule : ModConfig.DefaultColorRule.RANDOM;
			if (crValuex == ModConfig.DefaultColorRule.INHERIT) {
				crValuex = ModConfig.DefaultColorRule.FIXED;
			}
			UiDropdown<ModConfig.DefaultColorRule> colorRulex = new UiDropdown<>(
				0, 0, 10, btnH, List.of(ModConfig.DefaultColorRule.FIXED, ModConfig.DefaultColorRule.RANDOM), crValuex, v -> {
					return switch (v) {
						case FIXED -> "Fixed";
						case RANDOM -> "Random";
						case INHERIT -> "Fixed";
					};
				}, v -> {
					d.colorRule = v == ModConfig.DefaultColorRule.INHERIT ? ModConfig.DefaultColorRule.FIXED : v;
					WaypointsClient.saveConfig();
					screen.refreshPage();
				}
			);
			y = SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Color rule", "How colors are chosen for new items.", colorRulex);
			if (crValuex == ModConfig.DefaultColorRule.FIXED) {
				y = addDefaultsFixedColorRow(screen, y, btnH, rowGap, d, "Fixed color", "Pick a fixed color for new items.", "Pick the fixed color for new items.");
			}
			if (kind == DefaultsKind.CLUMP && cfg != null) {
				y = SettingsContentRows.addToggleRow(screen, 
					y, btnH, rowGap, "Edit clumps by default", "When ON, clumps open in the clump editor by default.", () -> cfg.clumpEditDefault, v -> {
						cfg.clumpEditDefault = v;
						WaypointsClient.saveConfig();
					}, true
				);
			}
			y = addItemDefaultsLabelRows(screen, y, btnH, rowGap, kind, cfg, d, labelEnabled);
			addItemDefaultsBlockRows(screen, y, btnH, rowGap, cfg, d, blockEnabled);
		}
	}

	private static UiDropdown<DefaultLabelPresetChoice> defaultLabelPresetDropdown(SettingsScreen screen, ModConfig.TypeDefaults d, int rowH) {
		LabelPresetStore.ensureLoaded();
		List<LabelPreset> presets = LabelPresetStore.visiblePresets();
		if (LabelPresetStore.repairDefaultPresetId(d, LabelPresetStore.defaultPresetId(), false)) {
			saveDefaultsAndMirrorIfUnified(d);
		}
		LabelPreset selected = d.defaultLabelPresetId != null && !d.defaultLabelPresetId.isBlank() ? LabelPresetStore.findById(d.defaultLabelPresetId) : null;
		if (selected == null) {
			selected = LabelPresetStore.defaultPreset();
		}
		ArrayList<DefaultLabelPresetChoice> choices = new ArrayList<>();
		DefaultLabelPresetChoice selectedChoice = null;
		for (LabelPreset preset : presets) {
			DefaultLabelPresetChoice choice = new DefaultLabelPresetChoice(preset, false);
			choices.add(choice);
			if (selected != null && selected.id != null && selected.id.equals(choice.id())) {
				selectedChoice = choice;
			}
		}
		DefaultLabelPresetChoice hiddenChoice = new DefaultLabelPresetChoice(selected != null ? selected : LabelPresetStore.defaultPreset(), true);
		choices.add(hiddenChoice);
		if (d.hiddenLabel) {
			selectedChoice = hiddenChoice;
		} else if (selectedChoice == null && !choices.isEmpty()) {
			selectedChoice = choices.get(0);
		}
		return new UiDropdown<>(0, 0, 10, rowH, choices, selectedChoice, choice -> {
			if (choice == null) return "Icon";
			if (choice.hiddenLabel) return "Label Off";
			return LabelPresetStore.displayName(choice.preset);
		}, choice -> {
			DefaultLabelPresetChoice nextChoice = choice != null ? choice : (choices.isEmpty() ? null : choices.get(0));
			if (nextChoice != null && nextChoice.hiddenLabel) {
				LabelPreset fallback = nextChoice.preset != null ? nextChoice.preset : LabelPresetStore.defaultPreset();
				d.defaultLabelPresetId = fallback != null ? fallback.id : "";
				d.hiddenLabel = true;
			} else {
				LabelPreset next = nextChoice != null && nextChoice.preset != null ? nextChoice.preset : LabelPresetStore.defaultPreset();
				d.defaultLabelPresetId = next != null ? next.id : "";
				d.hiddenLabel = false;
			}
			saveDefaultsAndMirrorIfUnified(d);
		});
	}

	private static ModConfig.TypeDefaults defaultsFor(DefaultsKind kind) {
		ModConfig cfg = WaypointsClient.getConfig();
		if (cfg == null) {
			return new ModConfig.TypeDefaults();
		} else {
			return switch (kind) {
				case SINGLE -> cfg.singleWaypointDefaults;
				case CLUMP -> cfg.clumpDefaults;
				case GROUP -> cfg.groupDefaults;
			};
		}
	}

	private static int addItemDefaultsLabelRows(SettingsScreen screen, int y, int btnH, int rowGap, DefaultsKind kind, ModConfig cfg, ModConfig.TypeDefaults d, boolean labelEnabled) {
		y += 10;
		y = SettingsContentRows.addHeader(screen, y, "Label");
		Waypoint.LabelType stylistLabelType = cfg != null && cfg.defaultLabelType != null && cfg.defaultLabelType != Waypoint.LabelType.NONE
			? cfg.defaultLabelType
			: Waypoint.LabelType.INITIAL;
		y = SettingsContentRows.addToggleRow(screen, 
			y,
			btnH,
			rowGap,
			"Override label stylist",
			labelEnabled ? "When OFF, uses Label stylist for label composition." : "Disabled: Display mode does not include labels.",
			() -> d.overrideLabelStylist,
			v -> {
				d.overrideLabelStylist = v;
				if (v && (d.labelType == null || d.labelType == Waypoint.LabelType.NONE)) {
					d.labelType = stylistLabelType;
				}
				WaypointsClient.saveConfig();
				screen.scheduleDeferredRefresh();
			},
			labelEnabled
		);
		if (labelEnabled && d.overrideLabelStylist) {
			Waypoint.LabelType ltValue = d.labelType != null && d.labelType != Waypoint.LabelType.NONE ? d.labelType : Waypoint.LabelType.INITIAL;
			UiDropdown<Waypoint.LabelType> labelType = new UiDropdown<>(
				0, 0, 10, btnH, List.of(Waypoint.LabelType.TEXT, Waypoint.LabelType.ICON, Waypoint.LabelType.INITIAL), ltValue, v -> {
					return switch (v) {
						case TEXT -> "Text";
						case ICON -> "Icon";
						case INITIAL -> "Initial";
						case STYLIST -> "Stylist";
						case NONE -> "None";
					};
				}, v -> {
					d.labelType = v;
					WaypointsClient.saveConfig();
				}
			);
			y = SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Label type", "Only used when Display mode includes labels.", labelType);
			if ((kind == DefaultsKind.SINGLE || kind == DefaultsKind.CLUMP) && cfg != null) {
				y = addItemDefaultsLabelOverrideRows(screen, y, btnH, rowGap, cfg, d);
			}
		}
		return y;
	}

	private static int addItemDefaultsLabelOverrideRows(SettingsScreen screen, int y, int btnH, int rowGap, ModConfig cfg, ModConfig.TypeDefaults d) {
		float globalLabelHeight = cfg.labelEyeOffset;
		AbstractSliderButton labelHeight = new DefaultRangedFloatSlider(0, 0, 10, btnH, () -> d.labelEyeOffset, v -> {
			if (v != null && !(Math.abs(v - globalLabelHeight) < 0.01F)) {
				d.labelEyeOffset = v;
			} else {
				d.labelEyeOffset = null;
			}
			WaypointsClient.saveConfig();
		}, SettingsScreen.COMPOSER_LABEL_HEIGHT_MIN_BLOCKS, SettingsScreen.COMPOSER_LABEL_HEIGHT_MAX_BLOCKS, 0.1F, v -> Component.literal(String.format(Locale.ROOT, "%.1f", v)), globalLabelHeight);
		y = SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Label height", "Overrides the global Label height for this type.", labelHeight);
		float rawGlobalFadeStart = cfg.labelFadeStartBlocks != null ? cfg.labelFadeStartBlocks : 0.0F;
		float rawGlobalFadeEnd = cfg.labelFadeEndBlocks != null ? cfg.labelFadeEndBlocks : 0.0F;
		float globalFadeStart = Math.max(rawGlobalFadeStart, rawGlobalFadeEnd);
		float globalFadeEnd = Math.min(rawGlobalFadeStart, rawGlobalFadeEnd);
		UiRangeSlider labelFade = new UiRangeSlider(
			0,
			0,
			10,
			btnH,
			0.0F,
			10.0F,
			0.1F,
			2.0F,
			() -> d.labelFadeStartBlocks != null ? d.labelFadeStartBlocks : globalFadeStart,
			() -> d.labelFadeEndBlocks != null ? d.labelFadeEndBlocks : globalFadeEnd,
			(start, end) -> {
				boolean matchesDefault = Math.abs(start - globalFadeStart) < 0.05F && Math.abs(end - globalFadeEnd) < 0.05F;
				if (matchesDefault) {
					d.labelFadeStartBlocks = null;
					d.labelFadeEndBlocks = null;
				} else {
					d.labelFadeStartBlocks = start;
					d.labelFadeEndBlocks = end;
				}
				WaypointsClient.saveConfig();
			},
			() -> {
				float start = d.labelFadeStartBlocks != null ? d.labelFadeStartBlocks : globalFadeStart;
				float end = d.labelFadeEndBlocks != null ? d.labelFadeEndBlocks : globalFadeEnd;
				return Component.literal(String.format(Locale.ROOT, "Start %.1f  End %.1f", start, end));
			},
			() -> globalFadeStart,
			() -> globalFadeEnd
		);
		return SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Label fade range", "Fade labels when close (blocks). Set where fade starts and ends.", labelFade);
	}

	private static int addItemDefaultsBlockRows(SettingsScreen screen, int y, int btnH, int rowGap, ModConfig cfg, ModConfig.TypeDefaults d, boolean blockEnabled) {
		y += 10;
		y = SettingsContentRows.addHeader(screen, y, "Block");
		y = SettingsContentRows.addToggleRow(screen, 
			y,
			btnH,
			rowGap,
			"Block through walls",
			blockEnabled ? "Only affects block rendering." : "Disabled: Display mode does not include blocks.",
			() -> d.blockThroughWalls,
			v -> {
				d.blockThroughWalls = v;
				WaypointsClient.saveConfig();
			},
			blockEnabled
		);
		int globalOutlineOpacity = cfg != null ? cfg.outlineOpacityPercent : 100;
		int globalFillOpacity = cfg != null ? cfg.fillOpacityPercent : 10;
		DefaultPercentSlider outlineOpacity = new DefaultPercentSlider(
			0, 0, 10, btnH, () -> d.outlineOpacityPercent, () -> globalOutlineOpacity, v -> {
				d.outlineOpacityPercent = v;
				WaypointsClient.saveConfig();
			}, v -> Component.literal(v + "%")
		);
		outlineOpacity.active = blockEnabled;
		y = SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Outline opacity", blockEnabled ? null : "Disabled: Display mode does not include blocks.", outlineOpacity);
		DefaultPercentSlider fillOpacity = new DefaultPercentSlider(
			0, 0, 10, btnH, () -> d.fillOpacityPercent, () -> globalFillOpacity, v -> {
				d.fillOpacityPercent = v;
				WaypointsClient.saveConfig();
			}, v -> Component.literal(v + "%")
		);
		fillOpacity.active = blockEnabled;
		y = SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Fill opacity", blockEnabled ? null : "Disabled: Display mode does not include blocks.", fillOpacity);
		DefaultRangedFloatSlider outlineThickness = new DefaultRangedFloatSlider(
			0, 0, 10, btnH, () -> d.outlineThickness, v -> {
				d.outlineThickness = v;
				WaypointsClient.saveConfig();
			}, 0.0F, 10.0F, 0.5F, v -> Component.literal(String.format(Locale.ROOT, "%.1f", v)), 2.0F
		);
		outlineThickness.active = blockEnabled;
		return SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Outline thickness", blockEnabled ? null : "Disabled: Display mode does not include blocks.", outlineThickness);
	}

	private static void buildGroupDefaultsTypeRows(SettingsScreen screen, int y, int btnH, int rowGap, ModConfig cfg, ModConfig.TypeDefaults d) {
		if (d.displayMode != Waypoint.DisplayMode.LABEL_ONLY) {
			d.displayMode = Waypoint.DisplayMode.LABEL_ONLY;
			WaypointsClient.saveConfig();
		}
		y = SettingsContentRows.addHeader(screen, y, "Label");
		Waypoint.LabelType stylistLabelType = cfg != null && cfg.defaultLabelType != null && cfg.defaultLabelType != Waypoint.LabelType.NONE
			? cfg.defaultLabelType
			: Waypoint.LabelType.INITIAL;
		y = SettingsContentRows.addToggleRow(screen, 
			y,
			btnH,
			rowGap,
			"Override label stylist",
			"When OFF, uses Label stylist for label composition.",
			() -> d.overrideLabelStylist,
			v -> {
				d.overrideLabelStylist = v;
				if (v) {
					if (d.labelType == null || d.labelType == Waypoint.LabelType.NONE) {
						d.labelType = stylistLabelType;
					}
				}
				WaypointsClient.saveConfig();
				screen.scheduleDeferredRefresh();
			},
			true
		);
		if (d.overrideLabelStylist) {
			Waypoint.LabelType ltValue = d.labelType != null && d.labelType != Waypoint.LabelType.NONE ? d.labelType : Waypoint.LabelType.TEXT;
			UiDropdown<Waypoint.LabelType> labelType = new UiDropdown<>(
				0, 0, 10, btnH, List.of(Waypoint.LabelType.TEXT, Waypoint.LabelType.ICON, Waypoint.LabelType.INITIAL), ltValue, v -> {
					return switch (v) {
						case TEXT -> "Text";
						case ICON -> "Icon";
						case INITIAL -> "Initial";
						case STYLIST -> "Stylist";
						case NONE -> "None";
					};
				}, v -> {
					d.labelType = v;
					WaypointsClient.saveConfig();
				}
			);
			y = SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Label type", null, labelType);
		}
		ModConfig.DefaultColorRule crValue = d.colorRule != null ? d.colorRule : ModConfig.DefaultColorRule.FIXED;
		if (crValue == ModConfig.DefaultColorRule.INHERIT) {
			crValue = ModConfig.DefaultColorRule.FIXED;
		}
		UiDropdown<ModConfig.DefaultColorRule> colorRule = new UiDropdown<>(
			0, 0, 10, btnH, List.of(ModConfig.DefaultColorRule.FIXED, ModConfig.DefaultColorRule.RANDOM), crValue, v -> {
				return switch (v) {
					case FIXED -> "Fixed";
					case RANDOM -> "Random";
					case INHERIT -> "Fixed";
				};
			}, v -> {
				d.colorRule = v == ModConfig.DefaultColorRule.INHERIT ? ModConfig.DefaultColorRule.FIXED : v;
				WaypointsClient.saveConfig();
				screen.refreshPage();
			}
		);
		y = SettingsContentRows.addSettingRow(screen, y, btnH, rowGap, "Color rule", "How colors are chosen for new group labels.", colorRule);
		if (crValue == ModConfig.DefaultColorRule.FIXED) {
			y = addDefaultsFixedColorRow(screen, y, btnH, rowGap, d, "Fixed color", "Pick a fixed color for group labels.", null);
		}
		y += 10;
		y = SettingsContentRows.addHeader(screen, y, "Properties");
		if (cfg != null) {
			AbstractSliderButton groupCollapseDistanceSlider = new RangedFloatSlider(0, 0, 10, btnH, () -> cfg.groupCollapseDistance, v -> {
				cfg.groupCollapseDistance = v;
				WaypointsClient.saveConfig();
			}, 8.0F, 128.0F, 1.0F, v -> Component.literal(String.format(Locale.ROOT, "%.0f", v)), 32.0F);
			SettingsContentRows.addSettingRow(screen, 
				y, btnH, rowGap, "Collapse Distance", "Beyond this distance, group members collapse into the group label.", groupCollapseDistanceSlider
			);
		}
	}

	private static int addDefaultsFixedColorRow(SettingsScreen screen, int y, int btnH, int rowGap, ModConfig.TypeDefaults d, String label, String description, String tooltip) {
		int pad = 14;
		int innerX = screen.panelLeft() + pad;
		int innerW = Math.max(1, screen.panelWidth() - pad * 2);
		int controlW = Math.min(SettingsContentRows.controlWidthForRows(screen), innerW);
		int gap = 12;
		boolean stackControl = innerW < controlW + gap + 160;
		int labelW = Math.min(380, Math.max(200, innerW - controlW - gap));
		int controlX = innerX + labelW + gap;
		if (controlX + controlW > screen.panelRight() - pad) {
			controlX = screen.panelRight() - pad - controlW;
			labelW = Math.max(0, controlX - innerX - gap);
		}
		if (stackControl) {
			labelW = innerW;
			controlX = innerX;
		}
		int fixedColorExtra = SettingsContentRows.addRowText(screen, y, label, description, innerX, labelW, btnH);
		Runnable openPicker = () -> ScreenPopupHost.open(screen, new HsvColorPickerScreen(screen, Component.literal("Pick Fixed Color"), d.fixedColorRgb, rgb -> {
			d.fixedColorRgb = rgb;
			WaypointsClient.saveConfig();
		}));
		int sw = Math.min(btnH, 18);
		int swX = controlX + controlW - sw;
		int pickW = Math.max(60, controlW - sw - 6);
		String hex = String.format(Locale.ROOT, "#%06X", d.fixedColorRgb & 16777215);
		int controlY = stackControl ? y + btnH + fixedColorExtra + 4 : y;
		UiButton pick = new UiButton(controlX, controlY, pickW, btnH, Component.literal(hex), openPicker);
		ColorSwatchButton swatch = new ColorSwatchButton(swX, controlY + (btnH - sw) / 2, sw, () -> d.fixedColorRgb, openPicker);
		screen.addSettingsWidget(pick);
		screen.addSettingsWidget(swatch);
		if (tooltip != null && !tooltip.isBlank()) {
			screen.putTip(pick, tooltip);
			screen.putTip(swatch, tooltip);
		}
		return y + (stackControl ? controlY + btnH - y : btnH + fixedColorExtra) + rowGap;
	}
}







