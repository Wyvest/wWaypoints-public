package com.wwaypoints.client.compat;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;
//? if <26.4
import net.minecraft.client.renderer.texture.DynamicTexture;

import java.util.function.Supplier;

/** Texture construction and pixel writes that changed after 1.21.4. */
public final class TextureCompat {
	private TextureCompat() {
	}

	public static void register(TextureManager manager, Identifier id, Supplier<String> description, NativeImage image) {
		//? if >=26.4 {
		/*// The manager can request the image again after a resource reload.
		int width = image.getWidth(), height = image.getHeight();
		int[] pixels;
		try (image) {
			pixels = image.getPixelsABGR();
		}
		manager.registerProvider(id, new net.minecraft.client.renderer.texture.TextureProvider2d() {
			@Override
			public net.minecraft.client.renderer.texture.TextureContents prepareState(
				net.minecraft.server.packs.resources.ResourceManager resources, Identifier location) {
				NativeImage copy = new NativeImage(width, height, false);
				copy.getPixelBytes().asIntBuffer().put(pixels);
				return new net.minecraft.client.renderer.texture.TextureContents(copy, null);
			}
		});
		*///?} else {
		//? if >=1.21.5 {
		manager.register(id, new DynamicTexture(description, image));
		//?} else {
		/*manager.register(id, new DynamicTexture(image));
		*///?}
		//?}
	}

	public static void setPixelAbgr(NativeImage image, int x, int y, int abgr) {
		//? if >=1.21.5 {
		image.setPixelABGR(x, y, abgr);
		//?} else if >=1.21.2 {
		/*image.setPixel(x, y, abgrToArgb(abgr));
		*///?} else {
		/*image.setPixelRGBA(x, y, abgr);
		*///?}
	}

	public static int getPixelArgb(NativeImage image, int x, int y) {
		//? if >=1.21.2 {
		return image.getPixel(x, y);
		//?} else {
		/*return abgrToArgb(image.getPixelRGBA(x, y));
		*///?}
	}

	private static int abgrToArgb(int abgr) {
		return (abgr & 0xFF00FF00) | ((abgr & 0x000000FF) << 16) | ((abgr >>> 16) & 0xFF);
	}
}
