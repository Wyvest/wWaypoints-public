package com.wwaypoints.client.skin;

import com.mojang.blaze3d.platform.NativeImage;
import com.wwaypoints.client.compat.CompatId;
import com.wwaypoints.client.compat.GuiCompat;
import com.wwaypoints.client.compat.TextureCompat;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;
//? if >=1.21.9 {
import net.minecraft.world.entity.player.PlayerSkin;
//?} else if >=1.20.2 {
/*import net.minecraft.client.resources.PlayerSkin;
*///?}

/** Public cosmetic textures only. Never supplies account identity or permission evidence. */
public final class PlayerSkinPreview {
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    private static final SkinPreviewCache<Texture> CACHE = new SkinPreviewCache<>(128, 8,
        PlayerSkinPreview::download, Texture::close, System::nanoTime);
    private static final String SKIN_URL = "https://mc-heads.net/skin/";
    private static long nextId;

    private PlayerSkinPreview() { }

    static String key(String username, UUID uuid) {
        if (uuid != null && uuid.version() != 3) return uuid.toString();
        return username != null && username.matches("[A-Za-z0-9_]{3,16}")
            ? username.toLowerCase(Locale.ROOT) : null;
    }

    public static boolean cached(String username, UUID uuid) {
        String key = key(username, uuid);
        return key != null && CACHE.peek(key) != null;
    }

    public static void preload(String username, UUID uuid) {
        String key = key(username, uuid);
        if (key != null) CACHE.get(key);
    }

    public static boolean fallbackReady(String username, UUID uuid) {
        String key = key(username, uuid);
        return key == null || CACHE.fallbackReady(key);
    }

    public static boolean renderFace(GuiGraphics graphics, String username, UUID uuid, int x, int y, int size) {
        String key = key(username, uuid);
        Texture texture = key == null ? null : CACHE.get(key);
        if (texture == null) return false;
        Identifier id = texture.id();
        GuiCompat.blit(graphics, id, x, y, 8, 8, size, size, 8, 8, 64, texture.height);
        GuiCompat.blit(graphics, id, x, y, 40, 8, size, size, 8, 8, 64, texture.height);
        return true;
    }

    //? if >=1.21.9 {
    /** The loaded preview as a downloadable texture, for UIs that decode the PNG; null until ready. */
    public static net.minecraft.core.ClientAsset.DownloadedTexture readyTexture(String username, UUID uuid) {
        String key = key(username, uuid);
        Texture texture = key == null ? null : CACHE.get(key);
        return texture == null ? null : new net.minecraft.core.ClientAsset.DownloadedTexture(texture.id(), SKIN_URL + key);
    }
    //?}

    //? if >=1.20.2 {
    /** Retain vanilla model/cape/elytra metadata; a CDN body is cosmetic, not signed evidence. */
    public static PlayerSkin withBody(PlayerSkin original, String username, UUID uuid, com.mojang.authlib.GameProfile profile) {
        if (uuid == null) return original;
        var vanillaDefault = net.minecraft.client.resources.DefaultPlayerSkin.get(uuid);
        //? if >=1.21.9 {
        if (!original.body().texturePath().equals(vanillaDefault.body().texturePath())) return original;
        //?} else {
        /*if (!original.texture().equals(vanillaDefault.texture())) return original;
        *///?}
        String key = key(username, uuid);
        Texture texture = key == null ? null : CACHE.get(key);
        String modelName = SkinPreviewModel.fromProfile(profile);
        // Vanilla normalizes legacy 64x32 bodies. Let its loader retain that responsibility.
        if (texture == null || texture.height != 64 || modelName == null) return original;
        //? if >=1.21.9 {
        return new PlayerSkin(new net.minecraft.core.ClientAsset.DownloadedTexture(texture.id(),
            SKIN_URL + key), original.cape(), original.elytra(),
            net.minecraft.world.entity.player.PlayerModelType.byLegacyServicesName(modelName), false);
        //?} else {
        /*return new PlayerSkin(texture.id(), SKIN_URL + key,
            original.capeTexture(), original.elytraTexture(), PlayerSkin.Model.byName(modelName), false);
        *///?}
    }
    //?} else {
    /*public static Identifier withBody(Identifier original, String username, UUID uuid, com.mojang.authlib.GameProfile profile) {
        if (uuid == null || !original.equals(net.minecraft.client.resources.DefaultPlayerSkin.getDefaultSkin(uuid))) return original;
        String key = key(username, uuid);
        Texture texture = key == null ? null : CACHE.get(key);
        return texture == null || texture.height != 64 || SkinPreviewModel.fromProfile(profile) == null ? original : texture.id();
    }
    *///?}

    public static String modelName(com.mojang.authlib.GameProfile profile, String fallback) {
        String model = SkinPreviewModel.fromProfile(profile);
        return model == null ? fallback : model;
    }

    private static CompletableFuture<Texture> download(String key) {
        HttpRequest request = HttpRequest.newBuilder(URI.create(SKIN_URL + key))
            .timeout(Duration.ofSeconds(2)).build();
        return HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofByteArray())
            .orTimeout(3, java.util.concurrent.TimeUnit.SECONDS).thenApplyAsync(response -> {
            if (response.statusCode() != 200) throw new IllegalStateException("Skin preview unavailable");
            byte[] png = response.body();
            validatePng(png);
            try {
                NativeImage image = NativeImage.read(png);
                int[] face = new int[128];
                int index = 0;
                for (int left : new int[]{8, 40})
                    for (int y = 8; y < 16; y++)
                        for (int x = left; x < left + 8; x++) face[index++] = TextureCompat.getPixelArgb(image, x, y);
                if (SkinPreviewFallback.matches(face)) {
                    image.close();
                    throw new IllegalStateException("Provider returned a default face; use official lookup");
                }
                return new Texture(image);
            }
            catch (java.io.IOException error) { throw new java.util.concurrent.CompletionException(error); }
        });
    }

    static void validatePng(byte[] png) {
        if (png == null || png.length < 33 || png.length > 65_536
            || ByteBuffer.wrap(png).getLong() != 0x89504E470D0A1A0AL
            || ByteBuffer.wrap(png, 8, 8).getLong() != 0x0000000D49484452L)
            throw new IllegalArgumentException("Invalid skin preview PNG");
        int width = ByteBuffer.wrap(png, 16, 4).getInt();
        int height = ByteBuffer.wrap(png, 20, 4).getInt();
        if (width != 64 || height != 64 && height != 32)
            throw new IllegalArgumentException("Invalid skin preview dimensions");
    }

    private static final class Texture {
        private NativeImage image;
        private Identifier id;
        private final int height;
        Texture(NativeImage image) { this.image = image; height = image.getHeight(); }
        Identifier id() {
            if (id == null) {
                id = CompatId.of("wwaypoints", "dynamic/player_skin_preview/" + nextId++);
                Minecraft.getInstance().getTextureManager().register(id,
                    TextureCompat.dynamic(() -> "Player skin preview", image));
                image = null;
            }
            return id;
        }
        void close() {
            Minecraft.getInstance().execute(() -> {
                if (id != null) Minecraft.getInstance().getTextureManager().release(id);
                else if (image != null) image.close();
            });
        }
    }
}
