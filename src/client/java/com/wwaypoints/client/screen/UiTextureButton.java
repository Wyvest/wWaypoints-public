package com.wwaypoints.client.screen;

import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
// MouseButtonEvent - used fully qualified
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;

@Environment(EnvType.CLIENT)
public final class UiTextureButton extends com.wwaypoints.client.compat.CompatAbstractWidget {
   private final Runnable onPress;
   private final Supplier<Identifier> textureSupplier;
   private final int textureSize;
   private final int iconPadding;
   private IntSupplier iconTintSupplier;
   private boolean pressedVisual;
   private boolean accentSquare;
   private boolean textLabel;
   private boolean strongChrome;
   private boolean prominentChrome;
   private int clipTop = Integer.MIN_VALUE;
   private int clipBottom = Integer.MAX_VALUE;

   public UiTextureButton(
      int x, int y, int w, int h, Component accessibleLabel, Supplier<Identifier> textureSupplier, int textureSize, int iconPadding, Runnable onPress
   ) {
      super(x, y, w, h, (Component)(accessibleLabel != null ? accessibleLabel : Component.empty()));
      this.onPress = onPress;
      this.textureSupplier = textureSupplier;
      this.textureSize = Math.max(1, textureSize);
      this.iconPadding = Math.max(0, iconPadding);
   }

   public UiTextureButton withAccentSquare() {
      this.accentSquare = true;
      return this;
   }

   public UiTextureButton withIconTint(IntSupplier iconTintSupplier) {
      this.iconTintSupplier = iconTintSupplier;
      return this;
   }

   public UiTextureButton withTextLabel() {
      this.textLabel = true;
      return this;
   }

   public UiTextureButton withStrongChrome() {
      this.strongChrome = true;
      return this;
   }

   public UiTextureButton withProminentChrome() {
      this.strongChrome = true;
      this.prominentChrome = true;
      return this;
   }

   public boolean prefersSquareControl() {
      return this.accentSquare;
   }

   public void setVerticalClip(int top, int bottom) {
      this.clipTop = top;
      this.clipBottom = bottom;
   }

   public void clearVerticalClip() {
      this.clipTop = Integer.MIN_VALUE;
      this.clipBottom = Integer.MAX_VALUE;
   }

   public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
      if (event != null && this.active && this.visible && event.button() == 0 && this.isMouseOver(event.x(), event.y()) && event.y() >= this.clipTop && event.y() <= this.clipBottom) {
         this.pressedVisual = true;
         Minecraft mc = Minecraft.getInstance();
         if (mc != null) {
            this.playDownSound(mc.getSoundManager());
         }
         if (this.onPress != null) {
            this.onPress.run();
         }

         return true;
      } else {
         return super.mouseClicked(event, doubleClick);
      }
   }

   public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
      if (event != null && event.button() == 0) {
         this.pressedVisual = false;
      }

      return super.mouseReleased(event);
   }

   @Override
   public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
      if (!UiKeyActivation.canActivate(this, event) || onPress == null
         || getY() < clipTop || getY() + getHeight() > clipBottom) return false;
      playDownSound(Minecraft.getInstance().getSoundManager());
      onPress.run();
      return true;
   }

   public void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
      int x = this.getX();
      int y = this.getY();
      int w = this.getWidth();
      int h = this.getHeight();
      int bg;
      int border;
      if (this.accentSquare && this.active) {
         bg = this.pressedVisual && this.isHovered ? 0x802A88E8 : (this.isHovered ? 0x66396FB3 : 0x402B5F9F);
         border = 0xFF4DA3FF;
      } else if (this.prominentChrome && this.active) {
         bg = this.isHovered ? 0xC04A4A4A : 0xA0353535;
         border = this.isHovered ? 0xD0FFFFFF : 0x90FFFFFF;
      } else if (this.strongChrome && !this.active) {
         bg = UiTheme.CONTROL_BG_DISABLED;
         border = UiTheme.CONTROL_BORDER_STRONG;
      } else if (this.strongChrome && this.pressedVisual && this.isHovered) {
         bg = 0xA03A3A3A;
         border = 0x70FFFFFF;
      } else if (this.strongChrome && this.isHovered) {
         bg = 0x8A404040;
         border = 0x70FFFFFF;
      } else if (this.strongChrome) {
         bg = 0x70303030;
         border = 0x45FFFFFF;
      } else if (!this.active) {
         bg = 402653184;
         border = 687865855;
      } else if (this.pressedVisual && this.isHovered) {
         bg = 922813695;
         border = -11756801;
      } else if (this.isHovered) {
         bg = 704710655;
         border = -11756801;
      } else {
         bg = 402653184;
         border = 687865855;
      }
      if (active && isFocused()) border = UiTheme.ACCENT;

      g.fill(x, y, x + w, y + h, bg);
      com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x, y, w, h, border);
      g.hLine(x + 1, x + w - 2, y + 1, 385875967);
      if (this.pressedVisual && this.isHovered) {
         g.hLine(x + 1, x + w - 2, y + 1, 603979776);
         g.vLine(x + 1, y + 1, y + h - 2, 603979776);
      }

      Identifier tex = this.textureSupplier != null ? this.textureSupplier.get() : null;
      if (tex != null) {
         int drawSize = this.textureSize;
         Minecraft mc = Minecraft.getInstance();
         Font font = mc != null ? mc.font : null;
         boolean drawText = this.textLabel && font != null && w >= drawSize + 28;
         Component message = this.getMessage();
         int textW = drawText ? font.width(message) : 0;
         int gap = drawText ? 5 : 0;
         int totalW = drawText ? drawSize + gap + textW : drawSize;
         int ix = drawText ? x + Math.max(5, (w - totalW) / 2) : x + (w - drawSize) / 2;
         int iy = y + (h - drawSize) / 2;
         int tint = this.iconTintSupplier != null
            ? this.iconTintSupplier.getAsInt()
            : (this.accentSquare && this.active ? 0xFFEAF6FF : (!this.active ? 0xFF5E6772 : (this.isHovered ? -11756801 : 0xFF8A93A0)));
         com.wwaypoints.client.compat.GuiCompat.pose(g).pushMatrix();
         com.wwaypoints.client.compat.GuiCompat.pose(g).translate(ix, iy);
         com.wwaypoints.client.compat.GuiCompat.blit(g, tex, 0, 0, 0.0F, 0.0F, this.textureSize, this.textureSize, this.textureSize, this.textureSize, tint);
         com.wwaypoints.client.compat.GuiCompat.pose(g).popMatrix();
         if (drawText) {
            int textColor = this.active ? 0xFFFFFFFF : 0xFF5E6772;
            int textX = ix + drawSize + gap;
            int textY = y + (h - font.lineHeight) / 2 + 1;
            g.drawString(font, message, textX, textY, textColor, false);
         }
      }
   }

   protected void updateWidgetNarration(NarrationElementOutput out) {
      out.add(NarratedElementType.TITLE, this.getMessage());
   }
}
