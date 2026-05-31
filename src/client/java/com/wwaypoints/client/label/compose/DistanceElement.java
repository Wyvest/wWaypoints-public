package com.wwaypoints.client.label.compose;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public class DistanceElement {
   public boolean visible = true;
   public boolean hideWhenNear = true;
   public boolean showOnlyWhenFacing = false;
   public boolean alwaysShow = true;
   public boolean shortenDistance = true;
   public int nearFadeBlocks = 20;
   public float offsetX = 0.0F;
   public float offsetY = 0.0F;
   public float scale = 1.0F;
   public ElementStyle style = new ElementStyle();
   public AngleVisibility angleVisibility = new AngleVisibility();
}
