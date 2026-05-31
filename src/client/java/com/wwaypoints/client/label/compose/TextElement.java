package com.wwaypoints.client.label.compose;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public class TextElement {
   public boolean visible = true;
   public boolean hideWhenNear = false;
   public boolean showOnlyWhenFacing = false;
   public TextElement.Source source = TextElement.Source.WAYPOINT_NAME;
   public String literalText = "";
   public float offsetX = 0.0F;
   public float offsetY = 0.0F;
   public float scale = 1.0F;
   public ElementStyle style = new ElementStyle();
   public AngleVisibility angleVisibility = new AngleVisibility();

   @Environment(EnvType.CLIENT)
   public static enum Source {
      WAYPOINT_NAME,
      LITERAL;
   }
}
