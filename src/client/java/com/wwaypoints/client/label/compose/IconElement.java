package com.wwaypoints.client.label.compose;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public class IconElement {
   public boolean visible = true;
   public boolean hideWhenNear = false;
   public boolean showOnlyWhenFacing = false;
   public IconElement.Source source = IconElement.Source.FIRST_LETTER;
   public String iconId = "minecraft:grass_block";
   public String customIconFile = "";
   public boolean capitalizeInitial = true;
   public boolean squareBackground = true;
   public float offsetX = 0.0F;
   public float offsetY = 0.0F;
   public float scale = 1.0F;
   public ElementStyle style = new ElementStyle();
   public AngleVisibility angleVisibility = new AngleVisibility();

   @Environment(EnvType.CLIENT)
   public static enum Source {
      BLOCK,
      FIRST_LETTER,
      CUSTOM;
   }
}
