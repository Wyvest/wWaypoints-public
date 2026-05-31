package com.wwaypoints.client.screen;

import com.wwaypoints.client.label.preset.LabelPreset;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class PresetDeleteConfirmScreen extends Screen {
	private static final int PANEL_W = 286;
	private static final int PANEL_H = 98;
	private static final int PAD = 12;

	public record AffectCounts(int pristine, int customized) {
		public int total() {
			return pristine + customized;
		}
	}

	private final Screen parent;
	private final LabelPreset preset;
	private final AffectCounts counts;
	private final Consumer<Boolean> onResult;
	private int panelX;
	private int panelY;
	private int panelW;
	private int panelH;

	public PresetDeleteConfirmScreen(Screen parent, LabelPreset preset, AffectCounts counts, Consumer<Boolean> onResult) {
		super(Component.literal("Delete Preset?"));
		this.parent = parent;
		this.preset = preset;
		this.counts = counts != null ? counts : new AffectCounts(0, 0);
		this.onResult = onResult;
	}

	@Override
	protected void init() {
		this.clearWidgets();
		layoutPanel();

		int btnY = panelY + panelH - 25;
		int cancelW = 70;
		int deleteW = 70;
		int gap = 7;
		int cancelX = panelX + panelW - PAD - cancelW;
		int deleteX = cancelX - gap - deleteW;
		addRenderableWidget(new GlassyButton(deleteX, btnY, deleteW, 18, Component.literal("Delete"), () -> resolve(true), false, GlassyButton.Style.DANGER));
		addRenderableWidget(new GlassyButton(cancelX, btnY, cancelW, 18, Component.literal("Cancel"), () -> resolve(false)));
	}

	private void layoutPanel() {
		panelW = Math.min(PANEL_W, Math.max(236, this.width - 32));
		panelH = PANEL_H;
		panelX = (this.width - panelW) / 2;
		panelY = (this.height - panelH) / 2;
	}

	private void resolve(boolean confirmed) {
		if (onResult != null) onResult.accept(confirmed);
		else if (this.minecraft != null) this.minecraft.setScreen(parent);
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (event != null && event.key() == 256) {
			resolve(false);
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
		layoutPanel();
		g.fill(0, 0, this.width, this.height, 0x78000000);
		g.fill(panelX - 3, panelY - 3, panelX + panelW + 3, panelY + panelH + 3, 0x24000000);
		g.fill(panelX, panelY, panelX + panelW, panelY + panelH, 0xC0101010);
		g.renderOutline(panelX, panelY, panelW, panelH, 0x38FFFFFF);
		g.fill(panelX, panelY, panelX + 2, panelY + panelH, 0xA0FF6B6B);

		String pname = preset != null && preset.name != null ? preset.name : "(unknown)";
		int contentX = panelX + PAD;
		int contentW = panelW - PAD * 2;
		int y = panelY + 11;
		g.drawString(this.font, Component.literal("Delete preset"), contentX, y, GlassyTheme.TEXT_SUBTLE, false);
		y += 14;
		g.drawString(this.font, Component.literal("Delete ").append(Component.literal(pname).withStyle(ChatFormatting.YELLOW)).append("?"), contentX, y, GlassyTheme.TEXT, false);

		int total = counts.total();
		String summary = total + " waypoint" + (total == 1 ? "" : "s") + " reference this preset.";
		y += 14;
		g.drawString(this.font, Component.literal(summary), contentX, y, GlassyTheme.TEXT_MUTED, false);

		y += 12;
		if (counts.pristine() > 0) {
			g.drawString(this.font, Component.literal(counts.pristine() + " exact uses reset to default."), contentX, y, GlassyTheme.TEXT_SUBTLE, false);
			y += 10;
		}
		if (counts.customized() > 0) {
			g.drawString(this.font, Component.literal(counts.customized() + " custom styles keep their look."), contentX, y, GlassyTheme.TEXT_SUBTLE, false);
		}
		super.render(g, mouseX, mouseY, delta);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
