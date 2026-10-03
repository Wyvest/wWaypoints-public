package com.wwaypoints.client.screen;

import com.mojang.authlib.GameProfile;
import com.wwaypoints.client.sharing.SharingPlayerIdentities;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.DefaultPlayerSkin;
//? if >=1.21.9 {
import net.minecraft.world.entity.player.PlayerSkin;
//?} else if >=1.20.2 {
/*import net.minecraft.client.resources.PlayerSkin;
*///?}

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Uses the same player skin lookup for sharing selection and party membership. */
final class SharePlayerFace {
	private static final java.util.concurrent.atomic.AtomicBoolean FAILURE_REPORTED = new java.util.concurrent.atomic.AtomicBoolean();
	//? if >=1.20.2 {
	private static final Map<String, PlayerSkin> CACHED_SKINS = new ConcurrentHashMap<>();
	private static final RemoteSkinRequests REMOTE_SKIN_LOADS = new RemoteSkinRequests();
	private static final RemoteSkinRequests KNOWN_SKIN_LOADS = new RemoteSkinRequests();
	//?} else {
	/*private static final Map<String, net.minecraft.resources.Identifier> CACHED_SKINS = new ConcurrentHashMap<>();
	*///?}
	private SharePlayerFace() { }

	/** Warm only a small first page, not the entire network roster. */
	static void preload(java.util.List<String> usernames) {
		usernames.stream().filter(java.util.Objects::nonNull).limit(8)
			.forEach(username -> resolve(username, SharingPlayerIdentities.uuid(username)));
	}

	static void render(GuiGraphics graphics, String username, int x, int y, int size) {
		render(graphics, username, SharingPlayerIdentities.uuid(username), x, y, size);
	}

	static void render(GuiGraphics graphics, String username, String uuid, int x, int y, int size) {
		var skin = resolve(username, uuid);
		try {
			PlayerFaceRenderer.draw(graphics, skin, x, y, size);
		} catch (RuntimeException | LinkageError failure) {
			reportFailure(failure);
			graphics.fill(x, y, x + size, y + size, 0xFF344556);
		}
	}

	//? if >=1.20.2 {
	private static PlayerSkin resolve(String username, String uuid) {
	//?} else {
	/*private static net.minecraft.resources.Identifier resolve(String username, String uuid) {
	*///?}
		Minecraft minecraft = Minecraft.getInstance();
		String safeName = username == null ? "Player" : username;
		UUID verifiedUuid = WaypointPlayerSkinUtil.parseUuidOrNull(uuid);
		UUID fallbackUuid = verifiedUuid != null ? verifiedUuid
			: UUID.nameUUIDFromBytes(("OfflinePlayer:" + safeName).getBytes(StandardCharsets.UTF_8));
		String cacheKey = safeName.toLowerCase(Locale.ROOT);
		// Optional profile/skin providers must not prevent a known face from drawing.
		//? if >=1.20.2 {
		PlayerSkin skin = CACHED_SKINS.get(cacheKey);
		//?} else {
		/*net.minecraft.resources.Identifier skin = CACHED_SKINS.get(cacheKey);
		*///?}
		try {
			UUID localUuid = WaypointPlayerSkinUtil.resolveLocalUuid(minecraft);
			boolean local = localUuid != null && SharingSkinProfiles.isLocal(safeName, verifiedUuid,
				new GameProfile(localUuid, minecraft.getUser().getName()));
			GameProfile localProfile = local ? SharingSkinProfiles.localProfile(minecraft, localUuid) : null;
			if (local) {
				verifiedUuid = localUuid;
				fallbackUuid = verifiedUuid;
			}
			PlayerInfo info = verifiedUuid != null && minecraft.getConnection() != null
				? minecraft.getConnection().getPlayerInfo(verifiedUuid) : null;
			if (info == null && minecraft.getConnection() != null) info = minecraft.getConnection().getPlayerInfo(safeName);
			if (info == null && minecraft.getConnection() != null) {
				for (PlayerInfo candidate : minecraft.getConnection().getOnlinePlayers()) {
					if (candidate.getProfile().name().equalsIgnoreCase(safeName)) {
						info = candidate;
						break;
					}
				}
			}
			UUID listedUuid = null;
			if (info != null) {
				//? if >=1.21.9 {
				listedUuid = info.getProfile().id();
				//?} else {
				/*listedUuid = info.getProfile().getId();
				*///?}
				if (listedUuid != null && listedUuid.version() != 3 && verifiedUuid == null)
					SharingPlayerIdentities.remember(safeName, listedUuid.toString());
			}
			UUID skinUuid = WaypointPlayerSkinUtil.remoteProfileUuid(verifiedUuid, listedUuid);
			//? if >=1.20.2 {
			PlayerSkin onlineSkin = info != null ? info.getSkin() : null;
			if (local && minecraft.player != null) onlineSkin = minecraft.player.getSkin();
			skin = WaypointPlayerSkinUtil.preferAvailableSkin(skin, onlineSkin, skinUuid, listedUuid);
			boolean placeholder = WaypointPlayerSkinUtil.isLikelyDefaultRemoteSkin(skin, skinUuid, minecraft)
				|| listedUuid != null && WaypointPlayerSkinUtil.isLikelyDefaultRemoteSkin(skin, listedUuid, minecraft);
			if (!placeholder) CACHED_SKINS.put(cacheKey, skin);
			GameProfile knownProfile = info != null ? info.getProfile() : null;
			if (local && SharingSkinProfiles.hasTextures(localProfile)) knownProfile = localProfile;
			if (placeholder && SharingSkinProfiles.hasTextures(knownProfile)) {
				loadKnownSkin(minecraft, knownProfile, cacheKey);
				PlayerSkin loaded = CACHED_SKINS.get(cacheKey);
				if (loaded != null) skin = loaded;
			} else if (placeholder && !(local && SharingSkinProfiles.localPending(localUuid))) {
			//?}
				if (skinUuid == null) {
					skinUuid = MinecraftProfileLookup.resolve(safeName);
					if (skinUuid != null) {
						SharingPlayerIdentities.remember(safeName, skinUuid.toString());
					}
				}
			//? if >=1.20.2 {
				if (skinUuid != null) {
					loadRemoteSkin(minecraft, skinUuid, safeName, cacheKey);
					PlayerSkin loaded = CACHED_SKINS.get(cacheKey);
					if (loaded != null) skin = loaded;
				}
			}
			if (skin == null) skin = DefaultPlayerSkin.get(fallbackUuid);
			//?} else {
			/*net.minecraft.resources.Identifier onlineSkin = info != null ? info.getSkinLocation() : null;
			if (onlineSkin != null) skin = onlineSkin;
			if (onlineSkin != null) CACHED_SKINS.put(cacheKey, onlineSkin);
			if (onlineSkin == null && !CACHED_SKINS.containsKey(cacheKey)) {
				skin = minecraft.getSkinManager().getInsecureSkinLocation(new com.mojang.authlib.GameProfile(fallbackUuid, safeName));
			}
			*///?}
		} catch (RuntimeException | LinkageError failure) {
			reportFailure(failure);
		}
		//? if >=1.20.2 {
		if (skin == null) skin = DefaultPlayerSkin.get(fallbackUuid);
		//?} else {
		/*if (skin == null) skin = DefaultPlayerSkin.getDefaultSkin(fallbackUuid);
		*///?}
		return skin;
	}

	private static void reportFailure(Throwable failure) {
		if (FAILURE_REPORTED.compareAndSet(false, true)) {
			com.wwaypoints.WaypointsMod.LOGGER.warn("Unable to resolve or render sharing player skin", failure);
		}
	}

	//? if >=1.20.2 {
	private static void loadKnownSkin(Minecraft minecraft, GameProfile profile, String cacheKey) {
		// Native lookup shares the tab/local player's in-flight texture request and disk cache.
		KNOWN_SKIN_LOADS.request(SharingSkinProfiles.id(profile), () -> {
		//? if >=1.21.9 {
		return minecraft.getSkinManager().get(profile).thenApply(result -> result.orElse(null));
		//?} else if >=1.21.4 {
		/*return minecraft.getSkinManager().getOrLoad(profile).thenApply(result -> result.orElse(null));
		*///?} else {
		/*return minecraft.getSkinManager().getOrLoad(profile);
		*///?}
		}, skin -> CACHED_SKINS.put(cacheKey, skin), SharePlayerFace::reportFailure);
	}

	private static void loadRemoteSkin(Minecraft minecraft, UUID uuid, String username, String cacheKey) {
		REMOTE_SKIN_LOADS.request(uuid, () -> {
		//? if >=1.21.9 {
		return java.util.concurrent.CompletableFuture
			.supplyAsync(() -> minecraft.services().sessionService().fetchProfile(uuid, true))
			.thenCompose(result -> result != null
				? minecraft.getSkinManager().get(result.profile())
				: java.util.concurrent.CompletableFuture.completedFuture(java.util.Optional.empty()))
			.thenApply(result -> result.orElse(null));
		//?} else if >=1.21.4 {
		/*return minecraft.getSkinManager().getOrLoad(new GameProfile(uuid, username))
			.thenApply(result -> result.orElse(null));
		*///?} else {
		/*return minecraft.getSkinManager().getOrLoad(new GameProfile(uuid, username));
		*///?}
		}, skin -> CACHED_SKINS.put(cacheKey, skin), SharePlayerFace::reportFailure);
	}
	//?}
}
