package com.wwaypoints.client.label;

import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.stream.ImageInputStream;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** Composites the frames of an animated GIF; textures stay with {@link CustomIcons}. */
final class GifFrames {
	/** Some encoders write a 0 ms delay; browsers normalise tiny delays to 100 ms. */
	static final int MIN_FRAME_DELAY_MS = 20;
	static final int DEFAULT_GIF_DELAY_MS = 100;
	/** Pixels of all full-size frames together, about 128 MiB per copy. */
	private static final long MAX_CANVAS_PIXELS = 32L * 1024 * 1024;

	private GifFrames() {
	}

	interface FrameFactory<T> {
		T create(int index, BufferedImage image, int delayMs);
	}

	/** Creates every frame, or releases the ones already created and rethrows when a later one fails. */
	static <T> List<T> load(ImageInputStream stream, FrameFactory<T> factory, Consumer<T> release) throws IOException {
		Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName("gif");
		if (!readers.hasNext()) throw new IOException("No GIF reader available");
		ImageReader reader = readers.next();
		List<T> frames = new ArrayList<>();
		try {
			reader.setInput(stream, false, false);
			decode(reader, frames, factory);
			return frames;
		} catch (IOException | RuntimeException failure) {
			frames.forEach(release);
			throw failure;
		} finally {
			reader.dispose();
		}
	}

	private static <T> void decode(ImageReader reader, List<T> frames, FrameFactory<T> factory) throws IOException {
		int n = reader.getNumImages(true);
		BufferedImage canvas = null;
		BufferedImage previous = null;
		for (int i = 0; i < n; i++) {
			BufferedImage frameImg = reader.read(i);
			IIOMetadata meta = reader.getImageMetadata(i);
			GifFrameMeta gm = parseGifFrameMeta(meta);
			if (canvas == null) {
				canvas = canvas(reader.getStreamMetadata(), frameImg.getWidth() + gm.left, frameImg.getHeight() + gm.top, n);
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
			frames.add(factory.create(i, composited, delayMs));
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
	}

	/**
	 * The GIF's declared size, because the first frame may cover only part of it, but never less than that frame.
	 * Every frame is kept at this size, so an animation too large in total stays at its first frame's size.
	 */
	private static BufferedImage canvas(IIOMetadata meta, int width, int height, int frames) {
		if (meta != null) {
			Node root = meta.getAsTree("javax_imageio_gif_stream_1.0");
			int screenWidth = Math.max(width, intAttr(root, "LogicalScreenDescriptor", "logicalScreenWidth", 0));
			int screenHeight = Math.max(height, intAttr(root, "LogicalScreenDescriptor", "logicalScreenHeight", 0));
			if (fitsBudget(screenWidth, screenHeight, frames)) {
				width = screenWidth;
				height = screenHeight;
			}
		}
		return new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
	}

	static boolean fitsBudget(int width, int height, int frames) {
		return (long)width * height <= MAX_CANVAS_PIXELS / Math.max(1, frames);
	}

	private static GifFrameMeta parseGifFrameMeta(IIOMetadata meta) {
		GifFrameMeta out = new GifFrameMeta();
		if (meta == null) return out;
		try {
			Node root = meta.getAsTree("javax_imageio_gif_image_1.0");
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

	private static final class GifFrameMeta {
		int left = 0;
		int top = 0;
		int delayMs = 0;
		String disposal = null;
	}
}
