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
final class DefaultPercentSlider extends com.wwaypoints.client.compat.CompatSliderButton implements UiInlineNumberInput {
   private final IntSupplier getter;
   private final IntSupplier defaultValue;
   private final IntConsumer setter;
   private final IntFunction<Component> label;
   private double animValue;
   private final double defaultValue01;
   private boolean inlineEditing;
   private final UiSliderInlinePointer inlinePointer = new UiSliderInlinePointer();
   private String inlineText = "";
   private int inlineCaret;
   private boolean inlineSelectionAll;

   DefaultPercentSlider(
      int x, int y, int width, int height, IntSupplier getter, IntSupplier defaultValue, IntConsumer setter, IntFunction<Component> label
   ) {
      super(x, y, width, height, Component.empty(), 0.0);
      this.getter = getter;
      this.defaultValue = defaultValue;
      this.setter = setter;
      this.label = label;
      int shown = this.shownPercent();
      this.value = Mth.clamp(shown / 100.0, 0.0, 1.0);
      this.animValue = this.value;
      this.defaultValue01 = this.shownDefaultPercent() / 100.0;
      this.updateMessage();
   }

   private int shownDefaultPercent() {
      return this.defaultValue != null ? UiSliderUtil.clampPercent(this.defaultValue.getAsInt()) : 50;
   }

   private int shownPercent() {
      int v = this.getter != null ? this.getter.getAsInt() : -1;
      return v < 0 ? this.shownDefaultPercent() : UiSliderUtil.clampPercent(v);
   }

   private void resetToDefault() {
      if (this.setter != null) {
         this.setter.accept(-1);
      }

      this.value = this.defaultValue01;
      this.animValue = this.value;
      this.updateMessage();
   }

   protected void updateMessage() {
      int shown = this.shownPercent();
      this.value = Mth.clamp(shown / 100.0, 0.0, 1.0);
      this.setMessage((Component)(this.label != null ? this.label.apply(shown) : Component.literal("Opacity")));
   }

   protected void applyValue() {
      int v = (int)Math.round(this.value * 100.0);
      v = UiSliderUtil.clampPercent(v);
      if (this.setter != null) {
         this.setter.accept(v);
      }

      this.updateMessage();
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
            "%",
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
            this.beginInlineEdit(Integer.toString(this.shownPercent()));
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
            int v = UiSliderUtil.clampPercent(Integer.parseInt(s));
            if (this.setter != null) this.setter.accept(v);
            this.value = v / 100.0;
            this.animValue = this.value;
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
               int current = this.inlineText.isBlank() ? this.shownPercent() : Integer.parseInt(this.inlineText.trim());
               current = UiSliderUtil.clampPercent(current + (key == GLFW.GLFW_KEY_UP ? 1 : -1));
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
         String s = UiSliderUtil.inlineNumberKeyText(key, false, false);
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
