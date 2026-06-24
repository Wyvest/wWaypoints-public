package com.wwaypoints.client.screen;

import net.minecraft.network.chat.Component;

final class ModalFormActions {
	private static final int BUTTON_WIDTH = 74;
	private static final int GAP = 6;

	private ModalFormActions() {
	}

	static UiButton addOkResetCancel(
		ScaledModalScreen screen,
		Runnable onOk,
		Runnable onReset,
		Runnable onCancel
	) {
		int groupW = BUTTON_WIDTH * 3 + GAP * 2;
		int groupX = screen.panelX + screen.panelWidth - screen.padding - groupW;
		int y = screen.panelY + screen.panelHeight - screen.padding - screen.buttonHeight;

		UiButton ok = new UiButton(groupX, y, BUTTON_WIDTH, screen.buttonHeight, Component.literal("OK"), onOk, true, UiButton.Style.PRIMARY);
		screen.addModalWidget(ok);
		screen.addModalWidget(new UiButton(groupX + BUTTON_WIDTH + GAP, y, BUTTON_WIDTH, screen.buttonHeight, Component.literal("Reset"), onReset));
		screen.addModalWidget(new UiButton(groupX + (BUTTON_WIDTH + GAP) * 2, y, BUTTON_WIDTH, screen.buttonHeight, Component.literal("Cancel"), onCancel));
		return ok;
	}
}
