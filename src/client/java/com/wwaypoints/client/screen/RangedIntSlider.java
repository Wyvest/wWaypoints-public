package com.wwaypoints.client.screen;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;

@Environment(EnvType.CLIENT)
final class RangedIntSlider extends com.wwaypoints.client.compat.CompatSliderButton implements DefaultSetting, UiInlineNumberInput, NativeInlineEdit {
   private final IntSupplier getter;
   final IntConsumer setter;
   final int min;
   final int max;
   final int step;
   private final IntFunction<Component> label;
   private double animValue;
   private final double defaultValue01;
   private final int defaultValue;
   private boolean inlineEditing;
   private final UiSliderInlinePointer inlinePointer = new UiSliderInlinePointer();
   private String inlineText = "";
   private int inlineCaret;
   private boolean inlineSelectionAll;

   RangedIntSlider(
      int x,
      int y,
      int width,
      int height,
      IntSupplier getter,
      IntConsumer setter,
      int min,
      int max,
      int step,
      IntFunction<Component> label,
      int defaultValue
   ) {
      super(x, y, width, height, Component.empty(), 0.0);
      this.getter = getter;
      this.setter = setter;
      this.min = min;
      this.max = max;
      this.step = step;
      this.label = label;
      this.defaultValue = defaultValue;
      this.defaultValue01 = (Mth.clamp(defaultValue, min, max) - min) / Math.max(1.0, (double)(max - min));
      int got = getter != null ? getter.getAsInt() : min;
      int knob = Mth.clamp(got, min, max);
      this.value = (knob - min) / Math.max(1.0, (double)(max - min));
      this.animValue = this.value;
      this.updateMessage();
   }

   void refreshFromConfig() {
      this.updateMessage();
   }

   public boolean differsFromDefault() { return getter != null && getter.getAsInt() != defaultValue; }

   public void revertToDefault() {
      if (setter != null) setter.accept(defaultValue);
      updateMessage();
   }

   protected void updateMessage() {
      int got = this.getter != null ? this.getter.getAsInt() : this.min;
      int knob = Mth.clamp(got, this.min, this.max);
      this.value = (knob - this.min) / Math.max(1.0, (double)(this.max - this.min));
      if (this.label != null) {
         this.setMessage(this.label.apply(got));
      } else {
         this.setMessage(Component.literal(Integer.toString(got)));
      }
   }

   protected void applyValue() {
      int raw = (int)Math.round(this.min + (this.max - this.min) * this.value);
      int stepped = this.step <= 1 ? raw : (int)Math.round((double)raw / this.step) * this.step;
      int clamped = Mth.clamp(stepped, this.min, this.max);
      this.value = (clamped - this.min) / Math.max(1.0, (double)(this.max - this.min));
      if (this.setter != null) {
         this.setter.accept(clamped);
      }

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
            int initial = this.getter != null ? this.getter.getAsInt() : this.min;
            this.beginInlineEdit(Integer.toString(initial));
         }
         return true;
      }
      if (event != null
         && this.active
         && this.visible
         && event.button() == 0
         && this.isMouseOver(event.x(), event.y())
         && UiInputUtil.isShiftDown()) {
         this.value = this.defaultValue01;
         this.applyValue();
         this.updateMessage();
         return true;
      } else {
         return super.mouseClicked(event, doubleClick);
      }
   }

   public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
      if (inlinePointer.blocksDrag() || inlineEditing) return true;
      if (event != null && this.active && this.visible && event.button() == 0 && UiInputUtil.isShiftDown()) {
         this.value = this.defaultValue01;
         this.applyValue();
         this.updateMessage();
         return true;
      } else {
         return super.mouseDragged(event, dragX, dragY);
      }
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
         int v = Integer.parseInt(this.inlineText.trim());
         v = Mth.clamp(v, this.min, this.max);
         if (this.step > 1) {
            v = (int)Math.round((double)v / this.step) * this.step;
            v = Mth.clamp(v, this.min, this.max);
         }
         if (this.setter != null) {
            this.setter.accept(v);
         }
         this.updateMessage();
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
               int current = this.inlineText.isBlank() ? (this.getter != null ? this.getter.getAsInt() : this.defaultValue) : Integer.parseInt(this.inlineText.trim());
               int delta = Math.max(1, this.step);
               current = Mth.clamp(current + (key == GLFW.GLFW_KEY_UP ? delta : -delta), this.min, this.max);
               this.inlineText = Integer.toString(current);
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
         String s = UiSliderUtil.inlineNumberKeyText(key, false, this.min < 0);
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
