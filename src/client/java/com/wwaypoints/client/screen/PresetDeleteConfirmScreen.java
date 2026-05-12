package com.wwaypoints.client.screen;

import com.wwaypoints.client.label.preset.LabelPreset;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class PresetDeleteConfirmScreen extends Screen {
	private static final int PANEL_W = 320;
	private static final int PANEL_H = 118;
	private static final int HEADER_H = 22;
	private static final int PAD = 10;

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

		int btnY = panelY + panelH - 28;
		int cancelW = 82;
		int deleteW = 82;
		int gap = 6;
		int cancelX = panelX + panelW - PAD - cancelW;
		int deleteX = cancelX - gap - deleteW;
		addRenderableWidget(new GlassyButton(deleteX, btnY, deleteW, 20, Component.literal("Delete"), () -> resolve(true), true, GlassyButton.Style.DANGER));
		addRenderableWidget(new GlassyButton(cancelX, btnY, cancelW, 20, Component.literal("Cancel"), () -> resolve(false)));
	}

	private void layoutPanel() {
		panelW = Math.min(PANEL_W, Math.max(260, this.width - 32));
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
		g.fill(0, 0, this.width, this.height, GlassyTheme.OVERLAY_DIM);
		g.fill(panelX - 6, panelY - 6, panelX + panelW + 6, panelY + panelH + 6, 0x30000000);
		g.fill(panelX, panelY, panelX + panelW, panelY + panelH, GlassyTheme.PANEL_BG);
		g.renderOutline(panelX, panelY, panelW, panelH, GlassyTheme.PANEL_BORDER);
		g.fill(panelX, panelY, panelX + panelW, panelY + HEADER_H, GlassyTheme.PANEL_HEADER_BG);
		g.drawCenteredString(this.font, Component.literal("Delete Preset"), panelX + panelW / 2, panelY + 7, GlassyTheme.TEXT);

		String pname = preset != null && preset.name != null ? preset.name : "(unknown)";
		int contentX = panelX + PAD;
		int contentW = panelW - PAD * 2;
		int y = panelY + HEADER_H + 10;
		g.drawString(this.font, Component.literal("Delete ").append(Component.literal(pname).withStyle(ChatFormatting.YELLOW)).append("?"), contentX, y, GlassyTheme.TEXT, false);

		int total = counts.total();
		String summary = total + " waypoint" + (total == 1 ? "" : "s") + " reference this preset.";
		y += 17;
		g.fill(contentX, y - 5, contentX + contentW, y + 15, GlassyTheme.CONTROL_BG_DISABLED);
		g.renderOutline(contentX, y - 5, contentW, 20, GlassyTheme.PANEL_BORDER);
		g.drawString(this.font, Component.literal(summary), contentX + 6, y, GlassyTheme.TEXT_MUTED, false);

		y += 24;
		if (counts.pristine() > 0) {
			g.drawString(this.font, Component.literal(counts.pristine() + " exact uses reset to default."), contentX, y, GlassyTheme.TEXT_MUTED, false);
			y += 10;
		}
		if (counts.customized() > 0) {
			g.drawString(this.font, Component.literal(counts.customized() + " custom styles keep their look."), contentX, y, GlassyTheme.TEXT_MUTED, false);
		}
		super.render(g, mouseX, mouseY, delta);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
