package com.wwaypoints.client.screen;

import java.util.function.Supplier;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderPipelines;
// MouseButtonEvent - used fully qualified
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;

@Environment(EnvType.CLIENT)
public final class GlassyTextureButton extends AbstractWidget {
   private final Runnable onPress;
   private final Supplier<Identifier> textureSupplier;
   private final int textureSize;
   private final int iconPadding;
   private boolean pressedVisual;
   private boolean accentSquare;
   private int clipTop = Integer.MIN_VALUE;
   private int clipBottom = Integer.MAX_VALUE;

   public GlassyTextureButton(
      int x, int y, int w, int h, Component accessibleLabel, Supplier<Identifier> textureSupplier, int textureSize, int iconPadding, Runnable onPress
   ) {
      super(x, y, w, h, (Component)(accessibleLabel != null ? accessibleLabel : Component.empty()));
      this.onPress = onPress;
      this.textureSupplier = textureSupplier;
      this.textureSize = Math.max(1, textureSize);
      this.iconPadding = Math.max(0, iconPadding);
   }

   public GlassyTextureButton withAccentSquare() {
      this.accentSquare = true;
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

   protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
      int x = this.getX();
      int y = this.getY();
      int w = this.getWidth();
      int h = this.getHeight();
      int bg;
      int border;
      if (this.accentSquare && this.active) {
         bg = this.pressedVisual && this.isHovered ? 0x802A88E8 : (this.isHovered ? 0x66396FB3 : 0x402B5F9F);
         border = 0xFF4DA3FF;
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

      g.fill(x, y, x + w, y + h, bg);
      g.renderOutline(x, y, w, h, border);
      g.hLine(x + 1, x + w - 2, y + 1, 385875967);
      if (this.pressedVisual && this.isHovered) {
         g.hLine(x + 1, x + w - 2, y + 1, 603979776);
         g.vLine(x + 1, y + 1, y + h - 2, 603979776);
      }

      Identifier tex = this.textureSupplier != null ? this.textureSupplier.get() : null;
      if (tex != null) {
         int drawSize = this.textureSize;
         int ix = x + (w - drawSize) / 2;
         int iy = y + (h - drawSize) / 2;
         int tint = this.accentSquare && this.active ? 0xFFEAF6FF : (!this.active ? 0xFF5E6772 : (this.isHovered ? -11756801 : 0xFF8A93A0));
         g.pose().pushMatrix();
         g.pose().translate(ix, iy);
         g.blit(RenderPipelines.GUI_TEXTURED, tex, 0, 0, 0.0F, 0.0F, this.textureSize, this.textureSize, this.textureSize, this.textureSize, tint);
         g.pose().popMatrix();
      }
   }

   protected void updateWidgetNarration(NarrationElementOutput out) {
      out.add(NarratedElementType.TITLE, this.getMessage());
   }
}
