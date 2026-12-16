package com.wwaypoints.client.screen;

import com.wwaypoints.client.compat.WidgetVisibility;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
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
         if (widget != null && WidgetVisibility.get(widget) && hoverAllowed.test(widget)
             && (SharingUnavailableUi.sharingBlocked(widget) ? SharingUnavailableUi.contains(widget, hoverMouseX, hoverMouseY)
                 : widget.isMouseOver(hoverMouseX, hoverMouseY))) {
            List<Component> text = SharingUnavailableUi.sharingBlocked(widget)
               ? List.of(Component.literal(com.wwaypoints.client.sharing.SharingAvailability.hint())) : entry.getValue();
            com.wwaypoints.client.compat.GuiCompat.tooltip(guiGraphics, font, text, tooltipMouseX, tooltipMouseY);
            return;
         }
      }
   }

   List<Component> nativeLines(AbstractWidget widget) {
      return tooltips.get(widget);
   }
}
