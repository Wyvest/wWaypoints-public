package com.wwaypoints.client.screen;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

@Environment(EnvType.CLIENT)
final class RangedFloatSlider extends com.wwaypoints.client.compat.CompatSliderButton implements DefaultSetting, UiInlineNumberInput, NativeInlineEdit {
   private final Supplier<Float> getter;
   final Consumer<Float> setter;
   final float min;
   final float max;
   final float step;
   private final Function<Float, Component> label;
   final boolean allowTypedOutsideRange;
   private double animValue;
   private final double defaultValue01;
   private boolean defaultState;
   private final float defaultValue;
   private Runnable onPressStart;
   private Runnable onRelease;
   private boolean inlineEditing;
   private final UiSliderInlinePointer inlinePointer = new UiSliderInlinePointer();
   private String inlineText = "";
   private int inlineCaret;
   private boolean inlineSelectionAll;

   public RangedFloatSlider withLifecycle(Runnable onPressStart, Runnable onRelease) {
      this.onPressStart = onPressStart;
      this.onRelease = onRelease;
      return this;
   }

   RangedFloatSlider(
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

   RangedFloatSlider(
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
      this.step = step;
      this.label = label;
      this.allowTypedOutsideRange = allowTypedOutsideRange;
      this.defaultValue = defaultValue;
      this.defaultValue01 = Float.isFinite(defaultValue) ? (Mth.clamp(defaultValue, min, max) - min) / Math.max(1.0E-4F, max - min) : Double.NaN;
      this.updateMessage();
      this.animValue = this.value;
   }

   public boolean differsFromDefault() { return getter != null && Float.compare(getter.get(), defaultValue) != 0; }

   public void revertToDefault() {
      if (setter != null) setter.accept(defaultValue);
      updateMessage();
   }

   protected void updateMessage() {
      float got = this.getter != null ? this.getter.get() : Float.NaN;
      this.defaultState = !Float.isFinite(got);
      if (this.defaultState) {
         if (Double.isFinite(this.defaultValue01)) {
            this.value = this.defaultValue01;
         }

         this.setMessage(this.label.apply(Float.NaN));
      } else {
         float knob = Mth.clamp(got, this.min, this.max);
         if (!Float.isFinite(knob)) {
            knob = (this.min + this.max) / 2.0F;
         }

         float denom = Math.max(1.0E-4F, this.max - this.min);
         this.value = (knob - this.min) / denom;
         this.setMessage(this.label.apply(got));
      }
   }

   protected void applyValue() {
      this.defaultState = false;
      float raw = (float)(this.min + (this.max - this.min) * this.value);
      float stepped = this.step <= 0.0F ? raw : Math.round(raw / this.step) * this.step;
      float clamped = Mth.clamp(stepped, this.min, this.max);
      float denom = Math.max(1.0E-4F, this.max - this.min);
      this.value = (clamped - this.min) / denom;
      this.setter.accept(clamped);
      this.updateMessage();
   }

   public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
      if (!this.inlineEditing) {
         this.updateMessage();
      }
      if (this.inlineEditing) {
         this.animValue = this.value;
         UiSliderUtil.renderInlineEdit(
            guiGraphics,
            this.getX(),
            this.getY(),
            this.getWidth(),
            this.getHeight(),
            this.inlineText,
            "",
            this.inlineCaret,
            this.inlineSelectionAll,
            this.active,
            this.value,
            this.defaultValue01
         );
      } else {
         double speed = this.isHovered ? 0.55 : 0.3;
         this.animValue = Mth.lerp(speed, this.animValue, this.value);
         UiSliderUtil.renderSlider(
            guiGraphics,
            mouseX,
            mouseY,
            this.getX(),
            this.getY(),
            this.getWidth(),
            this.getHeight(),
            this.animValue,
            this.defaultValue01,
            this.getMessage(),
            this.active,
            this.isHovered
         );
      }
   }

   public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
      if (inlinePointer.mouseClicked(this, event, inlineEditing, this::commitInlineEdit)) {
         return true;
      }
      if (event != null && this.active && this.visible && event.button() == 0 && UiSliderUtil.sliderInlineHotspot(this, event.x(), event.y()) && !UiInputUtil.isShiftDown()) {
         if (doubleClick) {
            float got = this.getter != null ? this.getter.get() : Float.NaN;
            this.beginInlineEdit(Float.isFinite(got) ? String.format(Locale.ROOT, "%.2f", got) : "");
         }
         return true;
      }
      if (event != null
         && this.active
         && this.visible
         && event.button() == 0
         && this.isMouseOver(event.x(), event.y())
         && Double.isFinite(this.defaultValue01)
         && UiInputUtil.isShiftDown()) {
         SettingsComposerChangeCoordinator.beginUndoTransactionForActiveScreen();
         this.value = this.defaultValue01;
         this.applyValue();
         this.updateMessage();
         SettingsComposerChangeCoordinator.endUndoTransactionForActiveScreen();
         return true;
      } else {
         if (event != null && this.active && this.visible && event.button() == 0 && this.isMouseOver(event.x(), event.y())) {
            SettingsComposerChangeCoordinator.beginUndoTransactionForActiveScreen();
            if (this.onPressStart != null) {
               this.onPressStart.run();
            }
         }
         return super.mouseClicked(event, doubleClick);
      }
   }

   public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
      boolean res = super.mouseReleased(event);
      if (event != null && event.button() == 0 && this.onRelease != null) {
         this.onRelease.run();
      }
      if (event != null && event.button() == 0) {
         SettingsComposerChangeCoordinator.endUndoTransactionForActiveScreen();
      }
      return res;
   }

   private void beginInlineEdit(String text) {
      this.inlineEditing = true;
      this.inlineText = text != null ? text : "";
      this.inlineCaret = this.inlineText.length();
      this.inlineSelectionAll = true;
      Minecraft mc = Minecraft.getInstance();
      if (mc != null && com.wwaypoints.client.compat.ClientScreenCompat.screen(mc) != null) {
         com.wwaypoints.client.compat.ClientScreenCompat.screen(mc).setFocused(this);
      }
      this.setFocused(true);
   }

   private boolean commitInlineEdit() {
      try {
         float v = Float.parseFloat(this.inlineText.trim());
         if (Float.isFinite(v)) {
            float next = this.allowTypedOutsideRange ? v : Mth.clamp(v, this.min, this.max);
            if (this.step > 0.0F) {
               next = Math.round(next / this.step) * this.step;
            }
            if (!this.allowTypedOutsideRange) {
               next = Mth.clamp(next, this.min, this.max);
            }
            if (this.setter != null) {
               this.setter.accept(next);
            }
            this.updateMessage();
         }
      } catch (NumberFormatException ignored) {
      }
      this.inlineEditing = false;
      this.inlineSelectionAll = false;
      this.setFocused(false);
      return true;
   }

   public void setFocused(boolean focused) {
      if (!focused && this.inlineEditing) {
         this.commitInlineEdit();
      } else {
         super.setFocused(focused);
      }
   }

   @Override
   public boolean isEditingValue() { return inlineEditing; }

   @Override
   public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
      if (this.inlineEditing && event != null) {
         int key = event.key();
         if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            return this.commitInlineEdit();
         }
         if (key == GLFW.GLFW_KEY_ESCAPE) {
            this.inlineEditing = false;
            this.inlineSelectionAll = false;
            this.setFocused(false);
            return true;
         }
         if (UiInputUtil.isCtrlDown() && key == GLFW.GLFW_KEY_A) {
            this.inlineCaret = this.inlineText.length();
            this.inlineSelectionAll = true;
            return true;
         }
         if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_HOME || key == GLFW.GLFW_KEY_END) {
            this.inlineSelectionAll = false;
            this.inlineCaret = UiSliderUtil.inlineEditMoveCaret(this.inlineText, this.inlineCaret, key);
            return true;
         }
         if (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN) {
            try {
               float current = this.inlineText.isBlank() ? (this.getter != null ? this.getter.get() : this.defaultValue) : Float.parseFloat(this.inlineText.trim());
               float delta = this.step > 0.0F ? this.step : 0.05F;
               current += key == GLFW.GLFW_KEY_UP ? delta : -delta;
               if (!this.allowTypedOutsideRange) {
                  current = Mth.clamp(current, this.min, this.max);
               }
               this.inlineText = String.format(Locale.ROOT, "%.2f", current);
               this.inlineCaret = this.inlineText.length();
               this.inlineSelectionAll = true;
            } catch (NumberFormatException ignored) {
            }
            return true;
         }
         if (key == GLFW.GLFW_KEY_BACKSPACE) {
            if (this.inlineSelectionAll) {
               this.inlineText = "";
               this.inlineCaret = 0;
               this.inlineSelectionAll = false;
            } else if (this.inlineCaret > 0 && !this.inlineText.isEmpty()) {
               this.inlineText = this.inlineText.substring(0, this.inlineCaret - 1) + this.inlineText.substring(this.inlineCaret);
               this.inlineCaret--;
            }
            return true;
         }
         if (key == GLFW.GLFW_KEY_DELETE) {
            if (this.inlineSelectionAll) {
               this.inlineText = "";
               this.inlineCaret = 0;
               this.inlineSelectionAll = false;
            } else if (this.inlineCaret < this.inlineText.length()) {
               this.inlineText = this.inlineText.substring(0, this.inlineCaret) + this.inlineText.substring(this.inlineCaret + 1);
            }
            return true;
         }
         String s = UiSliderUtil.inlineNumberKeyText(key, true, this.allowTypedOutsideRange || this.min < 0.0F);
         if (s != null) {
            if (this.inlineSelectionAll) {
               this.inlineText = "";
               this.inlineCaret = 0;
               this.inlineSelectionAll = false;
            }
            if (this.inlineCaret < this.inlineText.length()) {
               this.inlineText = this.inlineText.substring(0, this.inlineCaret) + s + this.inlineText.substring(this.inlineCaret);
            } else {
               this.inlineText += s;
            }
            this.inlineCaret += s.length();
            return true;
         }
         return true;
      }
      return super.keyPressed(event);
   }

   public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
      if (inlinePointer.blocksDrag() || inlineEditing) return true;
      if (event != null
         && this.active
         && this.visible
         && event.button() == 0
         && Double.isFinite(this.defaultValue01)
         && UiInputUtil.isShiftDown()) {
         SettingsComposerChangeCoordinator.beginUndoTransactionForActiveScreen();
         this.value = this.defaultValue01;
         this.applyValue();
         this.updateMessage();
         return true;
      } else {
         return super.mouseDragged(event, dragX, dragY);
      }
   }


	@Override public boolean nativeInlineEditing() { return inlineEditing; }
	@Override public String nativeInlineText() { return inlineText; }
	@Override public int nativeInlineCaret() { return inlineCaret; }
	@Override public boolean nativeInlineSelectAll() { return inlineSelectionAll; }
	@Override public void nativeCommitInline(String text) {
		if (!inlineEditing) return;
		inlineText = text != null ? text : "";
		commitInlineEdit();
	}
	@Override public void nativeCancelInline() {
		inlineEditing = false;
		inlineSelectionAll = false;
		setFocused(false);
	}
}
