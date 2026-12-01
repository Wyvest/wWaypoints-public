package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.List;

/** Import decisions share the same scale and measured text layout as other modals. */
final class ImportDecisionScreen extends ScaledModalScreen {
    record Choice(String label, Runnable action, boolean emphasized) {}
    private final String message;
    private final List<Choice> primaryChoices;
    private final Choice cancelChoice;
    private List<net.minecraft.util.FormattedCharSequence> lines = List.of();

    ImportDecisionScreen(net.minecraft.client.gui.screens.Screen parent, String message,
        List<Choice> primaryChoices, Choice cancelChoice) {
        super(parent, Component.literal("Import waypoints"), 460, 280, 130);
        this.message = message == null ? "" : message;
        this.primaryChoices = primaryChoices == null ? List.of() : List.copyOf(primaryChoices);
        this.cancelChoice = cancelChoice;
    }
	static ImportDecisionScreen confirm(Screen parent, String message, Runnable onConfirm, Runnable onCancel) {
		return new ImportDecisionScreen(
			parent,
			message,
			List.of(new Choice("Import", onConfirm, true)),
			new Choice("Cancel", onCancel, false)
		);
	}

	static ImportDecisionScreen choose(
		Screen parent,
		String message,
		String leftLabel,
		String rightLabel,
		Runnable onLeft,
		Runnable onRight,
		String cancelLabel,
		Runnable onCancel
	) {
		return new ImportDecisionScreen(
			parent,
			message,
			List.of(
				new Choice(leftLabel != null ? leftLabel : "Left", onLeft, true),
				new Choice(rightLabel != null ? rightLabel : "Right", onRight, false)
			),
			new Choice(cancelLabel != null ? cancelLabel : "Cancel", onCancel, false)
		);
	}

    @Override protected int minimumLayoutWidth() { return 400; }
    @Override protected int minimumLayoutHeight() { return 260; }
    @Override protected void initModal() {
        lines = font.split(Component.literal(message), panelWidth - 32);
        int textHeight = lines.size() * (font.lineHeight + 3);
        int choiceRows = primaryChoices.size() > 1 ? primaryChoices.size() : 0;
        panelHeight = 44 + textHeight + choiceRows * 26 + 52;
        panelY = (height - panelHeight) / 2;
        int y = panelY + 44 + textHeight;
        if (primaryChoices.size() > 1) {
            for (Choice choice : primaryChoices) {
                addModalWidget(new UiButton(panelX + 16, y, panelWidth - 32, 20,
                    Component.literal(choice.label()), () -> run(choice), choice.emphasized(), choice.emphasized() ? UiButton.Style.PRIMARY : UiButton.Style.DEFAULT));
                y += 26;
            }
        } else if (!primaryChoices.isEmpty()) {
            Choice choice = primaryChoices.get(0);
            addModalWidget(new UiButton(panelX + panelWidth - 196, panelY + panelHeight - 34, 180, 20,
                Component.literal(choice.label()), () -> run(choice), true, UiButton.Style.PRIMARY));
        }
        if (cancelChoice != null) addModalWidget(new UiButton(panelX + 16, panelY + panelHeight - 34,
            84, 20, Component.literal(cancelChoice.label()), this::cancel));
    }
    @Override protected void renderModalHeaderTitle(GuiGraphics g) {
        g.drawString(font, title, panelX + 16, panelY + 8, UiTheme.text(), false);
    }
    @Override protected void renderModalContent(GuiGraphics g, int mx, int my, float delta) {
        int y = panelY + 40;
        for (var line : lines) { g.drawString(font, line, panelX + 16, y, UiTheme.text(), false); y += font.lineHeight + 3; }
    }
    @Override public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (event != null && event.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) { cancel(); return true; }
        return super.keyPressed(event);
    }
    private void run(Choice choice) { if (choice != null && choice.action() != null) choice.action().run(); }
    private void cancel() { if (cancelChoice != null) run(cancelChoice); else closeToParent(); }
}
