package com.wwaypoints.client.screen;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
final class UiListViewport {
   private UiListViewport() {
   }

   record ScrollbarThumb(int y, int height) {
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

   static double clampPixelScroll(double value, double maxScroll) {
      double max = Math.max(0.0, maxScroll);
      if (value < 0.0) {
         return 0.0;
      }
      if (value > max) {
         return max;
      }
      return value;
   }

   static double scrollPixelsByWheel(double scroll, double deltaY, double pixelsPerWheel, double maxScroll) {
      return clampPixelScroll(scroll - deltaY * pixelsPerWheel, maxScroll);
   }

   static int clampPixelScroll(int value, int maxScroll) {
      return clampInt(value, 0, Math.max(0, maxScroll));
   }

   static int scrollPixelsByWheel(int scroll, double deltaY, int pixelsPerWheel, int maxScroll) {
      int step = (int)Math.round(pixelsPerWheel * Math.signum(deltaY));
      return clampPixelScroll(scroll - step, maxScroll);
   }

   static int maxScrollRow(int totalRows, int visibleRows) {
      return Math.max(0, totalRows - visibleRows);
   }

   static int clampScrollRow(int scrollRow, int totalRows, int visibleRows) {
      return clampInt(scrollRow, 0, maxScrollRow(totalRows, visibleRows));
   }

   static int scrollRowByWheel(int scrollRow, double deltaY, int totalRows, int visibleRows) {
      return clampScrollRow(scrollRow - (int)Math.signum(deltaY), totalRows, visibleRows);
   }

   static int rowTopForIndex(int listTop, double listScroll, int listSpacing, int index) {
      return (int)Math.round(listTop - listScroll + index * listSpacing);
   }

   static int rowIndexAt(double mouseY, int firstRowY, int rowHeight, int rowCount) {
      double offset = mouseY - firstRowY;
      return offset >= 0 && offset < (double) rowHeight * rowCount ? (int) (offset / rowHeight) : -1;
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

   private static int clampInt(int value, int min, int max) {
      if (value < min) {
         return min;
      }
      if (value > max) {
         return max;
      }
      return value;
   }

   static ScrollbarThumb scrollbarThumb(int trackTop, int trackHeight, int viewportHeight, int contentHeight, double scroll, int minThumbHeight) {
      if (viewportHeight <= 0 || contentHeight <= viewportHeight) {
         return null;
      }
      int thumbHeight = Math.max(minThumbHeight, (int)Math.round((double)viewportHeight / (double)contentHeight * trackHeight));
      double maxScroll = Math.max(1.0, contentHeight - viewportHeight);
      int thumbY = trackTop + (int)Math.round((scroll / maxScroll) * (trackHeight - thumbHeight));
      return new ScrollbarThumb(thumbY, thumbHeight);
   }

   static double scrollForScrollbarThumb(double thumbY, int trackTop, int trackHeight, int thumbHeight, double maxScroll) {
      int thumbTravel = Math.max(1, trackHeight - thumbHeight);
      double clampedThumbOffset = clampPixelScroll(thumbY - trackTop, thumbTravel);
      return clampPixelScroll((clampedThumbOffset / thumbTravel) * maxScroll, maxScroll);
   }

   static boolean scrollbarTrackContains(double mouseX, double mouseY, int trackX, int trackTop, int trackHeight, int hitPadX) {
      return mouseX >= trackX - hitPadX
         && mouseX <= trackX + 2 + hitPadX
         && mouseY >= trackTop
         && mouseY <= trackTop + trackHeight;
   }

   static double scrollbarMaxScroll(int viewportHeight, int contentHeight) {
      return Math.max(0.0, contentHeight - viewportHeight);
   }

   static double scrollForScrollbarClick(
      double mouseY,
      double grabOffset,
      int trackTop,
      int trackHeight,
      int viewportHeight,
      int contentHeight,
      int minThumbHeight
   ) {
      ScrollbarThumb thumb = scrollbarThumb(trackTop, trackHeight, viewportHeight, contentHeight, 0.0, minThumbHeight);
      if (thumb == null) {
         return 0.0;
      }
      return scrollForScrollbarThumb(mouseY - grabOffset, trackTop, trackHeight, thumb.height(), scrollbarMaxScroll(viewportHeight, contentHeight));
   }

   static int scrollRowForScrollbarClick(
      double mouseY,
      double grabOffset,
      int trackTop,
      int trackHeight,
      int visibleRows,
      int totalRows,
      int minThumbHeight
   ) {
      double scroll = scrollForScrollbarClick(mouseY, grabOffset, trackTop, trackHeight, visibleRows, totalRows, minThumbHeight);
      return clampScrollRow((int)Math.round(scroll), totalRows, visibleRows);
   }
}
