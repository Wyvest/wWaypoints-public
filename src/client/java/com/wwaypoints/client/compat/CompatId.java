package com.wwaypoints.client.compat;

import net.minecraft.resources.ResourceLocation;

/** Keeps resource identifier construction stable across the 1.20/1.21 API rename. */
public final class CompatId {
	private CompatId() {
	}

	public static ResourceLocation of(String namespace, String path) {
		//? if >=1.21 {
		/*return ResourceLocation.fromNamespaceAndPath(namespace, path);
		*///?} else {
		return new ResourceLocation(namespace, path);
		//?}
	}
}
