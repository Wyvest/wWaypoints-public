package com.wwaypoints.client.screen;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

final class SettingsRowControls {
	private static final int KEYBIND_WIDTH = 112;

	private SettingsRowControls() {
	}

	private static int searchControlY(int y, int rowHeight, int controlH) {
		return y - SettingsRowTextRenderer.searchCardTopInset() + Math.max(0, (rowHeight - controlH) / 2);
	}

	private static BooleanSupplier enabledSupplier(boolean enabled) {
		return () -> enabled;
	}

	private static boolean enabledNow(BooleanSupplier enabledSupplier) {
		return enabledSupplier == null || enabledSupplier.getAsBoolean();
	}

	static int addSettingRow(
		SettingsScreen screen,
		int y,
		int rowH,
		int rowGap,
		String label,
		String description,
		AbstractWidget control,
		Runnable labelAction
	) {
		return addSettingRow(screen, y, rowH, rowGap, label, description, null, null, control, labelAction, 0);
	}

	static int addActionRow(SettingsScreen screen, int y, int rowH, int rowGap,
		String label, String description, AbstractWidget button, Runnable open) {
		return addSettingRow(screen, y, rowH, rowGap, label, description, null, null, button, open, 24);
	}

	static int addFilterRow(SettingsScreen screen, int y, int rowH, int rowGap,
		String label, String description, AbstractWidget filter) {
		return addSettingRow(screen, y, rowH, rowGap, label, description, null, null, filter, null, 144);
	}

	private static int addSettingRow(
		SettingsScreen screen,
		int y,
		int rowH,
		int rowGap,
		String label,
		String description,
		Component labelComponent,
		Component descriptionComponent,
		AbstractWidget control,
		Runnable labelAction,
		int preferredControlWidth
	) {
		if (!screen.matchesSearchRow(label, description)) {
			return y;
		}
		y = screen.flushSearchHeaders(y);
		int controlW = preferredControlWidth > 0 ? preferredControlWidth
			: SettingsContentRows.preferredControlWidth(screen, control, SettingsContentRows.controlWidthForRows(screen));
		SettingsContentLayout.RowLayout layout = SettingsContentLayout.rowLayout(
			screen.searchFilterMode, screen.panelLeft(), screen.panelRight(), screen.panelWidth(),
            controlW, true
		);
        layout = SettingsRowReverts.reserveLabelSpace(layout, SettingsRowReverts.supports(control) || screen.keybindButtons.containsValue(control));

		int controlH = control != null ? Math.max(rowH, control.getHeight()) : rowH;
		if (control != null) {
			control.setX(layout.controlX());
			control.setY(y);
			control.setWidth(layout.controlW());
			CompatWidget.setHeight(control, controlH);
			screen.addSettingsWidget(control);
		}

		screen.searchRowTextAllowed = true;
		int extra = labelComponent != null || descriptionComponent != null
			? SettingsContentRows.addStyledRowText(screen, y, label, description, labelComponent, descriptionComponent, layout.innerX(), layout.labelW(), rowH)
			: SettingsContentRows.addRowText(screen, y, label, description, layout.innerX(), layout.labelW(), rowH, labelAction);
		screen.searchRowTextAllowed = false;
		int rowHeight = Math.max(rowH, controlH) + extra;
		if (layout.stackControl()) {
			int controlY = y + rowH + extra + 4;
			if (control != null) {
				control.setY(controlY);
			}
			rowHeight = controlY + controlH - y;
		}
		if (!screen.searchFilterMode && !layout.stackControl() && control != null) {
			control.setY(y + Math.max(0, (rowHeight - controlH) / 2));
		}
		if (screen.searchFilterMode) {
			if (control != null) {
				control.setY(searchControlY(y, rowHeight, controlH));
			}
			String meta = screen.currentSearchMetaLine();
			screen.addSearchJumpTarget(meta, label, layout.innerX(), y, layout.labelW(), rowHeight);
		} else if (screen.matchesJumpHighlight(label)) {
			screen.setJumpHighlightBounds(
				layout.innerX() - 6,
				y - 3,
				Math.max(1, layout.controlX() + controlW - layout.innerX() + 12),
				rowHeight + 6
			);
		}

		if (!screen.searchFilterMode && labelAction != null && screen.screenFont() != null) {
			screen.addRowActionTarget(
				new RowActionTarget(
					layout.innerX(),
					y + 2,
					Math.max(18, Math.min(layout.labelW(), screen.screenFont().width(SettingsRowTextRenderer.fitLabel(screen.screenFont(), Component.literal(label != null ? label : ""), layout.labelW())))),
					9 + 4,
					labelAction
				)
			);
		}

		SettingsRowReverts.add(screen, control, label);
		return y + rowHeight + rowGap + screen.searchResultExtraGap();
	}

	static int addKeybindRow(
		SettingsScreen screen,
		int y,
		int rowH,
		int rowGap,
		String label,
		String description,
		KeyMapping mapping,
		Runnable labelAction
	) {
		UiButton button = new UiButton(0, 0, 10, rowH, SettingsKeybindCaptureController.label(screen, mapping), () -> SettingsKeybindCaptureController.begin(screen, mapping));
		button.active = mapping != null;
		if (mapping != null) {
			screen.keybindButtons.put(mapping, button);
			screen.putTip(button, "Click, then press a key or mouse button to bind it.", "Press Esc while rebinding to clear it to Unbound.");
		} else {
			screen.putTip(button, "Restart Minecraft to register this preset keybind.");
		}
		int next = addSettingRow(screen, y, rowH, rowGap, label, description, null, null, button, labelAction, KEYBIND_WIDTH);
        addKeybindRevert(screen, button, mapping, label);
        return next;
	}

	static int addStyledKeybindRow(
		SettingsScreen screen,
		int y,
		int rowH,
		int rowGap,
		String label,
		String description,
		Component labelComponent,
		Component descriptionComponent,
		KeyMapping mapping
	) {
		UiButton button = new UiButton(0, 0, 10, rowH, SettingsKeybindCaptureController.label(screen, mapping), () -> SettingsKeybindCaptureController.begin(screen, mapping));
		button.active = mapping != null;
		if (mapping != null) {
			screen.keybindButtons.put(mapping, button);
			screen.putTip(button, "Click, then press a key or mouse button to bind it.", "Press Esc while rebinding to clear it to Unbound.");
		} else {
			screen.putTip(button, "Restart Minecraft to register this preset keybind.");
		}
		int next = addSettingRow(screen, y, rowH, rowGap, label, description, labelComponent, descriptionComponent, button, null, KEYBIND_WIDTH);
        addKeybindRevert(screen, button, mapping, label);
        return next;
	}

	static int addToggleRow(
		SettingsScreen screen,
		int y,
		int rowH,
		int rowGap,
		String label,
		String description,
		BooleanSupplier getter,
		Consumer<Boolean> setter,
		boolean enabled
	) {
		return addToggleRow(screen, y, rowH, rowGap, label, description, getter, setter, enabledSupplier(enabled));
	}

	static int addToggleRow(
		SettingsScreen screen,
		int y,
		int rowH,
		int rowGap,
		String label,
		String description,
		BooleanSupplier getter,
		Consumer<Boolean> setter,
		BooleanSupplier enabledSupplier
	) {
		if (!screen.matchesSearchRow(label, description)) {
			return y;
		}
		y = screen.flushSearchHeaders(y);
		boolean enabled = enabledNow(enabledSupplier);
		int toggleW = Math.max(42, rowH * 2);
		int toggleH = Math.max(14, rowH - 2);
		int controlW = screen.searchFilterMode ? toggleW : Math.max(toggleW, SettingsContentRows.controlWidthForRows(screen));
		SettingsContentLayout.RowLayout layout = SettingsContentLayout.rowLayout(
			screen.searchFilterMode, screen.panelLeft(), screen.panelRight(), screen.panelWidth(),
            controlW, true
		);
        layout = SettingsRowReverts.reserveLabelSpace(layout, getter instanceof SettingsDefaults.Toggle);

		UiToggle toggle = new UiToggle(screen.searchFilterMode ? layout.controlX() : layout.controlX() + layout.controlW() - toggleW, y + (rowH - toggleH) / 2, toggleW, toggleH, getter, setter);
		toggle.active = enabled;
		screen.addSettingsWidget(toggle);
		SettingsContentRows.bindContentWidgetActive(screen, toggle, enabledSupplier);
		screen.searchRowTextAllowed = true;
		int extra = SettingsContentRows.addRowText(
			screen, y, label, description, layout.innerX(), layout.labelW(), UiTheme.text(), UiTheme.textSubtle(), rowH, null, enabledSupplier
		);
		screen.searchRowTextAllowed = false;
		int rowHeight = rowH + extra;
		if (layout.stackControl()) {
			toggle.setY(y + rowH + extra + 4 + (rowH - toggleH) / 2);
			rowHeight = toggle.getY() + toggleH - y;
		}
		if (!screen.searchFilterMode && !layout.stackControl()) toggle.setY(y + Math.max(0, (rowHeight - toggleH) / 2));
		if (screen.searchFilterMode) {
			toggle.setY(searchControlY(y, rowHeight, toggleH));
			String meta = screen.currentSearchMetaLine();
			screen.addSearchJumpTarget(meta, label, layout.innerX(), y, layout.labelW(), rowHeight);
		} else if (screen.matchesJumpHighlight(label)) {
			screen.setJumpHighlightBounds(
				layout.innerX() - 6,
				y - 3,
				Math.max(1, layout.controlX() + layout.controlW() - layout.innerX() + 12),
				rowHeight + 6
			);
		}

		SettingsRowReverts.add(screen, toggle, label);
		SettingsServerRestriction.addLock(screen, toggle, label);
		return y + rowHeight + rowGap + screen.searchResultExtraGap();
	}

	static int addToggleRowWithButton(
		SettingsScreen screen,
		int y,
		int rowH,
		int rowGap,
		String label,
		String description,
		BooleanSupplier getter,
		Consumer<Boolean> setter,
		boolean enabled,
		String buttonLabel,
		Runnable buttonAction
	) {
		return addToggleRowWithButton(screen, y, rowH, rowGap, label, description, getter, setter, enabledSupplier(enabled), buttonLabel, buttonAction);
	}

	static int addToggleRowWithButton(
		SettingsScreen screen,
		int y,
		int rowH,
		int rowGap,
		String label,
		String description,
		BooleanSupplier getter,
		Consumer<Boolean> setter,
		BooleanSupplier enabledSupplier,
		String buttonLabel,
		Runnable buttonAction
	) {
		return addToggleActionRow(screen, y, rowH, rowGap, label, description, getter, setter, enabledSupplier, buttonLabel, buttonAction, false);
	}

	static int addToggleRowWithPreview(SettingsScreen screen, int y, int rowH, int rowGap, String label,
		String description, BooleanSupplier getter, Consumer<Boolean> setter, Runnable preview) {
		return addToggleActionRow(screen, y, rowH, rowGap, label, description, getter, setter,
			() -> true, "\u25B6", preview, true);
	}

	private static int addToggleActionRow(SettingsScreen screen, int y, int rowH, int rowGap, String label,
		String description, BooleanSupplier getter, Consumer<Boolean> setter, BooleanSupplier enabledSupplier,
		String buttonLabel, Runnable buttonAction, boolean previewButton) {
		if (!screen.matchesSearchRow(label, description)) {
			return y;
		}
		y = screen.flushSearchHeaders(y);
		boolean enabled = enabledNow(enabledSupplier);
		int toggleW = Math.max(42, rowH * 2);
		int toggleH = Math.max(14, rowH - 2);
		boolean menuButton = "Configure".equals(buttonLabel);
		int preferredButtonW = menuButton || previewButton ? 24 : screen.searchFilterMode
			? Math.max(92, Math.min(164, (screen.screenFont() != null ? screen.screenFont().width(Component.literal(buttonLabel != null ? buttonLabel : "Edit")) : 48) + 34))
			: 74;
		int controlW = screen.searchFilterMode ? toggleW + 12 + preferredButtonW : Math.max(SettingsContentRows.controlWidthForRows(screen), toggleW + 8 + preferredButtonW);
		SettingsContentLayout.RowLayout layout = SettingsContentLayout.rowLayout(
			screen.searchFilterMode, screen.panelLeft(), screen.panelRight(), screen.panelWidth(),
            controlW, false
		);
        layout = SettingsRowReverts.reserveLabelSpace(layout, getter instanceof SettingsDefaults.Toggle);

		var actions = SettingsContentLayout.toggleActions(layout.controlX(), layout.controlW(), toggleW);
		int buttonW = menuButton || previewButton ? 24 : actions.buttonW();
		int buttonX = actions.toggleX() - 8 - buttonW;
		int toggleX = actions.toggleX();
		AbstractWidget[] buttonRef = new AbstractWidget[1];
		UiToggle toggle = new UiToggle(toggleX, y + (rowH - toggleH) / 2, toggleW, toggleH, getter, v -> {
			if (setter != null) {
				setter.accept(v);
			}

			AbstractWidget linkedButton = buttonRef[0];
			if (linkedButton != null) {
				boolean linkedActive = enabledNow(enabledSupplier) && (previewButton || (getter != null ? getter.getAsBoolean() : v));
				SettingsContentRows.setContentWidgetActive(screen, linkedButton, linkedActive);
			}
		});
		toggle.active = enabled;
		screen.addSettingsWidget(toggle);
		SettingsContentRows.bindContentWidgetActive(screen, toggle, enabledSupplier);
		AbstractWidget btn = menuButton
			? SettingsMenuButtons.create(screen, buttonX, y, rowH, "Configure " + label, buttonAction)
			: new UiButton(buttonX, y, buttonW, rowH, Component.literal(buttonLabel != null ? buttonLabel : "Edit"), buttonAction != null ? buttonAction : () -> {});
		BooleanSupplier buttonEnabled = () -> enabledNow(enabledSupplier) && (previewButton || getter == null || getter.getAsBoolean());
		if (previewButton) screen.putTip(btn, "Preview " + label);
		btn.active = buttonEnabled.getAsBoolean();
		buttonRef[0] = btn;
		screen.addSettingsWidget(btn);
		SettingsContentRows.bindContentWidgetActive(screen, btn, buttonEnabled);
		screen.searchRowTextAllowed = true;
		int extra = SettingsContentRows.addRowText(
			screen, y, label, description, layout.innerX(), layout.labelW(), UiTheme.text(), UiTheme.textSubtle(), rowH, null, enabledSupplier
		);
		screen.searchRowTextAllowed = false;
		int rowHeight = rowH + extra;
		if (!screen.searchFilterMode) {
			toggle.setY(y + Math.max(0, (rowHeight - toggleH) / 2));
			btn.setY(y + Math.max(0, (rowHeight - rowH) / 2));
		}
		if (screen.searchFilterMode) {
			int centeredY = searchControlY(y, rowHeight, rowH);
			toggle.setY(centeredY + (rowH - toggleH) / 2);
			btn.setY(centeredY);
			String meta = screen.currentSearchMetaLine();
			screen.addSearchJumpTarget(meta, label, layout.innerX(), y, layout.labelW(), rowHeight);
		} else if (screen.matchesJumpHighlight(label)) {
			screen.setJumpHighlightBounds(
				layout.innerX() - 6,
				y - 3,
				Math.max(1, layout.controlX() + layout.controlW() - layout.innerX() + 12),
				rowHeight + 6
			);
		}

		SettingsRowReverts.add(screen, toggle, label);
		SettingsServerRestriction.addLock(screen, toggle, label);
		return y + rowH + rowGap + extra + screen.searchResultExtraGap();
	}

	static int addToggleRowWithKeybindButton(
		SettingsScreen screen,
		int y,
		int rowH,
		int rowGap,
		String label,
		String description,
		BooleanSupplier getter,
		Consumer<Boolean> setter,
		boolean enabled,
		KeyMapping mapping
	) {
		return addToggleRowWithKeybindButton(screen, y, rowH, rowGap, label, description, getter, setter, enabledSupplier(enabled), mapping);
	}

	static int addToggleRowWithKeybindButton(
		SettingsScreen screen,
		int y,
		int rowH,
		int rowGap,
		String label,
		String description,
		BooleanSupplier getter,
		Consumer<Boolean> setter,
		BooleanSupplier enabledSupplier,
		KeyMapping mapping
	) {
		if (!screen.matchesSearchRow(label, description)) {
			return y;
		}
		y = screen.flushSearchHeaders(y);
		boolean enabled = enabledNow(enabledSupplier);
		int toggleW = Math.max(42, rowH * 2);
		int toggleH = Math.max(14, rowH - 2);
		if (screen.searchFilterMode) {
			return addSearchToggleOnlyRow(screen, y, rowH, rowGap, label, description, getter, setter, enabledSupplier, toggleW, toggleH);
		}
		int preferredButtonW = 74;
		int controlW = Math.max(SettingsContentRows.controlWidthForRows(screen), toggleW + 8 + preferredButtonW);
		SettingsContentLayout.RowLayout layout = SettingsContentLayout.rowLayout(
			screen.searchFilterMode, screen.panelLeft(), screen.panelRight(), screen.panelWidth(),
            controlW, false
		);
        layout = SettingsRowReverts.reserveLabelSpace(layout, getter instanceof SettingsDefaults.Toggle);

		var actions = SettingsContentLayout.toggleActions(layout.controlX(), layout.controlW(), toggleW);
		int buttonX = actions.buttonX();
		int buttonW = actions.buttonW();
		int toggleX = actions.toggleX();
		UiToggle toggle = new UiToggle(toggleX, y + (rowH - toggleH) / 2, toggleW, toggleH, getter, setter);
		toggle.active = enabled;
		screen.addSettingsWidget(toggle);
		SettingsContentRows.bindContentWidgetActive(screen, toggle, enabledSupplier);
		UiButton btn = new UiButton(buttonX, y, buttonW, rowH, SettingsKeybindCaptureController.label(screen, mapping), () -> SettingsKeybindCaptureController.begin(screen, mapping));
		screen.keybindButtons.put(mapping, btn);
		btn.active = enabled;
		screen.addSettingsWidget(btn);
		SettingsContentRows.bindContentWidgetActive(screen, btn, enabledSupplier);
		screen.putTip(btn, "Click, then press a key or mouse button to bind it.", "Press Esc while rebinding to clear it to Unbound.");
		screen.searchRowTextAllowed = true;
		int extra = SettingsContentRows.addRowText(
			screen, y, label, description, layout.innerX(), layout.labelW(), UiTheme.text(), UiTheme.textSubtle(), rowH, null, enabledSupplier
		);
		screen.searchRowTextAllowed = false;
		int rowHeight = rowH + extra;
		if (!screen.searchFilterMode) {
			toggle.setY(y + Math.max(0, (rowHeight - toggleH) / 2));
			btn.setY(y + Math.max(0, (rowHeight - rowH) / 2));
		}
		if (screen.searchFilterMode) {
			int centeredY = searchControlY(y, rowHeight, rowH);
			toggle.setY(centeredY + (rowH - toggleH) / 2);
			btn.setY(centeredY);
			String meta = screen.currentSearchMetaLine();
			screen.addSearchJumpTarget(meta, label, layout.innerX(), y, layout.labelW(), rowHeight);
		} else if (screen.matchesJumpHighlight(label)) {
			screen.setJumpHighlightBounds(
				layout.innerX() - 6,
				y - 3,
				Math.max(1, layout.controlX() + layout.controlW() - layout.innerX() + 12),
				rowHeight + 6
			);
		}

		SettingsRowReverts.add(screen, toggle, label);
		SettingsServerRestriction.addLock(screen, toggle, label);
		return y + rowH + rowGap + extra + screen.searchResultExtraGap();
	}

	private static int addSearchToggleOnlyRow(
		SettingsScreen screen,
		int y,
		int rowH,
		int rowGap,
		String label,
		String description,
		BooleanSupplier getter,
		Consumer<Boolean> setter,
		BooleanSupplier enabledSupplier,
		int toggleW,
		int toggleH
	) {
		boolean enabled = enabledNow(enabledSupplier);
		SettingsContentLayout.RowLayout layout = SettingsContentLayout.rowLayout(
			true, screen.panelLeft(), screen.panelRight(), screen.panelWidth(), toggleW, false
		);
        layout = SettingsRowReverts.reserveLabelSpace(layout, getter instanceof SettingsDefaults.Toggle);
		UiToggle toggle = new UiToggle(layout.controlX(), y + (rowH - toggleH) / 2, toggleW, toggleH, getter, setter);
		toggle.active = enabled;
		screen.addSettingsWidget(toggle);
		SettingsContentRows.bindContentWidgetActive(screen, toggle, enabledSupplier);
		screen.searchRowTextAllowed = true;
		int extra = SettingsContentRows.addRowText(
			screen, y, label, description, layout.innerX(), layout.labelW(), UiTheme.text(), UiTheme.textSubtle(), rowH, null, enabledSupplier
		);
		screen.searchRowTextAllowed = false;
		int rowHeight = rowH + extra;
		toggle.setY(searchControlY(y, rowHeight, toggleH));
		String meta = screen.currentSearchMetaLine();
		screen.addSearchJumpTarget(meta, label, layout.innerX(), y, layout.labelW(), rowHeight);
		SettingsRowReverts.add(screen, toggle, label);
		SettingsServerRestriction.addLock(screen, toggle, label);
		return y + rowHeight + rowGap + screen.searchResultExtraGap();
	}

    private static void addKeybindRevert(SettingsScreen screen, UiButton button, KeyMapping mapping, String label) {
        if (mapping == null || screen.searchIndexingMode) return;
        SettingsRowReverts.add(screen, button, new DefaultSetting() {
            public boolean differsFromDefault() { return !mapping.isDefault(); }
            public void revertToDefault() {
                SettingsKeybindCaptureController.cancel(screen, false);
                com.wwaypoints.WaypointsClient.rebindKeyMapping(mapping, mapping.getDefaultKey());
                button.setMessage(SettingsKeybindCaptureController.label(screen, mapping));
            }
        }, label);
    }


}







