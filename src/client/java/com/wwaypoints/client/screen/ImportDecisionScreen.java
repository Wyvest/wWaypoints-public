package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/** Selects an import policy while keeping the destination and the actions readable. */
final class ImportDecisionScreen extends ScaledModalScreen {
	record Choice(String label, Runnable action) {}

	private static final int DESTINATION_MAX_LINES = 4;
	private static final int GAP = 6;
	private static final int DESCRIPTION_TOP = 36;
	private final String description;
	private final String destination;
	private final Choice keep;
	private final Choice replace;
	private List<FormattedCharSequence> descriptionLines = List.of();
	private List<FormattedCharSequence> destinationLines = List.of();
	private int destinationY;
	private int footerTop;

	ImportDecisionScreen(Screen parent, String title, String description, String destination, Choice keep, Choice replace) {
		super(parent, Component.literal(title), 460, 214, 156);
		this.description = description;
		this.destination = destination;
		this.keep = keep;
		this.replace = replace;
		padding = 16;
	}

	@Override protected int minimumLayoutWidth() { return 400; }
	@Override protected int minimumLayoutHeight() { return preferredPanelHeight + 24; }

	@Override
	protected void initModal() {
		int contentWidth = panelWidth - padding * 2;
		int lineStep = font.lineHeight + 3;
		descriptionLines = font.split(Component.literal(description), contentWidth);
		destinationLines = UiRenderUtil.wrapWithEllipsis(font, destination, contentWidth, DESTINATION_MAX_LINES);

		int destinationTop = DESCRIPTION_TOP + descriptionLines.size() * lineStep + GAP;
		int choicesTop = destinationTop + destinationLines.size() * lineStep + 12;
		int actionsHeight = buttonHeight * 2 + GAP;
		panelHeight = choicesTop + actionsHeight + 10 + ImportUiChrome.ACTION_FOOTER_HEIGHT;
		panelY = (height - panelHeight) / 2;
		destinationY = panelY + destinationTop;
		footerTop = panelY + panelHeight - ImportUiChrome.ACTION_FOOTER_HEIGHT;

		int right = panelX + panelWidth - padding;
		int cancelY = ImportUiChrome.footerActionTop(panelY + panelHeight, ImportUiChrome.ACTION_FOOTER_HEIGHT, buttonHeight);
		addModalWidget(new UiButton(right - 84, cancelY, 84, buttonHeight,
			Component.literal("Cancel"), this::closeToParent));
		addChoice(keep, panelY + choicesTop, UiButton.Style.PRIMARY);
		addChoice(replace, panelY + choicesTop + buttonHeight + GAP, UiButton.Style.DANGER);
		addModalWidget(UiDialogClose.button(panelX + panelWidth, panelY, PANEL_HEADER_HEIGHT, this::closeToParent));
	}

	private void addChoice(Choice choice, int y, UiButton.Style style) {
		addModalWidget(new UiButton(panelX + padding, y, panelWidth - padding * 2, buttonHeight,
			Component.literal(choice.label()), choice.action(), true, style));
	}

	@Override
	protected void renderModalHeaderTitle(GuiGraphics graphics) {
		graphics.drawString(font, title, panelX + padding,
			UiRenderUtil.centeredTextY(panelY, PANEL_HEADER_HEIGHT, font.lineHeight), UiTheme.TEXT, false);
	}

	@Override
	protected void renderModalContent(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		drawLines(graphics, descriptionLines, panelY + DESCRIPTION_TOP, UiTheme.TEXT);
		drawLines(graphics, destinationLines, destinationY, UiTheme.TEXT_MUTED);
		graphics.hLine(panelX + padding, panelX + panelWidth - padding - 1, footerTop, UiTheme.PANEL_BORDER);
	}

	private void drawLines(GuiGraphics graphics, List<FormattedCharSequence> lines, int y, int color) {
		for (var line : lines) {
			graphics.drawString(font, line, panelX + padding, y, color, false);
			y += font.lineHeight + 3;
		}
	}
}
