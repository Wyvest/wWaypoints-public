package com.wwaypoints.client.label;

import org.junit.jupiter.api.Test;

import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GifFramesTest {
	private static final int RED = 0xFFFF0000;
	private static final int BLUE = 0xFF0000FF;

	@Test
	void aFailedLoadReleasesTheFramesItAlreadyCreated() {
		List<Integer> released = new ArrayList<>();
		byte[] gif = gif(2, 2, new int[]{0, 0, 2, 2, 0}, new int[]{0, 0, 2, 2, 1}, new int[]{0, 0, 2, 2, 0});

		assertThrows(IllegalStateException.class, () -> GifFrames.load(stream(gif), (index, image, delay) -> {
			if (index == 2) throw new IllegalStateException("unreadable frame");
			return index;
		}, released::add));

		assertEquals(List.of(0, 1), released);
	}

	@Test
	void aCompleteLoadKeepsEveryFrame() throws IOException {
		List<Integer> released = new ArrayList<>();
		byte[] gif = gif(2, 2, new int[]{0, 0, 2, 2, 0}, new int[]{0, 0, 2, 2, 1});

		List<BufferedImage> frames = GifFrames.load(stream(gif), (index, image, delay) -> image, image -> released.add(1));

		assertEquals(RED, frames.get(0).getRGB(1, 1));
		assertEquals(BLUE, frames.get(1).getRGB(1, 1));
		assertEquals(List.of(), released);
	}

	@Test
	void laterFramesMayDrawOutsideAPartialFirstFrame() throws IOException {
		byte[] gif = gif(4, 3, new int[]{0, 0, 2, 2, 0}, new int[]{3, 2, 1, 1, 1});

		List<BufferedImage> frames = GifFrames.load(stream(gif), (index, image, delay) -> image, image -> { });

		assertEquals(4, frames.get(0).getWidth());
		assertEquals(3, frames.get(0).getHeight());
		assertEquals(RED, frames.get(1).getRGB(1, 1));
		assertEquals(BLUE, frames.get(1).getRGB(3, 2));
	}

	@Test
	void anAbsurdDeclaredSizeFallsBackToTheFirstFrame() throws IOException {
		byte[] gif = gif(65_535, 65_535, new int[]{0, 0, 2, 2, 0});

		List<BufferedImage> frames = GifFrames.load(stream(gif), (index, image, delay) -> image, image -> { });

		assertEquals(2, frames.get(0).getWidth());
		assertEquals(2, frames.get(0).getHeight());
	}

	@Test
	void theLimitCountsAllFramesTogether() throws IOException {
		assertTrue(GifFrames.fitsBudget(512, 512, 128));
		assertFalse(GifFrames.fitsBudget(512, 512, 129));
		assertFalse(GifFrames.fitsBudget(65_535, 65_535, Integer.MAX_VALUE));

		int[] patch = {0, 0, 2, 2, 0};
		List<BufferedImage> frames = GifFrames.load(stream(gif(4096, 4096, patch, patch, patch)),
			(index, image, delay) -> image, image -> { });

		assertEquals(3, frames.size(), "A larger animation still displays");
		for (BufferedImage frame : frames) assertEquals(2, frame.getWidth());
	}

	private static MemoryCacheImageInputStream stream(byte[] gif) {
		return new MemoryCacheImageInputStream(new ByteArrayInputStream(gif));
	}

	/** Frames are {left, top, width, height, color}; color 0 is red and 1 is blue. */
	private static byte[] gif(int width, int height, int[]... frames) {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		out.writeBytes("GIF89a".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
		shorts(out, width, height);
		out.writeBytes(new byte[]{(byte)0x81, 0, 0, (byte)255, 0, 0, 0, 0, (byte)255, 0, 0, 0, 0, 0, 0});
		for (int[] frame : frames) {
			out.write(0x2C);
			shorts(out, frame[0], frame[1], frame[2], frame[3]);
			out.write(0);
			out.write(2);
			// A clear code before every pixel keeps each LZW code three bits wide.
			ByteArrayOutputStream data = new ByteArrayOutputStream();
			int bits = 0, used = 0, codes = frame[2] * frame[3] * 2 + 1;
			for (int i = 0; i < codes; i++) {
				bits |= (i == codes - 1 ? 5 : i % 2 == 0 ? 4 : frame[4]) << used;
				used += 3;
				while (used >= 8) { data.write(bits); bits >>= 8; used -= 8; }
			}
			if (used > 0) data.write(bits);
			out.write(data.size());
			out.writeBytes(data.toByteArray());
			out.write(0);
		}
		out.write(0x3B);
		return out.toByteArray();
	}

	private static void shorts(ByteArrayOutputStream out, int... values) {
		for (int value : values) { out.write(value); out.write(value >> 8); }
	}
}
