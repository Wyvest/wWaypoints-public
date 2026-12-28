package com.wwaypoints.api;

import java.net.URI;
import net.minecraft.world.item.ItemStack;

/**
 * A waypoint whose label is showing in the world, returned by {@link VisibleWaypoints}.
 *
 * <p>Only wWaypoints creates these. More fields may be added later, so do not call the constructor or use record patterns.
 *
 * @param id stable for the same waypoint between calls
 * @param name the player's name for it, empty if it has none
 * @param x world position of the label; a collapsed group uses the middle of its members
 * @param y world height of the label, which follows the camera for waypoints without a fixed height
 * @param z world position of the label
 * @param rgb waypoint colour as 0xRRGGBB
 * @param alpha label opacity from 0 to 1 after distance and group fades
 * @param initial letter the label uses, or "?" if its custom image is missing. For when there is no item or image
 * @param item item the label uses as its icon, or null. Shared between calls, so do not modify it
 * @param image custom PNG, JPEG, BMP, GIF or TGA file the label uses as its icon, or null. Can be opened with {@link URI#toURL()}
 */
public record VisibleWaypoint(
	String id, String name, double x, double y, double z, int rgb, float alpha,
	String initial, ItemStack item, URI image
) {
}
