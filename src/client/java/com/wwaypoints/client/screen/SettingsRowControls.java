package com.wwaypoints.client.screen;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

final class SettingsRowControls {
	private SettingsRowControls() {
	}

	private static int searchControlY(int y, int rowHeight, int controlH) {
		return y - SettingsRowTextRenderer.searchCardTopInset() + Math.max(0, (rowHeight - controlH) / 2);
	}

	private static int rowLabelColor(boolean enabled) {
		return enabled ? UiTheme.TEXT : UiTheme.TEXT_SUBTLE;
	}

	private static int rowDescriptionColor(boolean enabled) {
		return enabled ? UiTheme.TEXT_SUBTLE : 0xFF687486;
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
		return addSettingRow(screen, y, rowH, rowGap, label, description, null, null, control, labelAction);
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
		Runnable labelAction
	) {
		if (!screen.matchesSearchRow(label, description)) {
			return y;
		}
		y = screen.flushSearchHeaders(y);
		int controlW = screen.searchFilterMode
			? SettingsContentRows.preferredSearchControlWidth(screen, control, SettingsContentRows.controlWidthForRows(screen))
			: SettingsContentRows.controlWidthForRows(screen);
		SettingsContentLayout.RowLayout layout = SettingsContentLayout.rowLayout(
			screen.searchFilterMode, screen.panelLeft(), screen.panelRight(), screen.panelWidth(), controlW, true
		);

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
					Math.max(18, Math.min(layout.labelW(), screen.screenFont().width(label != null ? label : ""))),
					9 + 4,
					labelAction
				)
			);
		}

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
		return addSettingRow(screen, y, rowH, rowGap, label, description, button, labelAction);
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
		return addSettingRow(screen, y, rowH, rowGap, label, description, labelComponent, descriptionComponent, button, null);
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
			screen.searchFilterMode, screen.panelLeft(), screen.panelRight(), screen.panelWidth(), controlW, true
		);

		UiToggle toggle = new UiToggle(layout.controlX(), y + (rowH - toggleH) / 2, toggleW, toggleH, getter, setter);
		toggle.active = enabled;
		screen.addSettingsWidget(toggle);
		SettingsContentRows.bindContentWidgetActive(screen, toggle, enabledSupplier);
		screen.searchRowTextAllowed = true;
		int extra = SettingsContentRows.addRowText(
			screen, y, label, description, layout.innerX(), layout.labelW(), rowLabelColor(enabled), rowDescriptionColor(enabled), rowH
		);
		screen.searchRowTextAllowed = false;
		int rowHeight = rowH + extra;
		if (layout.stackControl()) {
			toggle.setY(y + rowH + extra + 4 + (rowH - toggleH) / 2);
			rowHeight = toggle.getY() + toggleH - y;
		}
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
		if (!screen.matchesSearchRow(label, description)) {
			return y;
		}
		y = screen.flushSearchHeaders(y);
		boolean enabled = enabledNow(enabledSupplier);
		int toggleW = Math.max(42, rowH * 2);
		int toggleH = Math.max(14, rowH - 2);
		int preferredButtonW = screen.searchFilterMode
			? Math.max(92, Math.min(164, (screen.screenFont() != null ? screen.screenFont().width(Component.literal(buttonLabel != null ? buttonLabel : "Edit")) : 48) + 34))
			: 74;
		int controlW = screen.searchFilterMode ? toggleW + 12 + preferredButtonW : Math.max(SettingsContentRows.controlWidthForRows(screen), toggleW + 8 + preferredButtonW);
		SettingsContentLayout.RowLayout layout = SettingsContentLayout.rowLayout(
			screen.searchFilterMode, screen.panelLeft(), screen.panelRight(), screen.panelWidth(), controlW, false
		);

		int buttonX = layout.controlX() + toggleW + (screen.searchFilterMode ? 12 : 8);
		int buttonW = Math.max(54, Math.min(96, layout.controlX() + layout.controlW() - buttonX));
		UiButton[] buttonRef = new UiButton[1];
		UiToggle toggle = new UiToggle(layout.controlX(), y + (rowH - toggleH) / 2, toggleW, toggleH, getter, v -> {
			if (setter != null) {
				setter.accept(v);
			}

			UiButton linkedButton = buttonRef[0];
			if (linkedButton != null) {
				boolean linkedActive = enabledNow(enabledSupplier) && (getter != null ? getter.getAsBoolean() : v);
				SettingsContentRows.setContentWidgetActive(screen, linkedButton, linkedActive);
			}
		});
		toggle.active = enabled;
		screen.addSettingsWidget(toggle);
		SettingsContentRows.bindContentWidgetActive(screen, toggle, enabledSupplier);
		UiButton btn = new UiButton(
			buttonX, y, buttonW, rowH, Component.literal(buttonLabel != null ? buttonLabel : "Edit"), buttonAction != null ? buttonAction : () -> {}
		);
		BooleanSupplier buttonEnabled = () -> enabledNow(enabledSupplier) && (getter == null || getter.getAsBoolean());
		btn.active = buttonEnabled.getAsBoolean();
		buttonRef[0] = btn;
		screen.addSettingsWidget(btn);
		SettingsContentRows.bindContentWidgetActive(screen, btn, buttonEnabled);
		screen.searchRowTextAllowed = true;
		int extra = SettingsContentRows.addRowText(
			screen, y, label, description, layout.innerX(), layout.labelW(), rowLabelColor(enabled), rowDescriptionColor(enabled), rowH, null, enabledSupplier
		);
		screen.searchRowTextAllowed = false;
		int rowHeight = rowH + extra;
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

	private static int addToggleRowWithKeybindButton(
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
			screen.searchFilterMode, screen.panelLeft(), screen.panelRight(), screen.panelWidth(), controlW, false
		);

		int buttonX = layout.controlX() + toggleW + (screen.searchFilterMode ? 12 : 8);
		int buttonW = Math.max(54, Math.min(96, layout.controlX() + layout.controlW() - buttonX));
		UiToggle toggle = new UiToggle(layout.controlX(), y + (rowH - toggleH) / 2, toggleW, toggleH, getter, setter);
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
			screen, y, label, description, layout.innerX(), layout.labelW(), rowLabelColor(enabled), rowDescriptionColor(enabled), rowH, null, enabledSupplier
		);
		screen.searchRowTextAllowed = false;
		int rowHeight = rowH + extra;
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
		UiToggle toggle = new UiToggle(layout.controlX(), y + (rowH - toggleH) / 2, toggleW, toggleH, getter, setter);
		toggle.active = enabled;
		screen.addSettingsWidget(toggle);
		SettingsContentRows.bindContentWidgetActive(screen, toggle, enabledSupplier);
		screen.searchRowTextAllowed = true;
		int extra = SettingsContentRows.addRowText(
			screen, y, label, description, layout.innerX(), layout.labelW(), rowLabelColor(enabled), rowDescriptionColor(enabled), rowH, null, enabledSupplier
		);
		screen.searchRowTextAllowed = false;
		int rowHeight = rowH + extra;
		toggle.setY(searchControlY(y, rowHeight, toggleH));
		String meta = screen.currentSearchMetaLine();
		screen.addSearchJumpTarget(meta, label, layout.innerX(), y, layout.labelW(), rowHeight);
		return y + rowHeight + rowGap + screen.searchResultExtraGap();
	}
}







