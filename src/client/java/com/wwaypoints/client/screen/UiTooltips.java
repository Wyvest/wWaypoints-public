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
      renderRegistered(guiGraphics, font, hoverMouseX, hoverMouseY, tooltipMouseX, tooltipMouseY, widget -> true);
   }

   void renderRegistered(GuiGraphics guiGraphics, Font font, int hoverMouseX, int hoverMouseY, int tooltipMouseX, int tooltipMouseY,
                         java.util.function.Predicate<AbstractWidget> hoverAllowed) {
      for (Map.Entry<AbstractWidget, List<Component>> entry : this.tooltips.entrySet()) {
         AbstractWidget widget = entry.getKey();
         if (widget != null && widget.visible && hoverAllowed.test(widget)
             && (SharingUnavailableUi.sharingBlocked(widget) ? SharingUnavailableUi.contains(widget, hoverMouseX, hoverMouseY)
                 : widget.isMouseOver(hoverMouseX, hoverMouseY))) {
            List<Component> text = SharingUnavailableUi.sharingBlocked(widget)
               ? List.of(Component.literal(com.wwaypoints.client.sharing.SharingAvailability.hint())) : entry.getValue();
            com.wwaypoints.client.compat.GuiCompat.tooltip(guiGraphics, font, text, tooltipMouseX, tooltipMouseY);
            return;
         }
      }
   }

   /** Draw immediately inside a scaled modal; deferred vanilla tooltips lose its transform. */
   void renderScaled(GuiGraphics graphics, Font font, int mouseX, int mouseY, int screenWidth, int screenHeight) {
      for (var entry : tooltips.entrySet()) {
         AbstractWidget widget = entry.getKey();
         if (!widget.visible || !widget.active || !widget.isMouseOver(mouseX, mouseY)) continue;
         var lines = new ArrayList<net.minecraft.util.FormattedCharSequence>();
         int wrapWidth = Math.max(40, Math.min(240, screenWidth - 24));
         for (Component text : entry.getValue()) lines.addAll(font.split(text, wrapWidth));
         if (lines.isEmpty()) return;
         int width = lines.stream().mapToInt(font::width).max().orElse(0) + 12;
         int height = lines.size() * (font.lineHeight + 2) + 10;
         int x = Math.max(4, Math.min(mouseX + 10, screenWidth - width - 4));
         int y = mouseY + 14;
         if (y + height > screenHeight - 4) y = mouseY - height - 8;
         y = Math.max(4, y);
         graphics.fill(x, y, x + width, y + height, UiTheme.popupPanelBg());
         com.wwaypoints.client.compat.GuiCompat.renderOutline(graphics, x, y, width, height, UiTheme.controlBorderStrong());
         for (int index = 0; index < lines.size(); index++) {
            graphics.drawString(font, lines.get(index), x + 6, y + 5 + index * (font.lineHeight + 2), UiTheme.text(), false);
         }
         return;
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

	/** Native front ends: the tooltip lines registered for a widget, or null. */
	List<Component> nativeLines(AbstractWidget widget) {
		return this.tooltips.get(widget);
	}
}
