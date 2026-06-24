package com.wwaypoints.client.screen;

/**
 * Initial waypoint creation values passed from external triggers such as chat coordinate detection.
 */
public final class WaypointCreatePreset {
   public final String name;
   public final int x;
   public final Integer y;
   public final int z;
   public final boolean yAsHint;

   public WaypointCreatePreset(String name, int x, Integer y, int z, boolean yAsHint) {
      this.name = name;
      this.x = x;
      this.y = y;
      this.z = z;
      this.yAsHint = yAsHint;
   }

   public String name() {
      return this.name;
   }

   public int x() {
      return this.x;
   }

   public Integer y() {
      return this.y;
   }

   public int z() {
      return this.z;
   }

   public boolean yAsHint() {
      return this.yAsHint;
   }
}
