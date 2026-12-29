package com.wwaypoints.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

public final class UiRangeSlider extends com.wwaypoints.client.compat.CompatAbstractWidget implements DefaultSetting, UiInlineNumberInput, NativeInlineEdit {
	private enum Handle {
		START,
		END
	}

	private final float min;
	private final float baseMax;
	private final float step;
	private final float exponent;

	private final Supplier<Float> startGetter;
	private final Supplier<Float> endGetter;
	private final BiConsumer<Float, Float> setter;
	private final Supplier<Component> messageSupplier;
	private final Supplier<Float> defaultStartGetter;
	private final Supplier<Float> defaultEndGetter;

	private Runnable onDragStart = () -> {};
	private Runnable onDragEnd = () -> {};
	private Handle draggingHandle;
	/** The top of the track when the drag began. Following the moving value would shift it under a still pointer. */
	private float dragMax;
	private Handle editingHandle;
	private String inlineText = "";
	private int inlineCaret;
	private boolean inlineSelectionAll;
	private double animStartX;
	private double animEndX;
	private boolean animInitialized;

	public UiRangeSlider(
		int x,
		int y,
		int w,
		int h,
		float min,
		float max,
		float step,
		float exponent,
		Supplier<Float> startGetter,
		Supplier<Float> endGetter,
		BiConsumer<Float, Float> setter,
		Supplier<Component> messageSupplier
	) {
		this(x, y, w, h, min, max, step, exponent, startGetter, endGetter, setter, messageSupplier, null, null);
	}

	public UiRangeSlider(
		int x,
		int y,
		int w,
		int h,
		float min,
		float max,
		float step,
		float exponent,
		Supplier<Float> startGetter,
		Supplier<Float> endGetter,
		BiConsumer<Float, Float> setter,
		Supplier<Component> messageSupplier,
		Supplier<Float> defaultStartGetter,
		Supplier<Float> defaultEndGetter
	) {
		super(x, y, w, h, Component.empty());
		this.min = min;
		this.baseMax = Math.max(min + 0.001f, max);
		this.step = Math.max(0.0f, step);
		this.exponent = exponent > 0.0f ? exponent : 1.0f;
		this.startGetter = Objects.requireNonNull(startGetter, "startGetter");
		this.endGetter = Objects.requireNonNull(endGetter, "endGetter");
		this.setter = Objects.requireNonNull(setter, "setter");
		this.messageSupplier = messageSupplier;
		this.defaultStartGetter = defaultStartGetter;
		this.defaultEndGetter = defaultEndGetter;
	}

	/** Lets the owner treat one drag as a single change. */
	UiRangeSlider withLifecycle(Runnable onDragStart, Runnable onDragEnd) {
		this.onDragStart = onDragStart;
		this.onDragEnd = onDragEnd;
		return this;
	}

	private float getStart() {
		Float v = startGetter.get();
		return sanitizeValue(v != null ? v : 0.0f);
	}

	private float getEnd() {
		Float v = endGetter.get();
		return sanitizeValue(v != null ? v : 0.0f);
	}

	private float sanitizeValue(float v) {
		if (!Float.isFinite(v)) {
			return min;
		}
		return Math.max(min, v);
	}

	private float sliderMax() {
		if (draggingHandle != null) return dragMax;
		return Math.max(baseMax, Math.max(getStart(), getEnd()));
	}

	private float clampToSlider(float v) {
		return Mth.clamp(sanitizeValue(v), min, sliderMax());
	}

	private float roundStep(float v) {
		if (step <= 0.0f) {
			return v;
		}
		return Math.round(v / step) * step;
	}

	private float toT(float v) {
		float max = sliderMax();
		float vv = Mth.clamp((v - min) / (max - min), 0.0f, 1.0f);
		if (exponent == 1.0f) {
			return vv;
		}
		return (float) Math.pow(vv, 1.0 / exponent);
	}

	private float fromT(float t) {
		float max = sliderMax();
		float tt = Mth.clamp(t, 0.0f, 1.0f);
		if (exponent != 1.0f) {
			tt = (float) Math.pow(tt, exponent);
		}
		return min + tt * (max - min);
	}

	private int trackX() {
		return getX() + 8;
	}

	private int trackW() {
		return Math.max(1, getWidth() - 16);
	}

	private int handleXForValue(float v) {
		float t = toT(v);
		// Inverted axis: larger values are further left (matches "Start -> End" mental model for fade ranges).
		return trackX() + Math.round((1.0f - t) * trackW());
	}

	private float valueForMouse(double mx) {
		double t = 1.0 - ((mx - trackX()) / Math.max(1.0, trackW()));
		float v = fromT((float) t);
		return roundStep(clampToSlider(v));
	}

	private Handle pickHandle(double mx) {
		int sx = handleXForValue(getStart());
		int ex = handleXForValue(getEnd());
		double ds = Math.abs(mx - sx);
		double de = Math.abs(mx - ex);
		if (ds == de) {
			return mx >= sx ? Handle.START : Handle.END;
		}
		return ds < de ? Handle.START : Handle.END;
	}

	private void applyDrag(double mx, Handle handle) {
		float start = getStart();
		float end = getEnd();
		float next = valueForMouse(mx);

		if (handle == Handle.END) {
			end = Math.min(next, start);
		} else {
			start = Math.max(next, end);
		}
		setter.accept(start, end);
	}

	private void applyTypedValue(Handle handle, float value) {
		float start = getStart();
		float end = getEnd();
		float next = roundStep(sanitizeValue(value));
		if (handle == Handle.START) {
			start = Math.max(next, end);
		} else if (handle == Handle.END) {
			end = Math.min(next, start);
		}
		setter.accept(start, end);
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event != null && editingHandle != null && event.button() == 0 && !isMouseOver(event.x(), event.y())) {
			return commitInlineEdit();
		}
		if (event != null && active && visible && event.button() == 0 && isMouseOver(event.x(), event.y())) {
			Handle boxHandle = handleForValueBox(event.x(), event.y());
			if (boxHandle != null) {
				if (editingHandle != null && editingHandle != boxHandle) {
					commitInlineEdit();
					beginInlineEdit(boxHandle);
				} else if (doubleClick || editingHandle == null) {
					beginInlineEdit(boxHandle);
				}
				return true;
			}
			if (editingHandle != null) {
				return commitInlineEdit();
			}
			draggingHandle = null;
			dragMax = sliderMax();
			draggingHandle = pickHandle(event.x());
			onDragStart.run();
			applyDrag(event.x(), draggingHandle);
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
		if (event != null && event.button() == 0) {
			if (draggingHandle != null) onDragEnd.run();
			draggingHandle = null;
		}
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
		if (editingHandle != null) {
			return true;
		}
		if (event != null && active && visible && draggingHandle != null) {
			applyDrag(event.x(), draggingHandle);
			return true;
		}
		return super.mouseDragged(event, dragX, dragY);
	}

	@Override
	public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
		int y = getY();
		int h = getHeight();

		boolean hovered = isMouseOver(mouseX, mouseY);

		float start = getStart();
		float end = getEnd();
		if (start < end) {
			float tmp = start;
			start = end;
			end = tmp;
		}

		int tx = trackX();
		int tw = trackW();
		int th = 3;
		int ty = UiSliderLayout.trackY(y, h);
		guiGraphics.fill(tx, ty, tx + tw, ty + th, active ? 0x66383838 : 0x30303030);

		int startX = Mth.clamp(handleXForValue(start), tx, tx + tw);
		int endX = Mth.clamp(handleXForValue(end), tx, tx + tw);
		if (!animInitialized) {
			animStartX = startX;
			animEndX = endX;
			animInitialized = true;
		} else {
			double speed = draggingHandle != null ? 0.62 : hovered ? 0.45 : 0.32;
			animStartX = Mth.lerp(speed, animStartX, startX);
			animEndX = Mth.lerp(speed, animEndX, endX);
		}

		int renderStartX = Mth.clamp((int)Math.round(animStartX), tx, tx + tw);
		int renderEndX = Mth.clamp((int)Math.round(animEndX), tx, tx + tw);
		int rangeX0 = Math.min(renderStartX, renderEndX);
		int rangeX1 = Math.max(renderStartX, renderEndX);
		guiGraphics.fill(rangeX0, ty, rangeX1, ty + th, active ? UiTheme.ACCENT : 0x40305078);

		int knobW = 6;
		int knobH = 7;
		int knobY = ty - 2;

		drawKnob(guiGraphics, renderStartX - knobW / 2, knobY, knobW, knobH, active, hovered || draggingHandle == Handle.START);
		drawKnob(guiGraphics, renderEndX - knobW / 2, knobY, knobW, knobH, active, hovered || draggingHandle == Handle.END);

		int textColor = active ? UiTheme.TEXT : UiTheme.TEXT_SUBTLE;
		renderValueBox(guiGraphics, Handle.START, textColor);
		renderArrow(guiGraphics, textColor);
		renderValueBox(guiGraphics, Handle.END, textColor);
	}

	private int valueBoxWidth() {
		return Math.max(1, Math.min(54, (getWidth() - valueBoxGap()) / 2));
	}

	private int valueBoxGap() {
		return Math.min(20, Math.max(0, getWidth() - 2));
	}

	private int valueBoxX(Handle handle) {
		int bw = valueBoxWidth();
		int gap = valueBoxGap();
		int total = bw * 2 + gap;
		int left = getX() + Math.max(0, (getWidth() - total) / 2);
		return handle == Handle.START ? left : left + bw + gap;
	}

	private int valueBoxY() {
		return getY();
	}

	private int valueBoxHeight() {
		return UiSliderLayout.valueBoxHeight(getHeight());
	}

	private String valueText(Handle handle) {
		float v = handle == Handle.START ? getStart() : getEnd();
		return String.format(java.util.Locale.ROOT, "%.1f", v);
	}

	private Handle handleForValueBox(double mx, double my) {
		for (Handle handle : Handle.values()) {
			int bx = valueBoxX(handle);
			int by = valueBoxY();
			int bw = valueBoxWidth();
			int bh = valueBoxHeight();
			if (mx >= bx && mx <= bx + bw && my >= by && my <= by + bh) {
				return handle;
			}
		}
		return null;
	}

	private void renderArrow(GuiGraphics g, int textColor) {
		net.minecraft.client.gui.Font font = net.minecraft.client.Minecraft.getInstance().font;
		String arrow = "\u2192";
		int ax = valueBoxX(Handle.START) + valueBoxWidth() + (valueBoxGap() - font.width(arrow)) / 2;
		int ay = UiSliderLayout.textY(getY(), getHeight(), font.lineHeight);
		g.drawString(font, Component.literal(arrow), ax, ay, active ? textColor : 0xFF6C7A8B, false);
	}

	private void renderValueBox(GuiGraphics g, Handle handle, int textColor) {
		net.minecraft.client.gui.Font font = net.minecraft.client.Minecraft.getInstance().font;
		int bx = valueBoxX(handle);
		int by = valueBoxY();
		int bw = valueBoxWidth();
		int bh = valueBoxHeight();
		boolean editing = editingHandle == handle;
		if (editing) {
			g.fill(bx, by, bx + bw, by + bh, 0xB0101010);
			com.wwaypoints.client.compat.GuiCompat.renderOutline(g, bx, by, bw, bh, 0xCC9FD5FF);
			UiSliderUtil.renderInlineText(g, font, bx, by, bw, bh, inlineText, "", inlineCaret, inlineSelectionAll, 0xFFFFFFFF);
			return;
		}
		g.fill(bx, by, bx + bw, by + bh, active ? 0x24101010 : 0x18101010);
		int textWidth = bw - 6;
		if (textWidth <= 0) return;
		String text = displayText(font, handle, textWidth);
		int tx = bx + (bw - font.width(text)) / 2;
		int ty = UiSliderLayout.textY(getY(), getHeight(), font.lineHeight);
		g.drawString(font, text, tx, ty, active ? 0xFFFFFFFF : textColor, false);
	}

	private String displayText(net.minecraft.client.gui.Font font, Handle handle, int width) {
		String text = valueText(handle);
		if (font.width(text) <= width) return text;
		float value = handle == Handle.START ? getStart() : getEnd();
		String compact = String.format(java.util.Locale.ROOT, "%.2e", value);
		return UiRenderUtil.ellipsize(font, compact, width);
	}

	private void beginInlineEdit(Handle handle) {
		editingHandle = handle;
		inlineText = valueText(handle);
		inlineCaret = inlineText.length();
		inlineSelectionAll = true;
		net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
		if (mc != null && com.wwaypoints.client.compat.ClientScreenCompat.screen(mc) != null) {
			com.wwaypoints.client.compat.ClientScreenCompat.screen(mc).setFocused(this);
		}
		setFocused(true);
	}

	private boolean commitInlineEdit() {
		if (editingHandle != null) {
			try {
				float v = Float.parseFloat(inlineText.trim());
				if (Float.isFinite(v)) {
					applyTypedValue(editingHandle, v);
				}
			} catch (NumberFormatException ignored) {
			}
		}
		editingHandle = null;
		inlineSelectionAll = false;
		setFocused(false);
		return true;
	}

	private boolean cancelInlineEdit() {
		if (editingHandle == null) return false;
		editingHandle = null;
		inlineSelectionAll = false;
		setFocused(false);
		return true;
	}

	@Override
	public void setFocused(boolean focused) {
		if (!focused && editingHandle != null) {
			commitInlineEdit();
		} else {
			super.setFocused(focused);
		}
	}

	@Override
	public boolean isEditingValue() { return editingHandle != null; }

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (editingHandle != null && event != null) {
			int key = event.key();
			if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
				return commitInlineEdit();
			}
			if (key == GLFW.GLFW_KEY_ESCAPE) {
				return cancelInlineEdit();
			}
			if (UiInputUtil.isCtrlDown() && key == GLFW.GLFW_KEY_A) {
				inlineCaret = inlineText.length();
				inlineSelectionAll = true;
				return true;
			}
			if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_HOME || key == GLFW.GLFW_KEY_END) {
				inlineSelectionAll = false;
				int len = inlineText.length();
				inlineCaret = switch (key) {
					case GLFW.GLFW_KEY_HOME -> 0;
					case GLFW.GLFW_KEY_END -> len;
					case GLFW.GLFW_KEY_LEFT -> Math.max(0, inlineCaret - 1);
					default -> Math.min(len, inlineCaret + 1);
				};
				return true;
			}
			if (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN) {
				try {
					float current = inlineText.isBlank() ? (editingHandle == Handle.START ? getStart() : getEnd()) : Float.parseFloat(inlineText.trim());
					float delta = step > 0.0f ? step : 0.1f;
					current += key == GLFW.GLFW_KEY_UP ? delta : -delta;
					inlineText = String.format(java.util.Locale.ROOT, "%.1f", roundStep(sanitizeValue(current)));
					inlineCaret = inlineText.length();
					inlineSelectionAll = true;
				} catch (NumberFormatException ignored) {
				}
				return true;
			}
			if (key == GLFW.GLFW_KEY_BACKSPACE) {
				if (inlineSelectionAll) {
					inlineText = "";
					inlineCaret = 0;
					inlineSelectionAll = false;
				} else if (inlineCaret > 0 && !inlineText.isEmpty()) {
					inlineText = inlineText.substring(0, inlineCaret - 1) + inlineText.substring(inlineCaret);
					inlineCaret--;
				}
				return true;
			}
			if (key == GLFW.GLFW_KEY_DELETE) {
				if (inlineSelectionAll) {
					inlineText = "";
					inlineCaret = 0;
					inlineSelectionAll = false;
				} else if (inlineCaret < inlineText.length()) {
					inlineText = inlineText.substring(0, inlineCaret) + inlineText.substring(inlineCaret + 1);
				}
				return true;
			}
			String s = inlineNumberKeyText(key);
			if (s != null) {
				if (inlineSelectionAll) {
					inlineText = "";
					inlineCaret = 0;
					inlineSelectionAll = false;
				}
				inlineText = inlineText.substring(0, inlineCaret) + s + inlineText.substring(inlineCaret);
				inlineCaret += s.length();
				return true;
			}
			return true;
		}
		return super.keyPressed(event);
	}

	private static String inlineNumberKeyText(int key) {
		return com.wwaypoints.client.compat.NumericKeyInput.text(key);
	}

	private static void drawKnob(GuiGraphics g, int x, int y, int w, int h, boolean active, boolean hot) {
		int bg;
		if (!active) {
			bg = 0x605A626B;
		} else if (hot) {
			bg = 0xFF73BCFF;
		} else {
			bg = UiTheme.ACCENT;
		}
		g.fill(x, y, x + w, y + h, bg);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x, y, w, h, active ? 0xCC9FD5FF : 0x40808080);
	}

	@Override
	protected void updateWidgetNarration(net.minecraft.client.gui.narration.NarrationElementOutput narrationElementOutput) {
	}
    public boolean hasDefault() { return defaultStartGetter != null && defaultEndGetter != null; }
    public boolean differsFromDefault() {
        return hasDefault() && (!Objects.equals(startGetter.get(), defaultStartGetter.get())
            || !Objects.equals(endGetter.get(), defaultEndGetter.get()));
    }
    public void revertToDefault() { setter.accept(defaultStartGetter.get(), defaultEndGetter.get()); }

	@Override public boolean nativeInlineEditing() { return editingHandle != null; }
	@Override public String nativeInlineText() { return inlineText; }
	@Override public int nativeInlineCaret() { return inlineCaret; }
	@Override public boolean nativeInlineSelectAll() { return inlineSelectionAll; }
	@Override public void nativeCommitInline(String text) {
		if (editingHandle == null) return;
		inlineText = text != null ? text : "";
		commitInlineEdit();
	}
	/** Native front ends: true while the start value is typed, false for the end value, null otherwise. */
	public Boolean nativeEditingStart() { return editingHandle == null ? null : editingHandle == Handle.START; }
	public int nativeHandleX(boolean start) { return Mth.clamp(handleXForValue(start ? getStart() : getEnd()), trackX(), trackX() + trackW()); }
	public int[] nativeTrack() { return new int[] { trackX(), UiSliderLayout.trackY(getY(), getHeight()), trackW() }; }
	public int[] nativeValueBox(boolean start) {
		Handle handle = start ? Handle.START : Handle.END;
		return new int[] { valueBoxX(handle), valueBoxY(), valueBoxWidth(), valueBoxHeight() };
	}
	public String nativeValueText(boolean start) { return valueText(start ? Handle.START : Handle.END); }
}
