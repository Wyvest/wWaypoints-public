package com.wwaypoints.client.label.compose;

import java.util.ArrayList;
import java.util.List;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public class LabelComposition {
   public static final int CURRENT_SCHEMA_VERSION = 1;
   public int schemaVersion = 1;
   public List<String> layerOrder = new ArrayList<>(List.of("icon", "text", "distance", "shape"));
   public IconElement icon = null;
   public TextElement text = null;
   public DistanceElement distance = null;
   public ShapeElement shape = null;
   public float groupOffsetX = 0.0F;
   public float groupOffsetY = 0.0F;

   public Object elementForKind(String kind) {
      return switch (kind) {
         case "icon" -> this.icon;
         case "text" -> this.text;
         case "distance" -> this.distance;
         case "shape" -> this.shape;
         default -> null;
      };
   }

   public boolean hasAnyVisible() {
      for (String kind : this.layerOrder) {
         Object el = this.elementForKind(kind);
         if (el instanceof IconElement ie && ie.visible) {
            return true;
         }

         if (el instanceof TextElement te && te.visible) {
            return true;
         }

         if (el instanceof DistanceElement de && de.visible) {
            return true;
         }

         if (el instanceof ShapeElement se && se.visible) {
            return true;
         }
      }

      return false;
   }
}
