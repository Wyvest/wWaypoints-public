package com.wwaypoints.client.screen;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
final class ClumpIconChoice {
   final String iconId;
   final boolean containsCurrent;

   ClumpIconChoice(String iconId, boolean containsCurrent) {
      this.iconId = iconId;
      this.containsCurrent = containsCurrent;
   }
}
