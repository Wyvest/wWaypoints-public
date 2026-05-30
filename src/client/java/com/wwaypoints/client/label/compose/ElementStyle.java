package com.wwaypoints.client.label.compose;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public class ElementStyle {
   public int opacityPercent = 50;
   public int paddingPercent = 10;
   public boolean backgroundEnabled = true;
   public int backgroundColorMode = 0;
   public int backgroundColorRgb = 0;
   public boolean coloredFill = false;
   public boolean outlineEnabled = false;
   public int outlineThicknessPixels = 2;
   public int outlineThicknessPercent = 16;
   public boolean coloredOutline = false;
   public boolean shadowEnabled = true;
   public int shadowOpacityPercent = 70;
}
