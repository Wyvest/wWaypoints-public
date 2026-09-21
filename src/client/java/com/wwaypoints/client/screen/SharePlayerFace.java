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
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Uses the same player skin lookup for sharing selection and party membership. */
final class SharePlayerFace {
	private static final java.util.concurrent.atomic.AtomicBoolean FAILURE_REPORTED = new java.util.concurrent.atomic.AtomicBoolean();
	//? if >=1.20.2 {
	private static final Map<String, PlayerSkin> CACHED_SKINS = new ConcurrentHashMap<>();
	private static final Set<UUID> REMOTE_SKIN_LOADS = ConcurrentHashMap.newKeySet();
	//?} else {
	/*private static final Map<String, net.minecraft.resources.Identifier> CACHED_SKINS = new ConcurrentHashMap<>();
	*///?}
	private SharePlayerFace() { }

	static void render(GuiGraphics graphics, String username, int x, int y, int size) {
		render(graphics, username, SharingPlayerIdentities.uuid(username), x, y, size);
	}

	static void render(GuiGraphics graphics, String username, String uuid, int x, int y, int size) {
		Minecraft minecraft = Minecraft.getInstance();
		String safeName = username == null ? "Player" : username;
		UUID verifiedUuid = WaypointPlayerSkinUtil.parseUuidOrNull(uuid);
		UUID fallbackUuid = verifiedUuid != null ? verifiedUuid
			: UUID.nameUUIDFromBytes(("OfflinePlayer:" + safeName).getBytes(StandardCharsets.UTF_8));
		String cacheKey = safeName.toLowerCase(Locale.ROOT);
		try {
			PlayerInfo info = minecraft.getConnection() != null ? minecraft.getConnection().getPlayerInfo(safeName) : null;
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
				if (listedUuid != null) SharingPlayerIdentities.remember(safeName, listedUuid.toString());
			}
			UUID skinUuid = verifiedUuid != null ? verifiedUuid : listedUuid;
			if (skinUuid == null) {
				skinUuid = MinecraftProfileLookup.resolve(safeName);
				if (skinUuid != null) {
					SharingPlayerIdentities.remember(safeName, skinUuid.toString());
				}
			}
			//? if >=1.20.2 {
			PlayerSkin skin = info != null ? info.getSkin() : CACHED_SKINS.get(cacheKey);
			boolean placeholder = WaypointPlayerSkinUtil.isLikelyDefaultRemoteSkin(skin, skinUuid, minecraft);
			if (info != null && !placeholder) CACHED_SKINS.put(cacheKey, skin);
			if ((skin == null || placeholder) && skinUuid != null) {
				loadRemoteSkin(minecraft, skinUuid, safeName, cacheKey);
				PlayerSkin loaded = CACHED_SKINS.get(cacheKey);
				if (loaded != null) skin = loaded;
			}
			if (skin == null) skin = DefaultPlayerSkin.get(fallbackUuid);
			PlayerFaceRenderer.draw(graphics, skin, x, y, size);
			//?} else {
			/*net.minecraft.resources.Identifier skin = info != null ? info.getSkinLocation() : CACHED_SKINS.get(cacheKey);
			if (info != null) CACHED_SKINS.put(cacheKey, skin);
			if (skin == null) skin = minecraft.getSkinManager().getInsecureSkinLocation(new com.mojang.authlib.GameProfile(fallbackUuid, username));
			PlayerFaceRenderer.draw(graphics, skin, x, y, size);
			*///?}
		} catch (Throwable failure) {
			// A custom client may replace the skin pipeline. Keep the first failure
			// actionable without writing a stack trace for every member every frame.
			if (FAILURE_REPORTED.compareAndSet(false, true)) {
				com.wwaypoints.WaypointsMod.LOGGER.warn("Unable to render sharing player skin", failure);
			}
			graphics.fill(x, y, x + size, y + size, 0xFF344556);
		}
	}

	//? if >=1.20.2 {
	private static void loadRemoteSkin(Minecraft minecraft, UUID uuid, String username, String cacheKey) {
		if (!REMOTE_SKIN_LOADS.add(uuid)) return;
		GameProfile profile = new GameProfile(uuid, username);
		//? if >=1.21.9 {
		java.util.concurrent.CompletableFuture
			.supplyAsync(() -> minecraft.services().sessionService().fetchProfile(uuid, true))
			.thenCompose(result -> result != null
				? minecraft.getSkinManager().get(result.profile())
				: java.util.concurrent.CompletableFuture.completedFuture(java.util.Optional.empty()))
			.whenComplete((result, error) -> {
			if (error == null) result.ifPresent(skin -> CACHED_SKINS.put(cacheKey, skin));
			REMOTE_SKIN_LOADS.remove(uuid);
		});
		//?} else if >=1.21.4 {
		/*minecraft.getSkinManager().getOrLoad(profile).whenComplete((skin, error) -> {
			if (error == null) skin.ifPresent(loaded -> CACHED_SKINS.put(cacheKey, loaded));
			REMOTE_SKIN_LOADS.remove(uuid);
		});
		*///?} else {
		/*minecraft.getSkinManager().getOrLoad(profile).whenComplete((skin, error) -> {
			if (error == null && skin != null) CACHED_SKINS.put(cacheKey, skin);
			REMOTE_SKIN_LOADS.remove(uuid);
		});
		*///?}
	}
	//?}
}
