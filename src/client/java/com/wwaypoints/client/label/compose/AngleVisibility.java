package com.wwaypoints.client.label.compose;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public class AngleVisibility {
   public boolean enabled = false;
   public float hideAngleDeg = 90.0F;
   public float fadeAngleDeg = 60.0F;
}
