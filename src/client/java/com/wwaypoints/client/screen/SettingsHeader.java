package com.wwaypoints.client.screen;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
final class SettingsHeader {
   final int y;
   final String text;
   private final SettingsScreen.Page targetPage;
   private final int color;

   SettingsHeader(int y, String text, SettingsScreen.Page targetPage, int color) {
      this.y = y;
      this.text = text;
      this.targetPage = targetPage;
      this.color = color;
   }

   SettingsScreen.Page targetPage() {
      return this.targetPage;
   }

   int color() {
      return this.color;
   }

   String text() {
      return this.text;
   }
}
