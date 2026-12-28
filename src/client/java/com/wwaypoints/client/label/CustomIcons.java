package com.wwaypoints.client.label;

import com.wwaypoints.client.compat.TextureCompat;

import com.mojang.blaze3d.platform.NativeImage;
import com.wwaypoints.client.ModPaths;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static com.wwaypoints.client.label.GifFrames.DEFAULT_GIF_DELAY_MS;
import static com.wwaypoints.client.label.GifFrames.MIN_FRAME_DELAY_MS;

import javax.imageio.ImageIO;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Loads user-supplied images from {@link ModPaths#customIconsDir()} as
 * textures registered with the texture manager. STB
 * ({@link NativeImage#read(InputStream)}) handles PNG/JPG/BMP/TGA. GIFs are
 * decoded via {@code javax.imageio} so all frames + per-frame delays survive,
 * giving us animated playback.
 */
@Environment(EnvType.CLIENT)
public final class CustomIcons {
	private static final Logger LOGGER = LoggerFactory.getLogger("wwaypoints");
	private static final String NAMESPACE = "wwaypoints-custom";
	private static final int CACHE_MAX = 64;

	private static final Map<String, CustomIcons.Entry> CACHE = new LinkedHashMap<>(CACHE_MAX, 0.75F, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<String, CustomIcons.Entry> eldest) {
			if (size() > CACHE_MAX) {
				closeEntry(eldest.getValue());
				return true;
			}
			return false;
		}
	};

	private static final FailedIcons FAILED = new FailedIcons();
	private static final Map<String, Optional<URI>> URIS = new HashMap<>();

	private CustomIcons() {
	}

	public static List<String> listAvailable() {
		Path dir = ModPaths.ensureCustomIconsDir();
		List<String> out = new ArrayList<>();
		try (Stream<Path> stream = Files.list(dir)) {
			stream
				.filter(Files::isRegularFile)
				.map(p -> p.getFileName().toString())
				.filter(CustomIconFiles::isSupportedImageName)
				.sorted(String.CASE_INSENSITIVE_ORDER)
				.forEach(out::add);
		} catch (IOException e) {
			LOGGER.warn("Failed to list Custom Icons directory {}", dir, e);
		}
		return out;
	}

	/** Resolves a filename to a registered Identifier; null if missing/unsupported. Animated GIFs return the current frame's id. */
	public static Identifier resolve(String filename) {
		Entry entry = entryFor(filename);
		if (entry == null) {
			return null;
		}
		return entry.frameAt(System.currentTimeMillis()).id;
	}

	/** Returns the current frame's pixel dimensions; null if not loaded. */
	public static int[] pixelSize(String filename) {
		Entry entry = entryFor(filename);
		if (entry == null) return null;
		Frame f = entry.frameAt(System.currentTimeMillis());
		return new int[]{f.width, f.height};
	}

	/** Location of the image file, for code that cannot use the registered texture; null if missing/unsupported. Cached until invalidated. */
	public static URI uri(String filename) {
		if (!CustomIconFiles.isLocalImageFilename(filename)) return null;
		Optional<URI> uri = URIS.get(filename);
		if (uri == null) {
			uri = Optional.ofNullable(findUri(filename));
			URIS.put(filename, uri);
		}
		return uri.orElse(null);
	}

	private static URI findUri(String filename) {
		String bundledPath = CustomIconFiles.bundledPath(filename);
		if (bundledPath != null) {
			URL resource = CustomIcons.class.getClassLoader().getResource(bundledPath);
			return resource == null ? null : URI.create(resource.toString());
		}
		return entryFor(filename) != null ? ModPaths.customIconsDir().resolve(filename).toUri() : null;
	}

	public static void invalidate(String filename) {
		if (filename == null) return;
		FAILED.remove(filename);
		URIS.remove(filename);
		Entry e = CACHE.remove(filename);
		if (e != null) {
			closeEntry(e);
		}
	}

	public static void invalidateAll() {
		for (Entry e : CACHE.values()) {
			closeEntry(e);
		}
		CACHE.clear();
		FAILED.clear();
		URIS.clear();
	}

	private static Entry entryFor(String filename) {
		if (!CustomIconFiles.isLocalImageFilename(filename)) {
			return null;
		}
		String cacheKey = filename;
		String bundledPath = CustomIconFiles.bundledPath(filename);
		if (bundledPath != null) {
			Entry cached = CACHE.get(cacheKey);
			if (cached != null && cached.lastModified == -1L) {
				return cached;
			}
			if (cached != null) {
				closeEntry(cached);
				CACHE.remove(cacheKey);
			}
			Entry loaded = loadBundled(cacheKey, bundledPath);
			if (loaded != null) {
				CACHE.put(cacheKey, loaded);
			}
			return loaded;
		}
		Path file = ModPaths.customIconsDir().resolve(filename);
		if (!Files.isRegularFile(file)) {
			invalidate(cacheKey);
			return null;
		}
		long lastModified;
		try {
			lastModified = Files.getLastModifiedTime(file).toMillis();
		} catch (IOException e) {
			lastModified = 0L;
		}
		Entry cached = CACHE.get(cacheKey);
		if (cached != null && cached.lastModified == lastModified) {
			return cached;
		}
		if (cached != null) {
			closeEntry(cached);
			CACHE.remove(cacheKey);
		}
		if (FAILED.contains(cacheKey, lastModified)) {
			return null;
		}
		Entry loaded = load(cacheKey, file, lastModified);
		if (loaded == null) {
			return null;
		}
		CACHE.put(cacheKey, loaded);
		return loaded;
	}

	private static Entry loadBundled(String filename, String resourcePath) {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.getTextureManager() == null) {
			return null;
		}
		try (InputStream in = CustomIcons.class.getClassLoader().getResourceAsStream(resourcePath)) {
			if (in == null) {
				return null;
			}
			NativeImage image = NativeImage.read(in);
			Frame f = registerFrame(mc, filename, 0, image, DEFAULT_GIF_DELAY_MS);
			return new Entry(List.of(f), -1L);
		} catch (IOException | UnsupportedOperationException e) {
			LOGGER.warn("Failed to load bundled custom icon {}", filename, e);
			return null;
		}
	}

	/** Null when unreadable; that is remembered, so the file is not decoded again until it changes or Refresh. */
	private static Entry load(String filename, Path file, long lastModified) {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.getTextureManager() == null) {
			return null;
		}
		String ext = CustomIconFiles.extension(filename);
		try {
			if ("gif".equals(ext)) {
				List<Frame> frames = loadGif(mc, filename, file);
				if (!frames.isEmpty()) {
					return new Entry(frames, lastModified);
				}
			} else {
				try (InputStream in = Files.newInputStream(file)) {
					NativeImage image = NativeImage.read(in);
					Frame f = registerFrame(mc, filename, 0, image, DEFAULT_GIF_DELAY_MS);
					return new Entry(List.of(f), lastModified);
				} catch (IOException | UnsupportedOperationException primary) {
					BufferedImage buffered = ImageIO.read(file.toFile());
					if (buffered != null) {
						Frame f = registerFrame(mc, filename, 0, bufferedToNative(buffered), DEFAULT_GIF_DELAY_MS);
						return new Entry(List.of(f), lastModified);
					}
					LOGGER.warn("Could not decode custom icon {}", filename, primary);
				}
			}
		} catch (IOException | RuntimeException e) {
			// ImageIO reports some damaged files with unchecked exceptions.
			LOGGER.warn("Failed to load custom icon {}", filename, e);
		}
		FAILED.add(filename, lastModified);
		return null;
	}

	private static List<Frame> loadGif(Minecraft mc, String filename, Path file) throws IOException {
		try (ImageInputStream stream = ImageIO.createImageInputStream(file.toFile())) {
			return GifFrames.load(stream, (index, image, delayMs) ->
				registerFrame(mc, filename, index, bufferedToNative(image), delayMs), CustomIcons::release);
		}
	}

	private static Frame registerFrame(Minecraft mc, String filename, int frameIdx, NativeImage image, int delayMs) {
		Identifier id = com.wwaypoints.client.compat.CompatId.of(NAMESPACE, CustomIconFiles.texturePath(filename, frameIdx));
		int width = image.getWidth(), height = image.getHeight();
		TextureCompat.register(mc.getTextureManager(), id, () -> "wwaypoints custom icon: " + filename + "#" + frameIdx, image);
		return new Frame(id, width, height, delayMs);
	}

	private static NativeImage bufferedToNative(BufferedImage src) {
		int w = src.getWidth();
		int h = src.getHeight();
		NativeImage out = new NativeImage(w, h, false);
		int[] argb = new int[w * h];
		src.getRGB(0, 0, w, h, argb, 0, w);
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int p = argb[y * w + x];
				int a = (p >>> 24) & 0xFF;
				int r = (p >>> 16) & 0xFF;
				int g = (p >>> 8) & 0xFF;
				int b = p & 0xFF;
				TextureCompat.setPixelAbgr(out, x, y, (a << 24) | (b << 16) | (g << 8) | r);
			}
		}
		return out;
	}

	private static void closeEntry(Entry e) {
		if (e == null) return;
		e.frames.forEach(CustomIcons::release);
	}

	private static void release(Frame frame) {
		try {
			Minecraft.getInstance().getTextureManager().release(frame.id);
		} catch (Throwable ignored) {
		}
	}

	private static final class Frame {
		final Identifier id;
		final int width;
		final int height;
		final int delayMs;

		Frame(Identifier id, int width, int height, int delayMs) {
			this.id = id;
			this.width = width;
			this.height = height;
			this.delayMs = delayMs;
		}
	}

	private static final class Entry {
		final List<Frame> frames;
		final int totalDurationMs;
		final long lastModified;

		Entry(List<Frame> frames, long lastModified) {
			this.frames = frames;
			int total = 0;
			for (Frame f : frames) total += Math.max(MIN_FRAME_DELAY_MS, f.delayMs);
			this.totalDurationMs = Math.max(MIN_FRAME_DELAY_MS, total);
			this.lastModified = lastModified;
		}

		Frame frameAt(long now) {
			if (frames.size() == 1) return frames.get(0);
			int t = (int) Math.floorMod(now, totalDurationMs);
			int acc = 0;
			for (Frame f : frames) {
				acc += Math.max(MIN_FRAME_DELAY_MS, f.delayMs);
				if (t < acc) return f;
			}
			return frames.get(frames.size() - 1);
		}
	}
}
