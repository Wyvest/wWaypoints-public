package com.wwaypoints.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

final class WaypointRangedFloatSlider extends com.wwaypoints.client.compat.CompatSliderButton {
	private final Supplier<Float> getter;
	private final Consumer<Float> setter;
	private final float min;
	private final float max;
	private final float step;
	private final Function<Float, Component> label;
	private final boolean allowTypedOutsideRange;
	private final double defaultValue01;
	private final float defaultValue;
	private double animValue;
	private boolean embeddedRow;
	private boolean inlineEditing;
	private final UiSliderInlinePointer inlinePointer = new UiSliderInlinePointer();
	private String inlineText = "";
	private int inlineCaret;
	private boolean inlineSelectionAll;

	WaypointRangedFloatSlider(
		int x,
		int y,
		int width,
		int height,
		Supplier<Float> getter,
		Consumer<Float> setter,
		float min,
		float max,
		float step,
		Function<Float, Component> label,
		float defaultValue
	) {
		this(x, y, width, height, getter, setter, min, max, step, label, defaultValue, false);
	}

	WaypointRangedFloatSlider(
		int x,
		int y,
		int width,
		int height,
		Supplier<Float> getter,
		Consumer<Float> setter,
		float min,
		float max,
		float step,
		Function<Float, Component> label,
		float defaultValue,
		boolean allowTypedOutsideRange
	) {
		super(x, y, width, height, Component.empty(), 0.0);
		this.getter = getter;
		this.setter = setter;
		this.min = min;
		this.max = max;
		this.step = step <= 0 ? 0.5f : step;
		this.label = label;
		this.allowTypedOutsideRange = allowTypedOutsideRange;
		this.defaultValue = defaultValue;

		float initial = clampOrMin(getter.get());
		this.value = (initial - this.min) / (this.max - this.min);
		this.animValue = this.value;
		this.defaultValue01 = Float.isFinite(defaultValue)
			? ((clampOrMin(defaultValue) - this.min) / Math.max(0.0001f, this.max - this.min))
			: Double.NaN;
		updateMessage();
	}

	void setEmbeddedRow(boolean embeddedRow) {
		this.embeddedRow = embeddedRow;
	}

	boolean isEmbeddedRow() {
		return embeddedRow;
	}

	void refresh() {
		float got = getter.get();
		float clamped = clampOrMin(got);
		this.value = (clamped - this.min) / (this.max - this.min);
		this.animValue = this.value;
		updateMessage();
	}

	@Override
	protected void updateMessage() {
		if (allowTypedOutsideRange) {
			float got = getter != null ? getter.get() : Float.NaN;
			float knob = clampOrMin(got);
			this.value = (knob - this.min) / (this.max - this.min);
			this.setMessage(label.apply(got));
			return;
		}
		this.setMessage(label.apply(getRounded()));
	}

	@Override
	protected void applyValue() {
		setter.accept(getRounded());
		updateMessage();
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (inlinePointer.mouseClicked(this, event, inlineEditing, this::commitInlineEdit)) {
			return true;
		}
		if (event != null && active && visible && event.button() == 0 && isSliderInlineHotspot(event.x(), event.y()) && !UiInputUtil.isShiftDown()) {
			if (doubleClick) {
				float got = getter != null ? getter.get() : Float.NaN;
				beginInlineEdit(Float.isFinite(got) ? inlineSliderText(got) : "");
			}
			return true;
		}
		if (event != null && active && visible && event.button() == 1 && isMouseOver(event.x(), event.y())) {
			openNumericInput();
			return true;
		}
		if (event != null && active && visible && event.button() == 0 && isMouseOver(event.x(), event.y()) && Double.isFinite(defaultValue01) && UiInputUtil.isShiftDown()) {
			this.value = defaultValue01;
			applyValue();
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	private void openNumericInput() {
		openNumericInput(Runnable::run);
	}

	/**
	 * The right-click "Set Value" prompt. {@code applyRunner} runs the typed value's apply step,
	 * so a caller such as the OneClient editor can wrap it in its own edit bookkeeping.
	 */
	void openNumericInput(Consumer<Runnable> applyRunner) {
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft == null) {
			return;
		}
		Screen parent = com.wwaypoints.client.compat.ClientScreenCompat.screen(minecraft);
		float got = getter != null ? getter.get() : Float.NaN;
		String initial = Float.isFinite(got) ? String.format(Locale.ROOT, "%.3f", got) : "";
		String defaultText = Float.isFinite(defaultValue) ? String.format(Locale.ROOT, "%.3f", defaultValue) : "";
		minecraft.setScreen(new NumericInputScreen(
			parent,
			Component.literal("Set Value"),
			Component.literal("Value"),
			initial,
			defaultText,
			false,
			NumericInputScreen.floatFilter(),
			allowTypedOutsideRange ? null : this::validateRange,
			text -> {
				String[] error = new String[1];
				applyRunner.accept(() -> error[0] = applyTypedValue(text));
				return error[0];
			}
		));
	}

	private String validateRange(String text) {
		try {
			float value = Float.parseFloat(text);
			if (!Float.isFinite(value)) {
				return "Invalid number.";
			}
			return value < min || value > max ? "Value outside allowed range." : null;
		} catch (NumberFormatException ignored) {
			return "Invalid number.";
		}
	}

	private String applyTypedValue(String text) {
		try {
			float raw = Float.parseFloat(text);
			if (!Float.isFinite(raw)) {
				return "Invalid number.";
			}
			float next = allowTypedOutsideRange ? raw : clampOrMin(Math.round(raw / step) * step);
			setter.accept(next);
			refresh();
			return null;
		} catch (NumberFormatException ignored) {
			return "Invalid number.";
		}
	}

	@Override
	public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
		if (inlinePointer.blocksDrag() || inlineEditing) return true;
		if (event != null && active && visible && event.button() == 0 && Double.isFinite(defaultValue01) && UiInputUtil.isShiftDown()) {
			this.value = defaultValue01;
			applyValue();
			return true;
		}
		return super.mouseDragged(event, dragX, dragY);
	}

	@Override
	public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
		if (!inlineEditing) {
			updateMessage();
		}
		double speed = isHovered ? 0.55 : 0.30;
		animValue = Mth.lerp(speed, animValue, value);
		if (inlineEditing) {
			animValue = value;
			renderUiSliderInlineEdit(
				guiGraphics, getX(), getY(), getWidth(), getHeight(),
				inlineText, inlineCaret, inlineSelectionAll, active, value, defaultValue01
			);
		} else if (embeddedRow) {
			renderUiSliderContents(
				guiGraphics, getX(), getY(), getWidth(), getHeight(),
				animValue, defaultValue01, getMessage(), active, isHovered
			);
		} else {
			renderUiSlider(
				guiGraphics, getX(), getY(), getWidth(), getHeight(),
				animValue, defaultValue01, getMessage(), active, isHovered
			);
		}
	}

	private boolean isSliderInlineHotspot(double mouseX, double mouseY) {
		return mouseX >= getX()
			&& mouseX <= getX() + getWidth()
			&& mouseY >= getY()
			&& mouseY <= getY() + Math.max(10, getHeight() - 10);
	}

	private String inlineSliderText(float value) {
		return step >= 1.0f
			? String.format(Locale.ROOT, "%.0f", value)
			: String.format(Locale.ROOT, "%.2f", value);
	}

	private void beginInlineEdit(String text) {
		inlineEditing = true;
		inlineText = text != null ? text : "";
		inlineCaret = inlineText.length();
		inlineSelectionAll = true;
		Minecraft minecraft = Minecraft.getInstance();
		if (minecraft != null && com.wwaypoints.client.compat.ClientScreenCompat.screen(minecraft) != null) {
			com.wwaypoints.client.compat.ClientScreenCompat.screen(minecraft).setFocused(this);
		}
		setFocused(true);
	}

	private boolean commitInlineEdit() {
		try {
			float raw = Float.parseFloat(inlineText.trim());
			if (Float.isFinite(raw)) {
				float next = allowTypedOutsideRange ? raw : Mth.clamp(raw, min, max);
				if (step > 0.0f) {
					next = Math.round(next / step) * step;
				}
				if (!allowTypedOutsideRange) {
					next = Mth.clamp(next, min, max);
				}
				if (setter != null) {
					setter.accept(next);
				}
				refresh();
			}
		} catch (NumberFormatException ignored) {
		}
		inlineEditing = false;
		inlineSelectionAll = false;
		setFocused(false);
		return true;
	}

	@Override
	public void setFocused(boolean focused) {
		if (!focused && inlineEditing) {
			commitInlineEdit();
		} else {
			super.setFocused(focused);
		}
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (!inlineEditing || event == null) {
			return super.keyPressed(event);
		}
		int key = event.key();
		if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
			return commitInlineEdit();
		}
		if (key == GLFW.GLFW_KEY_ESCAPE) {
			inlineEditing = false;
			inlineSelectionAll = false;
			setFocused(false);
			return true;
		}
		if (UiInputUtil.isCtrlDown() && key == GLFW.GLFW_KEY_A) {
			inlineCaret = inlineText.length();
			inlineSelectionAll = true;
			return true;
		}
		if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_HOME || key == GLFW.GLFW_KEY_END) {
			inlineSelectionAll = false;
			inlineCaret = moveInlineCaret(inlineText, inlineCaret, key);
			return true;
		}
		if (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN) {
			adjustInlineValue(key);
			return true;
		}
		if (key == GLFW.GLFW_KEY_BACKSPACE) {
			deleteInlineCharacter(true);
			return true;
		}
		if (key == GLFW.GLFW_KEY_DELETE) {
			deleteInlineCharacter(false);
			return true;
		}
		String text = inlineNumberKeyText(key, true, allowTypedOutsideRange || min < 0.0f);
		if (text != null) {
			insertInlineText(text);
		}
		return true;
	}

	private void adjustInlineValue(int key) {
		try {
			float current = inlineText.isBlank()
				? (getter != null ? getter.get() : defaultValue)
				: Float.parseFloat(inlineText.trim());
			float delta = step > 0.0f ? step : 0.1f;
			current += key == GLFW.GLFW_KEY_UP ? delta : -delta;
			current = allowTypedOutsideRange ? current : Mth.clamp(current, min, max);
			inlineText = inlineSliderText(current);
			inlineCaret = inlineText.length();
			inlineSelectionAll = true;
		} catch (NumberFormatException ignored) {
		}
	}

	private void deleteInlineCharacter(boolean backwards) {
		if (inlineSelectionAll) {
			inlineText = "";
			inlineCaret = 0;
			inlineSelectionAll = false;
		} else if (backwards && inlineCaret > 0 && !inlineText.isEmpty()) {
			inlineText = inlineText.substring(0, inlineCaret - 1) + inlineText.substring(inlineCaret);
			inlineCaret--;
		} else if (!backwards && inlineCaret < inlineText.length()) {
			inlineText = inlineText.substring(0, inlineCaret) + inlineText.substring(inlineCaret + 1);
		}
	}

	private void insertInlineText(String text) {
		if (inlineSelectionAll) {
			inlineText = "";
			inlineCaret = 0;
			inlineSelectionAll = false;
		}
		inlineText = inlineCaret < inlineText.length()
			? inlineText.substring(0, inlineCaret) + text + inlineText.substring(inlineCaret)
			: inlineText + text;
		inlineCaret += text.length();
	}

	private float getRounded() {
		float raw = min + (float) value * (max - min);
		return clampOrMin(Math.round(raw / step) * step);
	}

	private float clampOrMin(Float value) {
		float candidate = value != null ? value : min;
		return Mth.clamp(candidate, min, max);
	}

	private static void renderUiSlider(
		GuiGraphics guiGraphics,
		int x,
		int y,
		int width,
		int height,
		double value,
		double defaultValue01,
		Component message,
		boolean active,
		boolean hovered
	) {
		UiStyle.drawRowBackground(guiGraphics, x, y, width, height, hovered, false, active);
		renderUiSliderContents(guiGraphics, x, y, width, height, value, defaultValue01, message, active, hovered);
	}

	private static void renderUiSliderContents(
		GuiGraphics guiGraphics,
		int x,
		int y,
		int width,
		int height,
		double value,
		double defaultValue01,
		Component message,
		boolean active,
		boolean hovered
	) {
		int padding = 10;
		int trackHeight = 3;
		int trackStart = x + padding;
		int trackEnd = x + width - padding;
		int trackY = UiSliderLayout.trackY(y, height);
		guiGraphics.fill(trackStart, trackY, trackEnd, trackY + trackHeight, active ? 0x30FFFFFF : 0x14FFFFFF);

		int knobWidth = 6;
		int knobHeight = 7;
		int knobHalf = knobWidth / 2;
		int centerMin = trackStart + knobHalf;
		int centerMax = trackEnd - knobHalf;
		int centerX = (int) Math.round(Mth.lerp(Mth.clamp(value, 0.0, 1.0), centerMin, Math.max(centerMin, centerMax)));

		if (Double.isFinite(defaultValue01)) {
			int notchX = (int) Math.round(Mth.lerp(Mth.clamp(defaultValue01, 0.0, 1.0), centerMin, Math.max(centerMin, centerMax)));
			guiGraphics.fill(notchX, trackY - 1, notchX + 1, trackY + trackHeight + 1, active ? 0x80FFFFFF : 0x40FFFFFF);
		}

		int knobX = centerX - knobHalf;
		int knobY = trackY - 2;
		int fillX = knobX + knobWidth / 2;
		if (fillX > trackStart) {
			guiGraphics.fill(trackStart, trackY, Math.min(fillX, trackEnd), trackY + trackHeight, active ? UiTheme.accent() : 0x204C9AFF);
		}

		int knobColor = !active ? 0x40FFFFFF : hovered ? 0xFF69B0FF : UiTheme.accent();
		guiGraphics.fill(knobX, knobY, knobX + knobWidth, knobY + knobHeight, knobColor);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, knobX, knobY, knobWidth, knobHeight, active ? 0x60FFFFFF : 0x20FFFFFF);

		if (message != null) {
			var font = Minecraft.getInstance().font;
			guiGraphics.drawCenteredString(font, message, x + width / 2, UiSliderLayout.textY(y, height, font.lineHeight), active ? UiTheme.text() : 0xFF6C7A8B);
		}
	}

	private static void renderUiSliderInlineEdit(
		GuiGraphics guiGraphics,
		int x,
		int y,
		int width,
		int height,
		String value,
		int caret,
		boolean selectionAll,
		boolean active,
		double sliderValue,
		double defaultValue01
	) {
		renderUiSliderContents(guiGraphics, x, y, width, height, sliderValue, defaultValue01, null, false, false);
		var font = Minecraft.getInstance().font;
		String raw = value != null ? value : "";
		int boxWidth = Mth.clamp(font.width(raw) + 12, 38, Math.max(38, width - 32));
		int boxHeight = UiSliderLayout.valueBoxHeight(height);
		int boxX = x + Math.max(0, (width - boxWidth) / 2);
		int boxY = y;
		guiGraphics.fill(boxX, boxY, boxX + boxWidth, boxY + boxHeight, active ? 0xB0101010 : 0x70101010);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(guiGraphics, boxX, boxY, boxWidth, boxHeight, active ? 0xCC69B0FF : 0x60708090);
		int textX = boxX + Math.max(3, (boxWidth - font.width(raw)) / 2);
		int textY = boxY + Math.max(0, (boxHeight - font.lineHeight) / 2);
		if (selectionAll && !raw.isEmpty()) {
			int selectionWidth = Math.min(boxWidth - 10, font.width(raw));
			guiGraphics.fill(textX - 1, textY - 1, textX + selectionWidth + 1, textY + font.lineHeight, 0x904C8FD8);
		}
		guiGraphics.drawString(font, Component.literal(raw), textX, textY, active ? 0xFFFFFFFF : 0xFFB8C4D0, false);
		if ((System.currentTimeMillis() / 450L) % 2L == 0L && !selectionAll) {
			int clampedCaret = Mth.clamp(caret, 0, raw.length());
			int caretX = textX + font.width(raw.substring(0, clampedCaret));
			if (clampedCaret < raw.length()) {
				guiGraphics.fill(caretX, textY - 1, caretX + 1, textY + font.lineHeight, 0xFFFFFFFF);
			} else {
				guiGraphics.fill(caretX, textY + font.lineHeight, caretX + Math.max(4, font.width("_")), textY + font.lineHeight + 1, 0xFFFFFFFF);
			}
		}
	}

	private static int moveInlineCaret(String value, int caret, int key) {
		int length = value != null ? value.length() : 0;
		if (key == GLFW.GLFW_KEY_HOME) return 0;
		if (key == GLFW.GLFW_KEY_END) return length;
		if (key == GLFW.GLFW_KEY_LEFT) return Math.max(0, caret - 1);
		if (key == GLFW.GLFW_KEY_RIGHT) return Math.min(length, caret + 1);
		return Mth.clamp(caret, 0, length);
	}

	private static String inlineNumberKeyText(int key, boolean allowDecimal, boolean allowMinus) {
		String text = com.wwaypoints.client.compat.NumericKeyInput.text(key);
		if (!allowDecimal && ".".equals(text) || !allowMinus && "-".equals(text)) return null;
		return text;
	}

}
