package com.wwaypoints.client.screen;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

/** Existing authenticated/tab profiles can supply textures without a Mojang profile request. */
final class SharingSkinProfiles {
	private static final java.util.Map<UUID, CompletableFuture<GameProfile>> LOCAL_PROFILES = new ConcurrentHashMap<>();
	private SharingSkinProfiles() { }

	static GameProfile localProfile(Minecraft minecraft, UUID uuid) {
		//? if >=1.20.2 {
		// getGameProfile may join Minecraft's login profile future; never join it on the render thread.
		return LOCAL_PROFILES.computeIfAbsent(uuid, ignored ->
			CompletableFuture.supplyAsync(minecraft::getGameProfile).exceptionally(error -> null)).getNow(null);
		//?} else {
		/*return minecraft.player != null ? minecraft.player.getGameProfile() : null;
		*///?}
	}

	static boolean localPending(UUID uuid) {
		CompletableFuture<GameProfile> future = LOCAL_PROFILES.get(uuid);
		return future != null && !future.isDone();
	}

	static UUID id(GameProfile profile) {
		//? if >=1.21.9 {
		return profile.id();
		//?} else {
		/*return profile.getId();
		*///?}
	}

	static boolean hasTextures(GameProfile profile) {
		if (profile == null) return false;
		//? if >=1.21.9 {
		return profile.properties().containsKey("textures");
		//?} else {
		/*return profile.getProperties().containsKey("textures");
		*///?}
	}

	static boolean isLocal(String username, UUID verifiedUuid, GameProfile local) {
		if (local == null) return false;
		if (verifiedUuid != null) return verifiedUuid.equals(id(local));
		//? if >=1.21.9 {
		return local.name().equalsIgnoreCase(username);
		//?} else {
		/*return local.getName().equalsIgnoreCase(username);
		*///?}
	}
}
