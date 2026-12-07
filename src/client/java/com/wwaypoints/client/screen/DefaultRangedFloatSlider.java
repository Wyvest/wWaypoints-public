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
final class DefaultRangedFloatSlider extends com.wwaypoints.client.compat.CompatSliderButton implements UiInlineNumberInput {
   private final Supplier<Float> getter;
   private final Consumer<Float> setter;
   private final float min;
   private final float max;
   private final float step;
   private final Function<Float, Component> label;
   private final float defaultValue;
   private final double defaultValue01;
   private double animValue;
   private boolean inlineEditing;
   private final UiSliderInlinePointer inlinePointer = new UiSliderInlinePointer();
   private String inlineText = "";
   private int inlineCaret;
   private boolean inlineSelectionAll;

   DefaultRangedFloatSlider(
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
      super(x, y, width, height, Component.empty(), 0.0);
      this.getter = getter;
      this.setter = setter;
      this.min = min;
      this.max = max;
      this.step = step;
      this.label = label;
      this.defaultValue = Mth.clamp(defaultValue, min, max);
      this.defaultValue01 = (this.defaultValue - min) / Math.max(1.0E-4F, max - min);
      float shown = this.shownValue();
      this.value = (shown - min) / Math.max(1.0E-4F, max - min);
      this.animValue = this.value;
      this.updateMessage();
   }

   private float shownValue() {
      Float got = this.getter != null ? this.getter.get() : null;
      return got != null && Float.isFinite(got) ? Mth.clamp(got, this.min, this.max) : this.defaultValue;
   }

   private void resetToDefault() {
      if (this.setter != null) {
         this.setter.accept(null);
      }

      this.value = this.defaultValue01;
      this.animValue = this.value;
      this.updateMessage();
   }

   protected void updateMessage() {
      float shown = this.shownValue();
      this.value = (shown - this.min) / Math.max(1.0E-4F, this.max - this.min);
      this.setMessage((Component)(this.label != null ? this.label.apply(shown) : Component.literal(String.format(Locale.ROOT, "%.1f", shown))));
   }

   protected void applyValue() {
      float raw = (float)(this.min + (this.max - this.min) * this.value);
      float stepped = this.step <= 0.0F ? raw : Math.round(raw / this.step) * this.step;
      float clamped = Mth.clamp(stepped, this.min, this.max);
      this.value = (clamped - this.min) / Math.max(1.0E-4F, this.max - this.min);
      if (this.setter != null) {
         this.setter.accept(clamped);
      }

      this.updateMessage();
   }

   public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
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
            this.beginInlineEdit(String.format(Locale.ROOT, "%.2f", this.shownValue()));
         }
         return true;
      }
      if (event != null
         && this.active
         && this.visible
         && event.button() == 0
         && this.isMouseOver(event.x(), event.y())
         && UiInputUtil.isShiftDown()) {
         this.resetToDefault();
         return true;
      } else {
         return super.mouseClicked(event, doubleClick);
      }
   }

   public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
      if (inlinePointer.blocksDrag() || inlineEditing) return true;
      if (event != null && this.active && this.visible && event.button() == 0 && UiInputUtil.isShiftDown()) {
         this.resetToDefault();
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
         String s = this.inlineText != null ? this.inlineText.trim() : "";
         if (s.isBlank()) {
            this.resetToDefault();
         } else {
            float v = Float.parseFloat(s);
            if (Float.isFinite(v)) {
               float stepped = this.step <= 0.0F ? v : Math.round(v / this.step) * this.step;
               float next = Mth.clamp(stepped, this.min, this.max);
               if (this.setter != null) this.setter.accept(next);
               this.updateMessage();
               this.animValue = this.value;
            }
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
         if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) return this.commitInlineEdit();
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
               float current = this.inlineText.isBlank() ? this.shownValue() : Float.parseFloat(this.inlineText.trim());
               float delta = this.step > 0.0F ? this.step : 0.05F;
               current = Mth.clamp(current + (key == GLFW.GLFW_KEY_UP ? delta : -delta), this.min, this.max);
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
         String s = UiSliderUtil.inlineNumberKeyText(key, true, this.min < 0.0F);
         if (s != null) {
            if (this.inlineSelectionAll) {
               this.inlineText = "";
               this.inlineCaret = 0;
               this.inlineSelectionAll = false;
            }
            this.inlineText = this.inlineText.substring(0, this.inlineCaret) + s + this.inlineText.substring(this.inlineCaret);
            this.inlineCaret += s.length();
            return true;
         }
         return true;
      }
      return super.keyPressed(event);
   }
   }
