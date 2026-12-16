package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import com.wwaypoints.client.compat.GuiCompat;
import com.wwaypoints.client.compat.InputCompat;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** Owns the interactive controls of the library's Create and Copy dialogs. */
final class PresetLibraryNameDialogs {
	private final List<AbstractWidget> controls = new ArrayList<>();
	private final List<UiButton> cards = new ArrayList<>();
	private PresetLibraryModalEditBox name;
	private UiButton cancel;
	private UiButton submit;
	private UiTextureButton close;

	void init(PresetLibraryScreen screen) {
		controls.clear();
		cards.clear();
		if (!screen.createModalOpen && screen.duplicateModalPreset == null) return;

		boolean create = screen.createModalOpen;
		int x = create ? screen.createModalX() : screen.duplicateModalX();
		int y = create ? screen.createModalY() : screen.duplicateModalY();
		int w = create ? screen.createModalW() : screen.duplicateModalW();
		int h = create ? screen.createModalH() : screen.duplicateModalH();
		int buttonW = create ? 80 : 82;
		int buttonH = create ? 22 : 24;
		int buttonY = y + h - 12 - buttonH;
		int submitX = x + w - 24 - buttonW;
		Runnable dismiss = create ? screen::cancelCreateFlow : screen::closeDuplicateModal;
		cancel = button(screen, submitX - 8 - buttonW, buttonY, buttonW, buttonH, "Cancel", dismiss, UiButton.Style.DEFAULT);
		name = create ? createName(screen) : duplicateName(screen);
		controls.add(name);
		screen.addLibraryWidget(name);
		if (create) addCards(screen);
		submit = button(screen, submitX, buttonY, buttonW, buttonH, create ? "Create" : "Copy",
			create ? screen::confirmCreatePreset : screen::confirmDuplicatePreset, UiButton.Style.PRIMARY);
		submit.active = !create || screen.selectedBuiltIn != null;
		close = add(screen, UiDialogClose.button(x + w, y, PresetLibraryScreenState.MODAL_HEADER_HEIGHT, dismiss));
		screen.setFocused(null);
	}

	private static PresetLibraryModalEditBox createName(PresetLibraryScreen screen) {
		int w = screen.createNameFieldW();
		var input = new PresetLibraryModalEditBox(screen.uiFont(), screen.createNameFieldX(w), screen.createNameFieldY(),
			w, PresetLibraryScreenState.NAME_FIELD_H, Component.literal("Preset name"),
			() -> screen.createModalOpen, () -> screen.createModalOpenedAtMs,
			screen::createModalX, screen::createModalY, screen::createModalW, screen::createModalH);
		setUpName(input, screen.presetNameDraft);
		input.setResponder(value -> {
			screen.presetNameDraft = value;
			screen.validationError = "";
		});
		screen.createNameBox = input;
		return input;
	}

	private static PresetLibraryModalEditBox duplicateName(PresetLibraryScreen screen) {
		int w = screen.duplicateNameFieldW();
		var input = new PresetLibraryModalEditBox(screen.uiFont(), screen.duplicateNameFieldX(w), screen.duplicateNameFieldY(),
			w, PresetLibraryScreenState.NAME_FIELD_H, Component.literal("Preset name"),
			() -> screen.duplicateModalPreset != null, () -> screen.duplicateModalOpenedAtMs,
			screen::duplicateModalX, screen::duplicateModalY, screen::duplicateModalW, screen::duplicateModalH);
		setUpName(input, screen.duplicateNameDraft);
		input.setResponder(value -> {
			screen.duplicateNameDraft = value;
			screen.duplicateValidationError = "";
		});
		screen.duplicateNameBox = input;
		return input;
	}

	private static void setUpName(PresetLibraryModalEditBox input, String draft) {
		input.setMaxLength(32);
		input.setBordered(true);
		input.setValue(draft == null ? "" : draft);
		input.setCursorPosition(input.getValue().length());
		input.setHighlightPos(input.getCursorPosition());
	}

	private void addCards(PresetLibraryScreen screen) {
		var bounds = screen.createCards();
		for (int i = 0; i < screen.builtInRows.size(); i++) {
			var definition = screen.builtInRows.get(i);
			cards.add(button(screen, bounds.x(i), bounds.y(), bounds.width(), bounds.height(), definition.displayName(), () -> {
				screen.selectedBuiltIn = definition;
				submit.active = true;
				name.setValue(LabelPresetStore.suggestedNameForBuiltIn(definition.builtInId()));
				name.setCursorPosition(name.getValue().length());
				name.setHighlightPos(name.getCursorPosition());
			}, UiButton.Style.DEFAULT));
		}
	}

	private UiButton button(PresetLibraryScreen screen, int x, int y, int w, int h, String label,
		Runnable action, UiButton.Style style) {
		return add(screen, new UiButton(x, y, w, h, Component.literal(label), action, true, style));
	}

	private <T extends AbstractWidget> T add(PresetLibraryScreen screen, T widget) {
		controls.add(widget);
		screen.addNameDialogInput(widget);
		return widget;
	}

	void renderActions(GuiGraphics graphics, int mouseX, int mouseY) {
		GuiCompat.render(cancel, graphics, mouseX, mouseY, 0);
		GuiCompat.render(submit, graphics, mouseX, mouseY, 0);
		GuiCompat.render(close, graphics, mouseX, mouseY, 0);
	}

	boolean cardFocused(int index) {
		return index < cards.size() && cards.get(index).isFocused();
	}

	boolean click(PresetLibraryScreen screen, MouseButtonEvent event, boolean doubleClick) {
		for (AbstractWidget control : controls) {
			if (InputCompat.mouseClicked(control, event, doubleClick)) {
				if (controls.contains(control)) {
					screen.setFocused(control);
				screen.setDragging(control == name && event.button() == 0);
				}
				return true;
			}
		}
		if (event.button() == 0) screen.setFocused(null);
		return true;
	}

	boolean release(PresetLibraryScreen screen, MouseButtonEvent event) {
		if (controls.contains(screen.getFocused())) InputCompat.mouseReleased(screen.getFocused(), event);
		if (event.button() == 0) screen.setDragging(false);
		return true;
	}

	boolean keyPressed(PresetLibraryScreen screen, KeyEvent event) {
		if (event == null) return false;
		if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
			if (screen.createModalOpen) screen.cancelCreateFlow();
			else screen.closeDuplicateModal();
			return true;
		}
		if (event.key() == GLFW.GLFW_KEY_TAB) {
			var focusable = controls.stream().filter(widget -> widget.active && WidgetVisibility.get(widget)).toList();
			int index = focusable.indexOf(screen.getFocused());
			int next = InputCompat.isShiftDown(event) ? (index <= 0 ? focusable.size() - 1 : index - 1)
				: (index + 1) % focusable.size();
			screen.setFocused(focusable.get(next));
			return true;
		}
		if (screen.getFocused() == name
			&& (event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER)) {
			if (screen.createModalOpen) screen.confirmCreatePreset();
			else screen.confirmDuplicatePreset();
			return true;
		}
		if (controls.contains(screen.getFocused())) InputCompat.keyPressed(screen.getFocused(), event);
		return true;
	}
}
