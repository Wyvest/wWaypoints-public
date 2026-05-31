package com.wwaypoints.client.label.compose;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public class ShapeElement {
   public boolean visible = true;
   public boolean hideWhenNear = false;
   public boolean showOnlyWhenFacing = false;
   public ShapeElement.Type type = ShapeElement.Type.TRIANGLE;
   public float offsetX = 0.0F;
   public float offsetY = 0.0F;
   public float scaleX = 1.0F;
   public float scaleY = 1.0F;
   public int rotationDeg = 180;
   public int fillRgb = 0x000000;
   public boolean coloredFill = false;
   public int fillOpacityPercent = 50;
   public boolean outlineEnabled = false;
   public int outlineRgb = 0xFFFFFF;
   public boolean coloredOutline = true;
   public int outlineOpacityPercent = 100;
   public int outlineThicknessPercent = 50;
   public ElementStyle style = new ElementStyle();
   public AngleVisibility angleVisibility = new AngleVisibility();

   public ShapeElement() {
      this.style.backgroundEnabled = false;
   }

   @Environment(EnvType.CLIENT)
   public static enum Type {
      SQUARE,
      CIRCLE,
      DIAMOND,
      TRIANGLE;
   }
}
