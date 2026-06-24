package com.wwaypoints.client.screen;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
final class UiListViewport {
   private UiListViewport() {
   }

   static boolean contains(double mouseX, double mouseY, int left, int top, int width, int height) {
      return mouseX >= left && mouseX <= left + width
         && mouseY >= top && mouseY <= top + height;
   }

   static boolean containsWithExtraTop(double mouseX, double mouseY, int left, int top, int width, int height, int extraTopPx) {
      return mouseX >= left && mouseX <= left + width
         && mouseY >= top - extraTopPx && mouseY <= top + height;
   }

   static double clampScroll(double value, int contentHeight, int viewportHeight, int scrollPadding) {
      int max = Math.max(0, contentHeight - viewportHeight + scrollPadding);
      if (value < 0) {
         return 0;
      }
      if (value > max) {
         return max;
      }
      return value;
   }

   static int rowTopForIndex(int listTop, double listScroll, int listSpacing, int index) {
      return (int)Math.round(listTop - listScroll + index * listSpacing);
   }

   static boolean containsWithNonNegativeWidth(double mouseX, double mouseY, int left, int top, int width, int bottom) {
      int right = left + Math.max(0, width);
      return mouseX >= left && mouseX <= right && mouseY >= top && mouseY <= bottom;
   }

   static boolean fullyContainsRect(int x, int y, int width, int height, int viewportLeft, int viewportTop, int viewportWidth, int viewportHeight) {
      return x >= viewportLeft
         && y >= viewportTop
         && x + width <= viewportLeft + viewportWidth
         && y + height <= viewportTop + viewportHeight;
   }
}
