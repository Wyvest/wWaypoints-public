package com.wwaypoints.client.compat;

import net.minecraft.nbt.CompoundTag;

/** Stable default-returning NBT reads across the 1.21.5 API change. */
public final class NbtCompat {
	private NbtCompat() {
	}

	public static CompoundTag compoundOrEmpty(CompoundTag tag, String key) {
		if (tag == null || key == null) return new CompoundTag();
		//? if >=1.21.5 {
		/*return tag.getCompoundOrEmpty(key);
		*///?} else {
		return tag.contains(key, 10) ? tag.getCompound(key) : new CompoundTag();
		//?}
	}

	public static String stringOr(CompoundTag tag, String key, String fallback) {
		if (tag == null || key == null) return fallback;
		//? if >=1.21.5 {
		/*return tag.getStringOr(key, fallback);
		*///?} else {
		return tag.contains(key, 8) ? tag.getString(key) : fallback;
		//?}
	}

	public static int intOr(CompoundTag tag, String key, int fallback) {
		if (tag == null || key == null) return fallback;
		//? if >=1.21.5 {
		/*return tag.getIntOr(key, fallback);
		*///?} else {
		return tag.contains(key, 99) ? tag.getInt(key) : fallback;
		//?}
	}
}
