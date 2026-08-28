package com.wwaypoints.client.screen;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

@Environment(EnvType.CLIENT)
final class UiTooltips {
   private final Map<AbstractWidget, List<Component>> tooltips = new IdentityHashMap<>();

   void clear() {
      this.tooltips.clear();
   }

   void put(AbstractWidget widget, String... lines) {
      if (widget == null || lines == null || lines.length == 0) {
         return;
      }

      List<Component> components = new ArrayList<>();
      for (String line : lines) {
         if (line != null && !line.isBlank()) {
            components.add(Component.literal(line));
         }
      }

      if (!components.isEmpty()) {
         this.tooltips.put(widget, components);
      }
   }

   void put(AbstractWidget widget, Component... lines) {
      if (widget == null || lines == null || lines.length == 0) {
         return;
      }

      List<Component> components = new ArrayList<>();
      for (Component line : lines) {
         if (line != null) {
            String text = line.getString();
            if (text != null && !text.isBlank()) {
               components.add(line);
            }
         }
      }

      if (!components.isEmpty()) {
         this.tooltips.put(widget, components);
      }
   }

   void renderRegistered(GuiGraphics guiGraphics, Font font, int hoverMouseX, int hoverMouseY, int tooltipMouseX, int tooltipMouseY) {
      for (Map.Entry<AbstractWidget, List<Component>> entry : this.tooltips.entrySet()) {
         AbstractWidget widget = entry.getKey();
         if (widget != null && widget.visible && widget.isMouseOver(hoverMouseX, hoverMouseY)) {
            com.wwaypoints.client.compat.GuiCompat.tooltip(guiGraphics, font, entry.getValue(), tooltipMouseX, tooltipMouseY);
            return;
         }
      }
   }

   void renderRegisteredWithSliderHints(Screen screen, GuiGraphics guiGraphics, Font font, int mouseX, int mouseY) {
      for (Map.Entry<AbstractWidget, List<Component>> entry : this.tooltips.entrySet()) {
         AbstractWidget widget = entry.getKey();
         if (widget == null || !widget.visible || !widget.isHovered()) {
            continue;
         }

         List<Component> lines = entry.getValue();
         if (lines != null && UiSliderTooltip.isSliderWidget(widget)) {
            lines = UiSliderTooltip.withHint(lines);
         }
         com.wwaypoints.client.compat.GuiCompat.tooltip(guiGraphics, font, lines, mouseX, mouseY);
         return;
      }

      for (var child : screen.children()) {
         if (!(child instanceof AbstractWidget widget) || !widget.visible) {
            continue;
         }
         if (!widget.isHovered()) {
            continue;
         }
         if (UiSliderTooltip.isSliderWidget(widget)) {
            UiSliderTooltip.setHintTooltipForNextFrame(guiGraphics, mouseX, mouseY);
            return;
         }
      }
   }
}
