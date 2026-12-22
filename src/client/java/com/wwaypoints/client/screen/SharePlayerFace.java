package com.wwaypoints.client.screen;

import com.mojang.authlib.GameProfile;
import com.wwaypoints.client.sharing.SharingPlayerIdentities;
import com.wwaypoints.client.skin.PlayerSkinPreview;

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
			.forEach(username -> {
				resolve(username, SharingPlayerIdentities.uuid(username), false);
				if (!nativeCached(username, SharingPlayerIdentities.uuid(username))) PlayerSkinPreview.preload(username, previewUuid(username, SharingPlayerIdentities.uuid(username)));
			});
	}

	static boolean cached(String username) {
		return nativeCached(username, SharingPlayerIdentities.uuid(username)) || PlayerSkinPreview.cached(username, previewUuid(username, SharingPlayerIdentities.uuid(username)));
	}

	private static boolean nativeCached(String username, String uuid) {
		UUID local = WaypointPlayerSkinUtil.resolveLocalUuid(Minecraft.getInstance());
		boolean account = local != null && (local.equals(WaypointPlayerSkinUtil.parseUuidOrNull(uuid))
			|| username.equalsIgnoreCase(Minecraft.getInstance().getUser().getName()));
		return CACHED_SKINS.containsKey(SharingSkinProfiles.skinCacheKey(username, account ? local : null));
	}

	private static UUID previewUuid(String username, String uuid) {
		return username != null && username.equalsIgnoreCase(Minecraft.getInstance().getUser().getName())
			? WaypointPlayerSkinUtil.resolveLocalUuid(Minecraft.getInstance()) : WaypointPlayerSkinUtil.parseUuidOrNull(uuid);
	}

	static void render(GuiGraphics graphics, String username, int x, int y, int size) {
		render(graphics, username, SharingPlayerIdentities.uuid(username), x, y, size);
	}

	static void render(GuiGraphics graphics, String username, String uuid, int x, int y, int size) {
		try {
			var skin = faceSkin(username, uuid, previewUuid -> PlayerSkinPreview.renderFace(graphics, username, previewUuid, x, y, size));
			if (skin != null) PlayerFaceRenderer.draw(graphics, skin, x, y, size);
		} catch (RuntimeException | LinkageError failure) {
			reportFailure(failure);
			graphics.fill(x, y, x + size, y + size, 0xFF344556);
		}
	}

	/** Where a skin PNG can be read: its download {@code url}, or a game {@code resource} for default skins. */
	record FaceSource(String url, net.minecraft.resources.Identifier resource) { }

	//? if >=1.20.2 {
	/**
	 * The skin texture {@link #render} would draw, for the native windows that decode the PNG
	 * themselves: the public preview, a resolved real skin, or the default skin. A server's
	 * default (for example a nick) is replaced exactly as in classic. Null if lookup failed.
	 */
	static FaceSource faceTexture(String username, String uuid) {
		try {
			String[] preview = new String[1];
			var skin = faceSkin(username, uuid, previewUuid -> (preview[0] = PlayerSkinPreview.readyUrl(username, previewUuid)) != null);
			if (skin == null) return preview[0] != null ? new FaceSource(preview[0], null) : null;
			//? if >=1.21.9 {
			return skin.body() instanceof net.minecraft.core.ClientAsset.DownloadedTexture downloaded
				? new FaceSource(downloaded.url(), null) : new FaceSource(null, skin.body().texturePath());
			//?} else {
			/*return skin.textureUrl() != null ? new FaceSource(skin.textureUrl(), null) : new FaceSource(null, skin.texture());
			*///?}
		} catch (RuntimeException | LinkageError failure) {
			reportFailure(failure);
			return null;
		}
	}
	//?}

	/** Classic's face choice. Returns null when {@code preview} accepted the public preview instead. */
	//? if >=1.20.2 {
	private static PlayerSkin faceSkin(String username, String uuid, java.util.function.Predicate<UUID> preview) {
	//?} else {
	/*private static net.minecraft.resources.Identifier faceSkin(String username, String uuid, java.util.function.Predicate<UUID> preview) {
	*///?}
		var skin = resolve(username, uuid, false);
		if (username != null && !nativeCached(username, uuid)) {
			UUID previewUuid = previewUuid(username, uuid);
			if (preview.test(previewUuid)) return null;
			if (PlayerSkinPreview.fallbackReady(username, previewUuid)) skin = resolve(username, uuid, true);
		}
		return skin;
	}

	//? if >=1.20.2 {
	private static PlayerSkin resolve(String username, String uuid, boolean allowRemote) {
	//?} else {
	/*private static net.minecraft.resources.Identifier resolve(String username, String uuid, boolean allowRemote) {
	*///?}
		Minecraft minecraft = Minecraft.getInstance();
		String safeName = username == null ? "Player" : username;
		UUID verifiedUuid = WaypointPlayerSkinUtil.parseUuidOrNull(uuid);
		UUID fallbackUuid = verifiedUuid != null ? verifiedUuid
			: UUID.nameUUIDFromBytes(("OfflinePlayer:" + safeName).getBytes(StandardCharsets.UTF_8));
		// Optional profile/skin providers must not prevent a known face from drawing.
		//? if >=1.20.2 {
		PlayerSkin skin = null;
		//?} else {
		/*net.minecraft.resources.Identifier skin = null;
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
			String cacheKey = SharingSkinProfiles.skinCacheKey(safeName, local ? localUuid : null);
			skin = CACHED_SKINS.get(cacheKey);
			PlayerInfo info = !local && verifiedUuid != null && minecraft.getConnection() != null
				? minecraft.getConnection().getPlayerInfo(verifiedUuid) : null;
			if (!local && info == null && minecraft.getConnection() != null) info = minecraft.getConnection().getPlayerInfo(safeName);
			if (!local && info == null && minecraft.getConnection() != null) {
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
			GameProfile knownProfile = SharingSkinProfiles.portraitProfile(local, localProfile, info != null ? info.getProfile() : null);
			//? if >=1.20.2 {
			PlayerSkin onlineSkin = info != null ? info.getSkin() : null;
			skin = WaypointPlayerSkinUtil.preferAvailableSkin(skin, onlineSkin, skinUuid, listedUuid);
			boolean placeholder = WaypointPlayerSkinUtil.isLikelyDefaultRemoteSkin(skin, skinUuid, minecraft)
				|| listedUuid != null && WaypointPlayerSkinUtil.isLikelyDefaultRemoteSkin(skin, listedUuid, minecraft);
			if (!placeholder) CACHED_SKINS.put(cacheKey, skin);
			if (placeholder && SharingSkinProfiles.hasTextures(knownProfile)) {
				loadKnownSkin(minecraft, knownProfile, cacheKey);
				PlayerSkin loaded = CACHED_SKINS.get(cacheKey);
				if (loaded != null) skin = loaded;
			} else if (placeholder && allowRemote && !(local && SharingSkinProfiles.localPending(localUuid))) {
			//?}
				if (allowRemote && skinUuid == null) {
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
				if (SharingSkinProfiles.hasTextures(knownProfile)) {
					skin = minecraft.getSkinManager().getInsecureSkinLocation(knownProfile);
					CACHED_SKINS.put(cacheKey, skin);
				} else if (!local && allowRemote) {
					skin = minecraft.getSkinManager().getInsecureSkinLocation(new GameProfile(fallbackUuid, safeName));
				}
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
