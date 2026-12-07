package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.GuiCompat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Informational hosting-loss popup. Runtime dispatch waits for authoritative backend reasons. */
public final class SharedFolderLocalNoticeScreen extends ScaledModalScreen {
	private static final Identifier FOLDER = com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/folder_closed.png");
	private final SharedFolderLocalNotice notice;
	private final Runnable openAccess;

	public SharedFolderLocalNoticeScreen(Screen parent, SharedFolderLocalNotice notice, Runnable openAccess) {
		super(parent, Component.literal(notice.title()), 470, 270, 220);
		this.notice = notice;
		this.openAccess = openAccess;
	}

	/** Read by the OneClient-native window that replaces this screen. */
	SharedFolderLocalNotice notice() { return notice; }
	Runnable openAccess() { return openAccess; }

	private int contentHeight(int textWidth) {
		int height = 36;
		for (String paragraph : notice.paragraphs()) height += font.split(Component.literal(paragraph), textWidth).size() * (font.lineHeight + 3) + 10;
		return height;
	}

	@Override protected int minimumLayoutWidth() { return 494; }
	@Override protected int minimumLayoutHeight() { return 44 + contentHeight(434) + 46 + 24; }

	@Override protected void initModal() {
		padding = 18;
		panelHeight = 44 + contentHeight(panelWidth - padding * 2) + 46;
		panelY = (height - panelHeight) / 2;
		int y = panelY + panelHeight - padding - 24;
		addModalWidget(new UiButton(panelX + panelWidth - padding - 90, y, 90, 24,
			Component.literal("Keep local"), this::closeToParent, true));
		if (notice.showAccessAction() && openAccess != null) addModalWidget(new UiButton(panelX + padding, y, 140, 24,
			Component.literal("Sharing access"), openAccess));
	}

	@Override protected void renderModalContent(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		int x = panelX + padding;
		int y = panelY + 42;
		GuiCompat.blit(graphics, FOLDER, x, y, 0, 0, 16, 16, 16, 16, UiTheme.textMuted());
		graphics.drawString(font, notice.reasonTitle(), x + 25, y + 4, UiTheme.text(), false);
		y += 34;
		for (String paragraph : notice.paragraphs()) {
			for (var line : font.split(Component.literal(paragraph), panelWidth - padding * 2)) {
				graphics.drawString(font, line, x, y, UiTheme.textMuted(), false);
				y += font.lineHeight + 3;
			}
			y += 10;
		}
	}
}
