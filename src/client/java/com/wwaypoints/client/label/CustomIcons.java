package com.wwaypoints.client.label;

import com.wwaypoints.client.compat.TextureCompat;

import com.mojang.blaze3d.platform.NativeImage;
import com.wwaypoints.client.ModPaths;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageInputStream;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Loads user-supplied images from {@link ModPaths#customIconsDir()} as
 * {@link DynamicTexture}s registered with the texture manager. STB
 * ({@link NativeImage#read(InputStream)}) handles PNG/JPG/BMP/TGA. GIFs are
 * decoded via {@code javax.imageio} so all frames + per-frame delays survive,
 * giving us animated playback.
 */
@Environment(EnvType.CLIENT)
public final class CustomIcons {
	private static final Logger LOGGER = LoggerFactory.getLogger("wwaypoints");
	private static final String NAMESPACE = "wwaypoints-custom";
	private static final int CACHE_MAX = 64;
	private static final Map<String, String> BUNDLED_CUSTOM_ICONS = Map.of(
		"autopick.png", "assets/wwaypoints/textures/gui/icons/autopick.png",
		"supply_drop.png", "assets/wwaypoints/textures/gui/icons/supply_drop.png"
	);
	/** Some encoders write a 0 ms delay; browsers normalise tiny delays to 100 ms. */
	private static final int MIN_FRAME_DELAY_MS = 20;
	private static final int DEFAULT_GIF_DELAY_MS = 100;

	private static final Map<String, CustomIcons.Entry> PREVIEWS = new LinkedHashMap<>();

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

	private CustomIcons() {
	}

    /** Render-thread-only, already-validated request image. Does not create a local user file. */
    public static String previewImage(byte[] original) throws IOException {
        if (original == null || original.length > 40 * 1024 || PREVIEWS.size() >= 64) throw new IOException("Preview image capacity exceeded.");
        String name = "share-preview-" + java.util.UUID.randomUUID() + ".png";
        Minecraft mc = Minecraft.getInstance();
        NativeImage image;
        try { image = NativeImage.read(new java.io.ByteArrayInputStream(original)); }
        catch (IOException unsupported) {
            BufferedImage buffered = ImageIO.read(new java.io.ByteArrayInputStream(original));
            if (buffered == null) throw unsupported;
            image = bufferedToNative(buffered);
        }
        Frame frame = registerFrame(mc, name, 0, image, DEFAULT_GIF_DELAY_MS);
        PREVIEWS.put(name, new Entry(List.of(frame), -1L));
        return name;
    }

    public static void closePreviewImage(String name) {
        Entry entry = PREVIEWS.remove(name);
        if (entry != null) closeEntry(entry);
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

	public static void invalidate(String filename) {
		if (filename == null) return;
		Entry e = CACHE.remove(filename);
		if (e != null) {
			closeEntry(e);
		}
	}

	public static void invalidateAll() {
        for (Entry preview : PREVIEWS.values()) closeEntry(preview);
        PREVIEWS.clear();
		for (Entry e : CACHE.values()) {
			closeEntry(e);
		}
		CACHE.clear();
	}

	private static Entry entryFor(String filename) {
        if (PREVIEWS.containsKey(filename)) return PREVIEWS.get(filename);
		if (filename == null || filename.isBlank()) {
			return null;
		}
		String cacheKey = filename;
		String bundledPath = BUNDLED_CUSTOM_ICONS.get(filename.toLowerCase(Locale.ROOT));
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

	private static Entry load(String filename, Path file, long lastModified) {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.getTextureManager() == null) {
			return null;
		}
		String ext = CustomIconFiles.extension(filename);
		try {
			if ("gif".equals(ext)) {
				List<Frame> frames = loadGif(filename, file);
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
		} catch (IOException e) {
			LOGGER.warn("Failed to load custom icon {}", filename, e);
		}
		return null;
	}

	private static List<Frame> loadGif(String filename, Path file) throws IOException {
		Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName("gif");
		if (!readers.hasNext()) {
			LOGGER.warn("No GIF reader available for {}", filename);
			return List.of();
		}
		ImageReader reader = readers.next();
		Minecraft mc = Minecraft.getInstance();
		List<Frame> frames = new ArrayList<>();
		try (ImageInputStream stream = ImageIO.createImageInputStream(file.toFile())) {
			reader.setInput(stream, false, false);
			int n = reader.getNumImages(true);
			BufferedImage canvas = null;
			BufferedImage previous = null;
			for (int i = 0; i < n; i++) {
				BufferedImage frameImg = reader.read(i);
				IIOMetadata meta = reader.getImageMetadata(i);
				GifFrameMeta gm = parseGifFrameMeta(meta);
				if (canvas == null) {
					int cw = Math.max(frameImg.getWidth() + gm.left, frameImg.getWidth());
					int ch = Math.max(frameImg.getHeight() + gm.top, frameImg.getHeight());
					// Use the logical screen size if smaller than the first frame's bounds.
					if (i == 0) {
						cw = Math.max(cw, frameImg.getWidth());
						ch = Math.max(ch, frameImg.getHeight());
					}
					canvas = new BufferedImage(cw, ch, BufferedImage.TYPE_INT_ARGB);
				}
				// Snapshot before painting if the next disposal might restore-previous.
				if ("restoreToPrevious".equalsIgnoreCase(gm.disposal)) {
					previous = deepCopy(canvas);
				}
				Graphics2D g = canvas.createGraphics();
				try {
					g.drawImage(frameImg, gm.left, gm.top, null);
				} finally {
					g.dispose();
				}
				BufferedImage composited = deepCopy(canvas);
				int delayMs = Math.max(MIN_FRAME_DELAY_MS, gm.delayMs > 0 ? gm.delayMs : DEFAULT_GIF_DELAY_MS);
				frames.add(registerFrame(mc, filename, i, bufferedToNative(composited), delayMs));
				// Apply disposal for next frame.
				switch (gm.disposal == null ? "" : gm.disposal.toLowerCase(Locale.ROOT)) {
					case "restoretobackgroundcolor" -> clearRect(canvas, gm.left, gm.top, frameImg.getWidth(), frameImg.getHeight());
					case "restoretoprevious" -> {
						if (previous != null) {
							canvas = deepCopy(previous);
						}
					}
					default -> { /* none / doNotDispose: keep canvas as-is */ }
				}
			}
		} finally {
			reader.dispose();
		}
		return frames;
	}

	private static Frame registerFrame(Minecraft mc, String filename, int frameIdx, NativeImage image, int delayMs) {
		Identifier id = idForFilenameAndFrame(filename, frameIdx);
		DynamicTexture tex = TextureCompat.dynamic(() -> "wwaypoints custom icon: " + filename + "#" + frameIdx, image);
		mc.getTextureManager().register(id, tex);
		return new Frame(id, tex, image.getWidth(), image.getHeight(), delayMs);
	}

	private static GifFrameMeta parseGifFrameMeta(IIOMetadata meta) {
		GifFrameMeta out = new GifFrameMeta();
		if (meta == null) return out;
		try {
			IIOMetadataNode root = (IIOMetadataNode) meta.getAsTree("javax_imageio_gif_image_1.0");
			out.left = intAttr(root, "ImageDescriptor", "imageLeftPosition", 0);
			out.top = intAttr(root, "ImageDescriptor", "imageTopPosition", 0);
			Node gce = findChild(root, "GraphicControlExtension");
			if (gce != null) {
				NamedNodeMap a = gce.getAttributes();
				int delay = parseInt(attr(a, "delayTime"), 0);
				out.delayMs = delay * 10;
				out.disposal = attr(a, "disposalMethod");
			}
		} catch (Exception ignored) {
		}
		return out;
	}

	private static Node findChild(Node parent, String name) {
		if (parent == null) return null;
		Node n = parent.getFirstChild();
		while (n != null) {
			if (name.equals(n.getNodeName())) return n;
			n = n.getNextSibling();
		}
		return null;
	}

	private static int intAttr(Node parent, String childName, String attrName, int fallback) {
		Node child = findChild(parent, childName);
		if (child == null) return fallback;
		return parseInt(attr(child.getAttributes(), attrName), fallback);
	}

	private static String attr(NamedNodeMap a, String name) {
		if (a == null) return null;
		Node n = a.getNamedItem(name);
		return n != null ? n.getNodeValue() : null;
	}

	private static int parseInt(String s, int fallback) {
		if (s == null) return fallback;
		try {
			return Integer.parseInt(s);
		} catch (NumberFormatException e) {
			return fallback;
		}
	}

	private static BufferedImage deepCopy(BufferedImage src) {
		BufferedImage copy = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = copy.createGraphics();
		try {
			g.drawImage(src, 0, 0, null);
		} finally {
			g.dispose();
		}
		return copy;
	}

	private static void clearRect(BufferedImage img, int x, int y, int w, int h) {
		int x1 = Math.max(0, x);
		int y1 = Math.max(0, y);
		int x2 = Math.min(img.getWidth(), x + w);
		int y2 = Math.min(img.getHeight(), y + h);
		for (int yy = y1; yy < y2; yy++) {
			for (int xx = x1; xx < x2; xx++) {
				img.setRGB(xx, yy, 0);
			}
		}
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

	private static Identifier idForFilenameAndFrame(String filename, int frameIdx) {
		StringBuilder sb = new StringBuilder(filename.length() + 8);
		String lower = filename.toLowerCase(Locale.ROOT);
		for (int i = 0; i < lower.length(); i++) {
			char c = lower.charAt(i);
			boolean ok = (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '_' || c == '-' || c == '.' || c == '/';
			sb.append(ok ? c : '_');
		}
		if (sb.length() == 0) sb.append("icon");
		if (frameIdx > 0) sb.append('_').append(frameIdx);
		return com.wwaypoints.client.compat.CompatId.of(NAMESPACE, sb.toString());
	}

	private static void closeEntry(Entry e) {
		if (e == null) return;
		for (Frame f : e.frames) {
			try {
				if (f.texture != null) f.texture.close();
			} catch (Throwable ignored) {
			}
		}
	}

	private static final class GifFrameMeta {
		int left = 0;
		int top = 0;
		int delayMs = 0;
		String disposal = null;
	}

	private static final class Frame {
		final Identifier id;
		final DynamicTexture texture;
		final int width;
		final int height;
		final int delayMs;

		Frame(Identifier id, DynamicTexture texture, int width, int height, int delayMs) {
			this.id = id;
			this.texture = texture;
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
