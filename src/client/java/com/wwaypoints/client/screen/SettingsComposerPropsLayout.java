package com.wwaypoints.client.screen;

import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

final class SettingsComposerPropsLayout {
	private SettingsComposerPropsLayout() {
	}

	static int addControlRow(
		int y,
		int rowH,
		int rowGap,
		String label,
		String description,
		AbstractWidget control,
		int panelX,
		int panelW,
        boolean nativeLayout,
        Font font,
		RowTextSink rowTextSink,
		Consumer<AbstractWidget> addWidget,
		Consumer<AbstractWidget> registerScrollWidget
	) {
		int x = panelX + 8;
		int w = Math.max(1, panelW - 16);
		boolean wideControl = control instanceof EditBox;
		int labelW = wideControl ? w : Math.min(110, Math.round(w * 0.5F));
		int gap = 8;
		int controlX = x + labelW + gap;
		int controlW = Math.max(40, w - labelW - gap);
		boolean numericSlider = control instanceof RangedFloatSlider
			|| control instanceof PercentSlider
			|| control instanceof RangedIntSlider
			|| control instanceof UiRangeSlider;
		boolean squareToggle = control instanceof ComposerSquareToggle;
		boolean squareButton = control instanceof UiTextureButton textureButton && textureButton.prefersSquareControl();
		if (numericSlider) {
			labelW = w;
			controlX = x + 4;
			controlW = Math.max(60, w - 8);
		} else if (squareToggle) {
			controlW = 14;
			controlX = x + w - controlW - 8;
			labelW = Math.max(40, controlX - x - gap);
		} else if (squareButton) {
			controlW = rowH;
			controlX = x + w - controlW - 8;
			labelW = Math.max(40, controlX - x - gap);
		}
        if (SettingsRowReverts.supports(control)) labelW = Math.max(1, labelW - SettingsRowReverts.LABEL_SPACE);
		rowTextSink.add(y, label, description, x, labelW, rowH);
		int sliderH = Math.max(rowH, nativeLayout ? 30 : 20);
		if (wideControl) {
			controlX = x;
			controlW = w;
		}
		int controlY = wideControl ? y + rowH : numericSlider ? y + rowH - (nativeLayout ? 0 : 3) : (squareToggle || squareButton ? y + Math.max(0, (rowH - controlW) / 2) : y);
		control.setX(controlX);
		control.setY(controlY);
		control.setWidth(controlW);
		CompatWidget.setHeight(control, numericSlider ? sliderH : (squareToggle || squareButton ? controlW : rowH));
		prepareCompactEditBox(control);
		addWidget.accept(control);
		registerScrollWidget.accept(control);
        if (SettingsRowReverts.supports(control)) {
            SettingsRevertButton revert = SettingsRowReverts.besideLabel(control, (DefaultSetting) control, label,
                x, y + SettingsComposerPropertiesRenderer.labelOffset(font, rowH),
                font.width(SettingsComposerPropertiesRenderer.fitLabel(font, label, labelW)));
            addWidget.accept(revert);
            registerScrollWidget.accept(revert);
        }
		if (wideControl) return y + rowH * 2 + rowGap;
		if (numericSlider) {
			return y + rowH + sliderH + (nativeLayout ? 2 : rowGap + 1);
		}
		return y + rowH + (squareToggle ? Math.max(2, rowGap / 2) : rowGap);
	}

	static void prepareCompactEditBox(AbstractWidget control) {
		if (control instanceof OffsetEditBox box && box.compactChrome) {
			control.setX(control.getX() + 2);
			control.setWidth(Math.max(20, control.getWidth() - 4));
		}
	}

	static int addSectionHeader(
		int y,
		int panelX,
		int panelW,
		Consumer<AbstractWidget> addWidget,
		Consumer<AbstractWidget> registerScrollWidget
	) {
		int x = panelX + 8;
		int w = Math.max(1, panelW - 16);
		int h = 9;
		AbstractWidget divider = new com.wwaypoints.client.compat.CompatAbstractWidget(x, y, w, h, Component.empty()) {
			public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
				int yy = this.getY() + this.getHeight() / 2;
				g.fill(this.getX(), yy, this.getX() + this.getWidth(), yy + 1, 0x30FFFFFF);
			}

			protected void updateWidgetNarration(NarrationElementOutput out) {
			}
		};
		divider.active = false;
		addWidget.accept(divider);
		registerScrollWidget.accept(divider);
		return y + h + 7;
	}

	interface RowTextSink {
		void add(int y, String label, String description, int x, int w, int rowH);
	}
}







