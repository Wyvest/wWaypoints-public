package com.wwaypoints.client.screen;

import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** A whole-row hit target with the same fill-box indicator as the label editor. */
final class BlockPropertiesToggle extends com.wwaypoints.client.compat.CompatAbstractWidget implements DefaultSetting {
	private static final net.minecraft.resources.Identifier LOCK_ICON =
		com.wwaypoints.client.compat.CompatId.of("wwaypoints", "textures/gui/icons/lock.png");
	private final BooleanSupplier getter;
	private boolean locked;
	private BooleanSupplier defaultValue;
	private SettingsRevertButton reset;
	private final UiFillBox indicator;
	private final Runnable action;

	BlockPropertiesToggle(int x, int y, String label, BooleanSupplier getter, Runnable action) {
		super(x, y, 14, 14, Component.literal(label));
		this.action = action;
		this.getter = getter;
		indicator = new UiFillBox(x, y, 14, 14, getter, ignored -> action.run());
	}

	BlockPropertiesToggle withDefault(BooleanSupplier value) {
		defaultValue = value;
		return this;
	}
	void setResetButton(SettingsRevertButton button) { reset = button; }
	void setLocked(boolean locked) { this.locked = locked; }
	boolean isLocked() { return locked; }
	private int lockX() { return getX() + getWidth() - 46; }
	private int lockY() { return getY() + (getHeight() - 16) / 2; }
	boolean isLockHovered(double mouseX, double mouseY) {
		return visible && locked && mouseX >= lockX() && mouseX < lockX() + 16
			&& mouseY >= lockY() && mouseY < lockY() + 16;
	}
	void renderLockTooltip(GuiGraphics graphics, net.minecraft.client.gui.Font font,
		int hoverX, int hoverY, int screenMouseX, int screenMouseY) {
		if (isLockHovered(hoverX, hoverY)) {
			com.wwaypoints.client.compat.GuiCompat.tooltip(graphics, font,
				java.util.List.of(Component.literal("Block Display must stay on for the Block Only preset.")),
				screenMouseX, screenMouseY);
		}
	}
	@Override public boolean hasDefault() { return defaultValue != null; }
	@Override public boolean differsFromDefault() {
		return hasDefault() && getter.getAsBoolean() != defaultValue.getAsBoolean();
	}
	@Override public void revertToDefault() { if (differsFromDefault()) action.run(); }
	@Override public boolean isMouseOver(double x, double y) {
		return (reset == null || !reset.isMouseOver(x, y)) && super.isMouseOver(x, y);
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (event != null && event.button() == 0 && active && visible && isMouseOver(event.x(), event.y())) {
			action.run();
			return true;
		}
		return false;
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (event != null && active && visible && isFocused()
			&& (event.key() == GLFW.GLFW_KEY_SPACE || event.key() == GLFW.GLFW_KEY_ENTER || event.key() == GLFW.GLFW_KEY_KP_ENTER)) {
			action.run();
			return true;
		}
		return false;
	}

	@Override
	public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		indicator.setX(getX() + getWidth() - 24);
		indicator.setY(getY() + (getHeight() - 14) / 2);
		indicator.active = active;
		com.wwaypoints.client.compat.GuiCompat.render(indicator, graphics, mouseX, mouseY, delta);
		if (locked) {
			com.wwaypoints.client.compat.GuiCompat.blit(graphics, LOCK_ICON,
				lockX(), lockY(),
				0F, 0F, 16, 16, 16, 16, UiTheme.textSubtle());
		}
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput out) {
		defaultButtonNarrationText(out);
	}
}
