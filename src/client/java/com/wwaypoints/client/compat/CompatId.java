package com.wwaypoints.client.compat;

import net.minecraft.resources.Identifier;

/** Keeps resource identifier construction stable across the 1.20/1.21 API rename. */
public final class CompatId {
	private CompatId() {
	}

	public static Identifier of(String namespace, String path) {
		//? if >=1.21 {
		return Identifier.fromNamespaceAndPath(namespace, path);
		//?} else {
		/*return new Identifier(namespace, path);
		*///?}
	}
}
