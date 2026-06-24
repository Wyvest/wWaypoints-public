package com.wwaypoints.client.screen;

import com.google.gson.Gson;
import com.wwaypoints.wWaypointsClient;
import com.wwaypoints.client.ColorUtil;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointIcons;
import com.wwaypoints.client.WaypointTemplates;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.ConfigStorage;
import com.wwaypoints.client.ModPaths;
import com.wwaypoints.client.UiScale;
import com.wwaypoints.client.label.compose.AngleVisibility;
import com.wwaypoints.client.label.compose.DistanceElement;
import com.wwaypoints.client.label.compose.ElementStyle;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.compose.ShapeElement;
import com.wwaypoints.client.label.compose.TextElement;
import com.wwaypoints.client.label.preset.BuiltInPresets;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import com.wwaypoints.importers.xaero.XaeroImportScreen;
import com.wwaypoints.render.LabelCompositionRenderer;
import com.wwaypoints.render.WaypointOverlayLabelRenderer;
import java.awt.EventQueue;
import java.awt.FileDialog;
import java.awt.Frame;
import java.awt.GraphicsEnvironment;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import javax.swing.JFileChooser;
import javax.swing.filechooser.FileNameExtensionFilter;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
// net.minecraft.client.Options unused
import net.minecraft.client.input.KeyEvent;
// MouseButtonEvent - used fully qualified
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.util.Mth;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.renderer.RenderPipelines;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.client.gui.narration.NarrationElementOutput;
// InputConstants.Key (InputConstants.Key is nested)
// InputConstants.Type (InputConstants.Type is nested)
import org.lwjgl.PointerBuffer;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

@Environment(EnvType.CLIENT)
final class RangedIntSlider extends AbstractSliderButton {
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
      this.defaultValue01 = (clamp(defaultValue, min, max) - min) / Math.max(1.0, (double)(max - min));
      int got = getter != null ? getter.getAsInt() : min;
      int knob = clamp(got, min, max);
      this.value = (knob - min) / Math.max(1.0, (double)(max - min));
      this.animValue = this.value;
      this.updateMessage();
   }

   void refreshFromConfig() {
      this.updateMessage();
   }

   protected void updateMessage() {
      int got = this.getter != null ? this.getter.getAsInt() : this.min;
      int knob = clamp(got, this.min, this.max);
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
      int clamped = clamp(stepped, this.min, this.max);
      this.value = (clamped - this.min) / Math.max(1.0, (double)(this.max - this.min));
      if (this.setter != null) {
         this.setter.accept(clamped);
      }

      this.updateMessage();
   }

   private static int clamp(int v, int min, int max) {
      return Math.max(min, Math.min(max, v));
   }

   public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
      if (!this.inlineEditing) {
         this.updateMessage();
      }
      if (this.inlineEditing) {
         this.animValue = this.value;
         SettingsScreen.renderUiSliderInlineEdit(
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
         SettingsScreen.renderUiSlider(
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
      if (event != null && this.inlineEditing && event.button() == 0 && !this.isMouseOver(event.x(), event.y())) {
         return this.commitInlineEdit();
      }
      if (event != null && this.active && this.visible && event.button() == 0 && SettingsScreen.sliderInlineHotspot(this, event.x(), event.y()) && !SettingsScreen.isShiftDown()) {
         if (doubleClick) {
            int initial = this.getter != null ? this.getter.getAsInt() : this.min;
            this.beginInlineEdit(Integer.toString(initial));
         }
         return true;
      }
      if (false && event != null && this.active && this.visible && event.button() == 1 && this.isMouseOver(event.x(), event.y())) {
         Minecraft mc = Minecraft.getInstance();
         if (mc == null) {
            return true;
         } else {
            Screen parent = mc.screen;
            int initial = this.getter != null ? this.getter.getAsInt() : 0;
            mc.setScreen(
               new NumericInputScreen(
                  parent,
                  Component.literal("Set Value"),
                  Component.literal("Value"),
                  Integer.toString(Math.max(0, initial)),
                  Integer.toString(this.defaultValue),
                  NumericInputScreen.intFilter(),
                  s -> {
                     try {
                        int v = Integer.parseInt(s);
                        v = Math.max(0, Math.min(100000, v));
                        if (this.setter != null) {
                           this.setter.accept(v);
                        }

                        this.updateMessage();
                        return null;
                     } catch (NumberFormatException var3x) {
                        return "Invalid number.";
                     }
                  }
               )
            );
            return true;
         }
      } else if (event != null
         && this.active
         && this.visible
         && event.button() == 0
         && this.isMouseOver(event.x(), event.y())
         && SettingsScreen.isShiftDown()) {
         this.value = this.defaultValue01;
         this.applyValue();
         this.updateMessage();
         return true;
      } else {
         return super.mouseClicked(event, doubleClick);
      }
   }

   public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
      if (this.inlineEditing) {
         return true;
      }
      if (event != null && this.active && this.visible && event.button() == 0 && SettingsScreen.isShiftDown()) {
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
      if (mc != null && mc.screen != null) {
         mc.screen.setFocused(this);
      }
      this.setFocused(true);
   }

   private boolean commitInlineEdit() {
      try {
         int v = Integer.parseInt(this.inlineText.trim());
         v = clamp(v, this.min, this.max);
         if (this.step > 1) {
            v = (int)Math.round((double)v / this.step) * this.step;
            v = clamp(v, this.min, this.max);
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
         if (SettingsScreen.isCtrlDown() && key == GLFW.GLFW_KEY_A) {
            this.inlineCaret = this.inlineText.length();
            this.inlineSelectionAll = true;
            return true;
         }
         if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_HOME || key == GLFW.GLFW_KEY_END) {
            this.inlineSelectionAll = false;
            this.inlineCaret = SettingsScreen.inlineEditMoveCaret(this.inlineText, this.inlineCaret, key);
            return true;
         }
         if (key == GLFW.GLFW_KEY_UP || key == GLFW.GLFW_KEY_DOWN) {
            try {
               int current = this.inlineText.isBlank() ? (this.getter != null ? this.getter.getAsInt() : this.defaultValue) : Integer.parseInt(this.inlineText.trim());
               int delta = Math.max(1, this.step);
               current = clamp(current + (key == GLFW.GLFW_KEY_UP ? delta : -delta), this.min, this.max);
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
         String s = SettingsScreen.inlineNumberKeyText(key, false, this.min < 0);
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
   }
