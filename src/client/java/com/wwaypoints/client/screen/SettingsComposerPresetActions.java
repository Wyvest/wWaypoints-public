package com.wwaypoints.client.screen;

import com.google.gson.Gson;
import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.LabelPresetColorService;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;

import java.util.function.Function;
import java.util.Set;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

final class SettingsComposerPresetActions {
	private SettingsComposerPresetActions() {
	}

	static void buildLabelPresetBar(SettingsScreen screen, int selectorX, int manageX, int right, int y, int h) {
		LabelPresetStore.ensureLoaded();
		java.util.List<LabelPreset> presets = LabelPresetStore.visiblePresets();
		LabelPreset preset = screen.activeLabelPreset;
		int selectorW = manageX - selectorX - SettingsComposerPanelGeometry.PRESET_BAR_GAP;
		int manageW = right - manageX;

		if (screen.composerPresetRenameActive && preset != null) {
			screen.composerPresetRenameBox = new OffsetEditBox(screen.composerFont(), selectorX, y, selectorW, h, Component.literal("Preset name"), 2)
				.withUiChrome()
				.withCompactChrome();
			screen.composerPresetRenameBox.setMaxLength(64);
			screen.composerPresetRenameBox.setBordered(false);
			String draft = screen.composerPresetRenameDraft;
			screen.composerPresetRenameBox.setValue(draft != null ? draft : preset.name != null ? preset.name : "");
			screen.composerPresetRenameBox.setResponder(v -> screen.composerPresetRenameDraft = v);
			screen.composerAddRenderableWidget(screen.composerPresetRenameBox);
			screen.composerPresetRenameBox.setFocused(true);
			screen.focusSettingsWidget(screen.composerPresetRenameBox);
			//? if >=1.20.2 {
			screen.composerPresetRenameBox.moveCursorToEnd(false);
			//?} else {
			/*screen.composerPresetRenameBox.moveCursorToEnd();
			*///?}
			screen.composerPresetRenameBox.setHighlightPos(0);
		} else {
			screen.composerPresetRenameBox = null;
			UiDropdown<LabelPreset> presetDropdown = new UiDropdown<>(
				selectorX, y, selectorW, h,
				presets,
				preset,
				LabelPresetStore::displayName,
				p -> {
					if (p == null) return;
					screen.switchActivePresetForEditing(p.id);
				}
			);
			presetDropdown.active = !presets.isEmpty();
			if (preset != null) {
				presetDropdown.onHeaderDoubleClick(() -> {
					screen.composerPresetRenameActive = true;
					screen.composerPresetRenameDraft = null;
					screen.init();
				});
			}
			screen.composerAddRenderableWidget(presetDropdown);
		}

		UiButton library = new UiButton(manageX, y, manageW, h, Component.literal("← Back to List"), () -> {
			screen.forceComposerStylist = false;
			screen.page = SettingsScreen.Page.WAYPOINTS_LABEL_STYLIST;
			screen.contentScroll = 0;
			screen.init();
		});
		screen.putTip(library, "Return to Waypoint Presets");
		screen.composerAddRenderableWidget(library);
	}

	static void exitPresetRename(SettingsScreen screen, boolean commit) {
		if (!screen.composerPresetRenameActive) return;
		LabelPreset preset = screen.activeLabelPreset;
		String name = commit && preset != null ? changedPresetName(screen.composerPresetRenameDraft, preset.name) : null;
		if (name != null) LabelPresetStore.renamePreset(preset.id, name);
		screen.composerPresetRenameActive = false;
		screen.composerPresetRenameDraft = null;
		screen.composerPresetRenameBox = null;
		screen.init();
	}

	/** The name to save for a typed draft, or null when nothing usable changed. */
	static String changedPresetName(String draft, String savedName) {
		String name = LabelPresetStore.normalizePresetName(draft);
		return name.isEmpty() || name.equals(savedName) ? null : name;
	}

	static void buildDetachedLabelPresetBar(SettingsScreen screen, int selectorX, int manageX, int right, int y, int h) {
		LabelPresetStore.ensureLoaded();
		java.util.List<LabelPreset> presets = LabelPresetStore.visiblePresets();
		Waypoint waypoint = screen.detachedStylistWaypoint;
		LabelPreset preset = waypoint != null && waypoint.hasSourcePresetId() ? LabelPresetStore.findById(waypoint.getSourcePresetId()) : screen.activeLabelPreset;
		screen.activeLabelPreset = preset;
		int selectorW = manageX - selectorX - SettingsComposerPanelGeometry.PRESET_BAR_GAP;
		int manageW = right - manageX;
		boolean waypointCustomized = waypoint != null && preset != null && !screen.detachedWaypointMatchesPreset();
		Function<LabelPreset, String> detachedPresetLabel = p -> {
			String label = LabelPresetStore.displayName(p);
			return waypointCustomized && p != null && preset != null && p.id.equals(preset.id) ? label + " [Customized]" : label;
		};

		UiDropdown<LabelPreset> presetDropdown = new UiDropdown<>(
			selectorX, y, selectorW, h,
			presets,
			preset,
			detachedPresetLabel,
			p -> {
				if (p != null) {
					screen.applyDetachedWaypointPreset(p);
				}
			}
		);
		presetDropdown.active = !presets.isEmpty();
		screen.composerAddRenderableWidget(presetDropdown);

		UiButton library = new UiButton(manageX, y, manageW, h, Component.literal("Manage Presets"), () -> {
			ScreenPopupHost.open(screen, new PresetLibraryScreen(screen));
		});
		screen.composerAddRenderableWidget(library);
	}

	static void buildSpecialLabelPresetBar(SettingsScreen screen, HopliteAppearanceScreen.Kind kind, int x, int y, int w, int h) {
		String label = switch (kind) {
			case DEATH -> "Preset: Death";
			case SUPPLY_DROP -> "Preset: Supply Drop";
			case AUTO_PICK -> "Preset: Autopick";
			default -> "Preset";
		};
		AbstractWidget locked = new com.wwaypoints.client.compat.CompatAbstractWidget(x, y, w, h, Component.literal(label)) {
			@Override
			public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
				int bx = this.getX();
				int by = this.getY();
				int bw = this.getWidth();
				int bh = this.getHeight();
				g.fill(bx, by, bx + bw, by + bh, 0x30101010);
				g.fill(bx, by, bx + bw, by + 1, 0x804C9AFF);
				g.fill(bx, by + bh - 1, bx + bw, by + bh, 0x404C9AFF);
				g.fill(bx, by, bx + 1, by + bh, 0x404C9AFF);
				g.fill(bx + bw - 1, by, bx + bw, by + bh, 0x404C9AFF);
				g.drawString(screen.composerFont(), this.getMessage(), bx + 8, UiRenderUtil.centeredTextY(by, bh, screen.composerFont().lineHeight), UiTheme.TEXT, false);
			}

			@Override
			protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
			}
		};
		locked.active = false;
		screen.composerAddRenderableWidget(locked);
	}

	static void applyDetachedWaypointPreset(SettingsScreen screen, LabelPreset preset) {
		Waypoint waypoint = screen.detachedStylistWaypoint;
		ModConfig cfg = WaypointsClient.getConfig();
		if (waypoint == null || preset == null || cfg == null) return;
		waypoint.setSourcePresetId(preset.id);
		LabelPresetColorService.applyToExistingWaypoint(waypoint, preset);
		waypoint.setLabelComposition(LabelCompositions.deepCopy(preset.composition));
		waypoint.setLabelGlobals(LabelGlobals.copy(preset.globals));
		waypoint.setLabelType(Waypoint.LabelType.STYLIST);
		waypoint.setDisplayMode(preset.blockRender ? Waypoint.DisplayMode.BOTH : Waypoint.DisplayMode.LABEL_ONLY);
		WaypointsClient.saveWaypoints();
		if (screen.detachedStylistOnSave != null) {
			screen.detachedStylistOnSave.run();
		}
		screen.loadDetachedComposerStateFromWaypoint(cfg);
		screen.composerUndoModel.reset();
		screen.init();
	}

	static void addPresetResetControls(SettingsScreen screen, ModConfig cfg, LabelComposition comp, int rowH) {
		final boolean hasSelectionForReset = !screen.composerSelection.isEmpty();
		final boolean detachedMode = screen.detachedStylistActive();
		final boolean detachedPresetCustomized = detachedMode && !hasSelectionForReset && !screen.detachedWaypointMatchesPresetIgnoringSourcedFields();
		ActionState actionState = actionState(
			detachedMode,
			hasSelectionForReset,
			screen.specialStylistActive(),
			screen.detachedStylistWaypoint,
			screen.activeLabelPreset,
			detachedPresetCustomized,
			detachedMode && hasSelectionForReset && detachedSelectionMatchesPreset(screen),
			!detachedMode && hasSelectionForReset && screen.primaryComposerSelectionMatchesPresetOrigin(comp),
			!detachedMode && !hasSelectionForReset && screen.primaryComposerPresetMatchesResetSource(cfg, comp)
		);
		int resetPropW = Math.min(240, screen.composerPropsPanelW - 16);
		int resetPropX = screen.composerPropsPanelX + (screen.composerPropsPanelW - resetPropW) / 2;
		int resetPropY = screen.composerPropsPanelY + screen.composerPropsPanelH - rowH - SettingsComposerPanelGeometry.FOOTER_INSET;
		boolean showApply = detachedMode && !hasSelectionForReset && !screen.specialStylistActive();
		int applyY = resetPropY - rowH - SettingsComposerPanelGeometry.FOOTER_BUTTON_GAP;
		screen.composerPropsScrollBottom = (showApply ? applyY : resetPropY) - SettingsComposerPanelGeometry.FOOTER_INSET;
		String resetPropLabel = resetLabel(detachedMode, screen.composerSelection, screen::composerKindLabel);
		Runnable resetPropsAction = detachedMode
			? detachedResetAction(screen, cfg, comp, hasSelectionForReset)
			: primaryResetAction(screen, cfg, comp, hasSelectionForReset);

		if (showApply) {
			AbstractWidget applyPresetBtn = new ComposerResetButton(
				resetPropX,
				applyY,
				resetPropW,
				rowH,
				Component.literal("Apply Changes to Preset"),
				() -> {
					if (screen.applyDetachedWaypointChangesToPreset(cfg, comp)) {
						screen.init();
					}
				},
				true,
				SettingsScreen.APPLY_TO_ALL_ICON
			);
			applyPresetBtn.active = actionState.applyActive();
			screen.composerApplyPresetButton = applyPresetBtn;
			screen.composerAddRenderableWidget(applyPresetBtn);
			screen.putTip(applyPresetBtn, "Save changes to this preset.");
		}

		AbstractWidget resetPropsBtn = detachedMode
			? new ComposerResetButton(resetPropX, resetPropY, resetPropW, rowH, Component.literal(resetPropLabel), resetPropsAction, true)
			: new ComposerResetButton(resetPropX, resetPropY, resetPropW, rowH, Component.literal(resetPropLabel), resetPropsAction);
		resetPropsBtn.active = actionState.resetActive();
		screen.composerPresetResetButton = resetPropsBtn;
		screen.composerAddRenderableWidget(resetPropsBtn);
		screen.putTip(resetPropsBtn, detachedMode
			? (hasSelectionForReset ? "Restore selected properties." : "Restore from preset.")
			: (hasSelectionForReset
				? "Resets the selected element's properties to defaults."
				: "Resets this preset's composition and globals to its saved source."));
	}

	static String resetLabel(boolean detachedMode, Set<String> selection, Function<String, String> kindLabeler) {
		int selectionSize = selection != null ? selection.size() : 0;
		boolean hasSelection = selectionSize > 0;
		if (detachedMode && !hasSelection) {
			return "Restore Preset";
		} else if (detachedMode && selectionSize == 1) {
			return "Restore " + kindLabel(kindLabeler, selection) + " Properties";
		} else if (detachedMode) {
			return "Restore Selected Properties";
		} else if (!hasSelection) {
			return "Reset Preset";
		} else if (selectionSize == 1) {
			return "Reset " + kindLabel(kindLabeler, selection) + " Properties";
		}
		return "Reset Selected Properties";
	}

	static boolean detachedSelectionMatchesPreset(SettingsScreen screen) {
		if (screen.composerSelection.isEmpty()) return screen.detachedWaypointMatchesPreset();
		for (String kind : screen.composerSelection) {
			if (!detachedWaypointElementMatchesPreset(screen, kind)) return false;
		}
		return true;
	}

	static boolean detachedWaypointElementMatchesPreset(SettingsScreen screen, String kind) {
		Waypoint waypoint = screen.detachedStylistWaypoint;
		ModConfig cfg = WaypointsClient.getConfig();
		if (waypoint == null || cfg == null || kind == null) return false;
		HopliteAppearanceScreen.Kind specialKind = screen.detachedSpecialWaypointKind();
		return detachedWaypointElementMatchesPreset(
			waypoint,
			cfg.defaultLabelComposition,
			kind,
			specialKind,
			specialKind != null ? screen.specialPresetComposition(specialKind) : null,
			SettingsScreen.COMPOSER_UNDO_GSON
		);
	}

	static void refreshActionButtons(SettingsScreen screen, ModConfig cfg, LabelComposition comp) {
		if (screen.composerPresetResetButton == null && screen.composerApplyPresetButton == null) {
			return;
		}
		boolean hasSelectionForReset = !screen.composerSelection.isEmpty();
		boolean detachedMode = screen.detachedStylistActive();
		boolean detachedPresetCustomized = detachedMode && !hasSelectionForReset && !screen.detachedWaypointMatchesPresetIgnoringSourcedFields();
		ActionState actionState = actionState(
			detachedMode,
			hasSelectionForReset,
			screen.specialStylistActive(),
			screen.detachedStylistWaypoint,
			screen.activeLabelPreset,
			detachedPresetCustomized,
			detachedMode && hasSelectionForReset && detachedSelectionMatchesPreset(screen),
			!detachedMode && hasSelectionForReset && screen.primaryComposerSelectionMatchesPresetOrigin(comp),
			!detachedMode && !hasSelectionForReset && screen.primaryComposerPresetMatchesResetSource(cfg, comp)
		);
		if (screen.composerApplyPresetButton != null) {
			screen.composerApplyPresetButton.active = actionState.applyActive();
		}
		if (screen.composerPresetResetButton == null) {
			return;
		}
		screen.composerPresetResetButton.active = actionState.resetActive();
	}

	static Runnable detachedResetAction(SettingsScreen screen, ModConfig cfg, LabelComposition comp, boolean hasSelectionForReset) {
		return () -> {
			Waypoint waypoint = screen.detachedStylistWaypoint;
			if (waypoint == null) return;
			if (hasSelectionForReset) {
				boolean changed = false;
				for (String kind : screen.composerSelection) {
					changed |= screen.restoreDetachedWaypointElementFromPreset(cfg, comp, kind);
				}
				if (changed) {
					screen.init();
				}
			} else {
				restoreDetachedPresetState(screen, cfg, waypoint);
			}
		};
	}

	static Runnable primaryResetAction(SettingsScreen screen, ModConfig cfg, LabelComposition comp, boolean hasSelectionForReset) {
		return () -> {
			if (hasSelectionForReset) {
				for (String kind : screen.composerSelection) {
					if (!screen.composerResetElementFromPresetOrigin(comp, kind)) {
						screen.composerResetElement(comp, kind);
					}
				}
			} else {
				screen.resetActiveLabelPreset(cfg);
				screen.init();
				return;
			}
			SettingsComposerChangeCoordinator.save(screen, cfg, comp);
			screen.init();
		};
	}

	static void restoreDetachedPresetState(SettingsScreen screen, ModConfig cfg, Waypoint waypoint) {
		HopliteAppearanceScreen.Kind specialKind = screen.detachedSpecialWaypointKind();
		restoreDetachedPresetState(
			waypoint,
			specialKind,
			screen.specialStylistActive(),
			WaypointsClient.getConfig()
		);
		if (screen.detachedStylistOnSave != null) {
			screen.detachedStylistOnSave.run();
		}
		SettingsComposerCanvasViewport.resetCanvasView(screen);
		screen.loadDetachedComposerStateFromWaypoint(cfg);
		screen.init();
	}

	static ActionState actionState(
		boolean detachedMode,
		boolean hasSelectionForReset,
		boolean specialStylistActive,
		Waypoint detachedWaypoint,
		LabelPreset activePreset,
		boolean detachedPresetCustomized,
		boolean detachedSelectionMatchesPreset,
		boolean primarySelectionMatchesPresetOrigin,
		boolean primaryPresetMatchesResetSource
	) {
		boolean applyActive = detachedMode
			&& !hasSelectionForReset
			&& !specialStylistActive
			&& detachedWaypoint != null
			&& detachedWaypoint.hasSourcePresetId()
			&& detachedPresetCustomized;
		boolean resetActive;
		if (detachedMode) {
			resetActive = detachedWaypoint != null
				&& (specialStylistActive || detachedWaypoint.hasSourcePresetId())
				&& (hasSelectionForReset ? !detachedSelectionMatchesPreset : detachedPresetCustomized);
		} else if (hasSelectionForReset) {
			resetActive = activePreset != null
				&& activePreset.isBuiltIn()
				&& !primarySelectionMatchesPresetOrigin;
		} else {
			resetActive = activePreset != null && !primaryPresetMatchesResetSource;
		}
		return new ActionState(applyActive, resetActive);
	}

	private static String kindLabel(Function<String, String> kindLabeler, Set<String> selection) {
		String kind = selection != null && !selection.isEmpty() ? selection.iterator().next() : "";
		return kindLabeler != null ? kindLabeler.apply(kind) : kind;
	}

	static boolean detachedWaypointMatchesPreset(
		Waypoint waypoint,
		HopliteAppearanceScreen.Kind specialKind,
		LabelComposition specialComposition,
		LabelGlobals specialGlobals
	) {
		if (waypoint == null) return false;
		if (specialKind != null) {
			LabelComposition comp = waypoint.hasLabelComposition() ? waypoint.getLabelComposition() : null;
			LabelGlobals globals = waypoint.hasLabelGlobals() ? waypoint.getLabelGlobals() : null;
			return LabelCompositions.equalsPresetOrigin(comp, specialComposition)
				&& LabelGlobals.equals(globals, specialGlobals);
		}
		LabelPreset preset = waypoint.hasSourcePresetId() ? LabelPresetStore.findById(waypoint.getSourcePresetId()) : null;
		if (preset == null) return false;
		LabelComposition sourceComp = preset.composition;
		LabelGlobals sourceGlobals = preset.globals;
		LabelComposition wpComp = waypoint.hasLabelComposition() ? waypoint.getLabelComposition() : preset.composition;
		LabelGlobals wpGlobals = waypoint.hasLabelGlobals() ? waypoint.getLabelGlobals() : preset.globals;
		return LabelCompositions.equalsPresetOrigin(wpComp, sourceComp) && LabelGlobals.equals(wpGlobals, sourceGlobals);
	}

	static boolean detachedWaypointMatchesPresetIgnoringSourcedFields(
		Waypoint waypoint,
		HopliteAppearanceScreen.Kind specialKind,
		LabelComposition specialComposition,
		LabelGlobals specialGlobals
	) {
		if (waypoint == null) return false;
		if (specialKind != null) {
			LabelComposition comp = waypoint.hasLabelComposition() ? waypoint.getLabelComposition() : null;
			LabelGlobals globals = waypoint.hasLabelGlobals() ? waypoint.getLabelGlobals() : null;
			return LabelCompositions.equalsPresetOriginIgnoringSourcedFields(comp, specialComposition)
				&& LabelGlobals.equals(globals, specialGlobals);
		}
		LabelPreset preset = waypoint.hasSourcePresetId() ? LabelPresetStore.findById(waypoint.getSourcePresetId()) : null;
		if (preset == null) return false;
		LabelComposition wpComp = waypoint.hasLabelComposition() ? waypoint.getLabelComposition() : preset.composition;
		LabelGlobals wpGlobals = waypoint.hasLabelGlobals() ? waypoint.getLabelGlobals() : preset.globals;
		return LabelCompositions.equalsPresetOriginIgnoringSourcedFields(wpComp, preset.composition) && LabelGlobals.equals(wpGlobals, preset.globals);
	}

	static boolean detachedWaypointElementMatchesPreset(
		Waypoint waypoint,
		LabelComposition currentComposition,
		String kind,
		HopliteAppearanceScreen.Kind specialKind,
		LabelComposition specialComposition,
		Gson gson
	) {
		if (waypoint == null || currentComposition == null || kind == null) return false;
		if (specialKind != null) {
			if (specialComposition == null) return false;
			return elementsEqual(currentComposition, specialComposition, kind, gson);
		}
		if (!waypoint.hasSourcePresetId()) return false;
		LabelPreset preset = LabelPresetStore.findById(waypoint.getSourcePresetId());
		if (preset == null || preset.composition == null) return false;
		return elementsEqual(currentComposition, preset.composition, kind, gson);
	}

	static boolean primarySelectionMatchesPresetOrigin(
		LabelPreset preset,
		LabelComposition comp,
		Set<String> selection,
		Gson gson
	) {
		if (preset == null || comp == null) {
			return false;
		}
		LabelComposition source = LabelPresetStore.originCompositionForPreset(preset);
		if (source == null) {
			return false;
		}
		if (selection == null || selection.isEmpty()) {
			return LabelCompositions.equalsPresetOrigin(comp, source);
		}
		for (String kind : selection) {
			if (!elementsEqual(comp, source, kind, gson)) {
				return false;
			}
		}
		return true;
	}

	static boolean primaryPresetMatchesResetSource(LabelPreset preset, ModConfig cfg, LabelComposition comp) {
		if (preset == null || cfg == null) {
			return false;
		}
		LabelComposition originComp = LabelPresetStore.originCompositionForPreset(preset);
		LabelGlobals originGlobals = LabelPresetStore.originGlobalsForPreset(preset);
		boolean compositionMatches = originComp == null || LabelCompositions.equalsPresetOrigin(comp, originComp);
		boolean globalsMatches = originGlobals == null || LabelGlobals.equals(LabelGlobals.fromConfig(cfg), originGlobals);
		return compositionMatches && globalsMatches;
	}

	static void restoreDetachedPresetState(
		Waypoint waypoint,
		HopliteAppearanceScreen.Kind specialKind,
		boolean specialStylistActive,
		ModConfig config
	) {
		if (specialKind != null) {
			if (specialStylistActive) {
				ModConfig.HopliteAppearance defaults = SettingsSpecialAppearanceModel.defaultAppearance(specialKind);
				ModConfig.HopliteAppearance target = SettingsSpecialAppearanceModel.appearance(specialKind, config);
				SettingsSpecialAppearanceModel.copyInto(defaults, target);
				waypoint.setName(SettingsSpecialAppearanceModel.previewName(specialKind, target != null ? target.waypointName : ""));
				waypoint.setColor(target != null ? target.fixedColorRgb : waypoint.getColor());
				waypoint.setDisplayMode(target != null && target.displayMode != null ? target.displayMode : Waypoint.DisplayMode.LABEL_ONLY);
				waypoint.setShowDistanceOverride(target == null || target.showDistance);
			}
			waypoint.clearSourcePresetId();
			waypoint.setLabelComposition(SettingsSpecialAppearanceModel.presetComposition(
				specialKind,
				specialStylistActive,
				SettingsSpecialAppearanceModel.appearance(specialKind, config),
				config
			));
			waypoint.setLabelGlobals(SettingsSpecialAppearanceModel.presetGlobals(
				specialKind,
				specialStylistActive,
				SettingsSpecialAppearanceModel.appearance(specialKind, config),
				config
			));
			waypoint.setLabelType(Waypoint.LabelType.STYLIST);
		} else {
			LabelPreset preset = waypoint.hasSourcePresetId() ? LabelPresetStore.findById(waypoint.getSourcePresetId()) : null;
			if (preset != null) {
				waypoint.clearLabelComposition();
				waypoint.clearLabelGlobals();
				waypoint.setLabelType(Waypoint.LabelType.STYLIST);
				WaypointsClient.saveWaypoints();
			}
		}
	}

	private static boolean elementsEqual(LabelComposition current, LabelComposition source, String kind, Gson gson) {
		Object currentElement = current != null ? current.elementForKind(kind) : null;
		Object sourceElement = source != null ? source.elementForKind(kind) : null;
		return gson.toJson(currentElement).equals(gson.toJson(sourceElement));
	}

	record ActionState(boolean applyActive, boolean resetActive) {
	}
}







