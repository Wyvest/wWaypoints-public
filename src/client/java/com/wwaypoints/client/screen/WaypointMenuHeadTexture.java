package com.wwaypoints.client.screen;

import com.mojang.blaze3d.platform.NativeImage;
import com.wwaypoints.WaypointsMod;
import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** Downloads the fixed wSmoothie menu head once; callers render W until it is ready. */
final class WaypointMenuHeadTexture {
	private static final URI HEAD_URI = URI.create("https://api.mcheads.org/head/wSmoothie/256");
	private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("wwaypoints", "menu/wsmoothie_head");
	private static final int MAX_IMAGE_BYTES = 2 * 1024 * 1024;
	private static final AtomicBoolean REQUESTED = new AtomicBoolean();
	private static final HttpClient HTTP = HttpClient.newBuilder()
		.connectTimeout(Duration.ofSeconds(4))
		.followRedirects(HttpClient.Redirect.NORMAL)
		.build();
	private static volatile boolean ready;

	private WaypointMenuHeadTexture() {}

	static Identifier texture() {
		return ready ? TEXTURE : null;
	}

	static void request(Minecraft minecraft) {
		if (minecraft == null || !REQUESTED.compareAndSet(false, true)) return;
		HttpRequest request = HttpRequest.newBuilder(HEAD_URI)
			.timeout(Duration.ofSeconds(8))
			.header("User-Agent", "wWaypoints menu shortcut")
			.GET()
			.build();
		HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofByteArray())
			.thenAccept(response -> accept(minecraft, response))
			.exceptionally(failure -> {
				WaypointsMod.LOGGER.debug("Using W fallback because the wWaypoints menu head was unavailable", failure);
				return null;
			});
	}

	private static void accept(Minecraft minecraft, HttpResponse<byte[]> response) {
		byte[] body = response.body();
		if (response.statusCode() != 200 || body == null || body.length == 0 || body.length > MAX_IMAGE_BYTES) {
			WaypointsMod.LOGGER.debug("Using W fallback for wWaypoints menu head; HTTP status={}", response.statusCode());
			return;
		}
		try {
			NativeImage image = NativeImage.read(new ByteArrayInputStream(body));
			minecraft.execute(() -> register(minecraft, image));
		} catch (Exception failure) {
			WaypointsMod.LOGGER.debug("Using W fallback because the wWaypoints menu head could not be decoded", failure);
		}
	}

	private static void register(Minecraft minecraft, NativeImage image) {
		try {
			minecraft.getTextureManager().register(TEXTURE,
				new DynamicTexture(() -> "wWaypoints menu head", image));
			ready = true;
		} catch (Throwable failure) {
			image.close();
			WaypointsMod.LOGGER.debug("Using W fallback because the wWaypoints menu head could not be registered", failure);
		}
	}
}
