package com.wwaypoints.client.screen;

import org.lwjgl.glfw.GLFW;

import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class PresetDeleteConfirmScreen extends com.wwaypoints.client.compat.CompatScreen {
	private static final int PANEL_W = 320;
	private static final int PANEL_H = 126;
	private static final int PAD = 12;

	public record AffectCounts(int currentWorld, int otherWorlds) {
		public int total() {
			return currentWorld + otherWorlds;
		}
	}

	private final Screen parent;
	private final LabelPreset preset;
	private final AffectCounts counts;
	private final List<LabelPreset> replacements;
	private final Consumer<LabelPreset> onConfirm;
	private final Runnable onCancel;
	private LabelPreset selectedReplacement;
	private int panelX;
	private int panelY;
	private int panelW;
	private int panelH;

	public PresetDeleteConfirmScreen(
		Screen parent,
		LabelPreset preset,
		AffectCounts counts,
		List<LabelPreset> replacements,
		Consumer<LabelPreset> onConfirm,
		Runnable onCancel
	) {
		super(Component.literal("Delete Preset?"));
		this.parent = parent;
		this.preset = preset;
		this.counts = counts != null ? counts : new AffectCounts(0, 0);
		this.replacements = replacements != null ? replacements : List.of();
		this.selectedReplacement = this.replacements.isEmpty() ? null : this.replacements.get(0);
		this.onConfirm = onConfirm;
		this.onCancel = onCancel;
	}

	@Override
	protected void init() {
		this.clearWidgets();
		layoutPanel();

		int dropdownY = panelY + 70;
		int dropdownW = panelW - PAD * 2;
		UiDropdown<LabelPreset> replacement = new UiDropdown<>(
			panelX + PAD, dropdownY, dropdownW, 18,
			replacements,
			selectedReplacement,
			LabelPresetStore::displayName,
			p -> selectedReplacement = p
		);
		replacement.active = !replacements.isEmpty();
		addRenderableWidget(replacement);

		int btnY = panelY + panelH - 25;
		int cancelW = 70;
		int deleteW = 104;
		int gap = 7;
		int cancelX = panelX + panelW - PAD - cancelW;
		int deleteX = cancelX - gap - deleteW;
		UiButton delete = new UiButton(deleteX, btnY, deleteW, 18, Component.literal("Remap & Delete"), () -> resolve(true), false, UiButton.Style.DANGER);
		delete.active = selectedReplacement != null;
		addRenderableWidget(delete);
		addRenderableWidget(new UiButton(cancelX, btnY, cancelW, 18, Component.literal("Cancel"), () -> resolve(false)));
	}

	private void layoutPanel() {
		panelW = Math.min(PANEL_W, Math.max(256, this.width - 32));
		panelH = PANEL_H;
		panelX = (this.width - panelW) / 2;
		panelY = (this.height - panelH) / 2;
	}

	private void resolve(boolean confirmed) {
		if (confirmed && onConfirm != null) {
			onConfirm.accept(selectedReplacement);
		} else if (!confirmed && onCancel != null) {
			onCancel.run();
		} else if (this.minecraft != null) {
			ScreenPopupHost.closeTo(parent);
		}
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE && UiDropdown.isAnyMenuOpen()) {
			UiDropdown.closeAnyMenu();
			return true;
		}
		if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE) {
			resolve(false);
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (UiDropdown.handleGlobalClick(event, doubleClick)) {
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(
		double mouseX,
		double mouseY,
		//? if >=1.20.2
		double deltaX,
		double deltaY
	) {
		//? if <1.20.2
		//double deltaX = 0.0;
		if (UiDropdown.handleGlobalScroll(mouseX, mouseY, deltaY)) {
			return true;
		}
		//? if >=1.20.2 {
		return super.mouseScrolled(mouseX, mouseY, deltaX, deltaY);
		//?} else {
		/*return super.mouseScrolled(mouseX, mouseY, deltaY);
		*///?}
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        var pointer = UiDropdownPointer.capture(mouseX, mouseY);
        mouseX = pointer.backgroundX(); mouseY = pointer.backgroundY();
		layoutPanel();
		if (!ScreenPopupHost.isRenderingHostedPopup()) {
			g.fill(0, 0, this.width, this.height, 0x78000000);
		}
		g.fill(panelX - 3, panelY - 3, panelX + panelW + 3, panelY + panelH + 3,
			ScreenPopupHost.isRenderingHostedPopup() ? UiTheme.popupPanelShadow() : 0x24000000);
		g.fill(panelX, panelY, panelX + panelW, panelY + panelH,
			ScreenPopupHost.isRenderingHostedPopup() ? UiTheme.popupPanelBg() : 0xC0101010);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, panelX, panelY, panelW, panelH, 0x38FFFFFF);
		g.fill(panelX, panelY, panelX + 2, panelY + panelH, 0xA0FF6B6B);

		String pname = preset != null && preset.name != null ? preset.name : "(unknown)";
		int contentX = panelX + PAD;
		int y = panelY + 11;
		g.drawString(this.font, Component.literal("Delete preset"), contentX, y, UiTheme.textSubtle(), false);
		y += 14;
		g.drawString(this.font, Component.literal("Delete ").append(Component.literal(pname).withStyle(ChatFormatting.YELLOW)).append("?"), contentX, y, UiTheme.text(), false);

		y += 14;
		g.drawString(this.font, Component.literal(formatCount(counts.currentWorld()) + " in this world use this preset."), contentX, y, UiTheme.textMuted(), false);
		y += 12;
		g.drawString(this.font, Component.literal(formatCount(counts.otherWorlds()) + " in other saves use this preset."), contentX, y, UiTheme.textMuted(), false);
		y += 12;
		g.drawString(this.font, Component.literal("Remap them to:"), contentX, y, UiTheme.textSubtle(), false);

		super.render(g, mouseX, mouseY, delta);
		UiDropdown.renderGlobalMenu(g, pointer.x(), pointer.y());
	}

	@Override
	public boolean isPauseScreen() {
		return true;
	}

	private static String formatCount(int count) {
		return count + " waypoint" + (count == 1 ? "" : "s");
	}
}
