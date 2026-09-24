package com.wwaypoints.client.screen;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MessageMarkdownTest {
	private static String plain(String markdown) {
		return MessageMarkdown.render(markdown).getString();
	}

	@Test
	void emphasisMarkersAreRemovedFromTheVisibleText() {
		assertEquals("bold", plain("**bold**"));
		assertEquals("italic", plain("*italic*"));
		assertEquals("italic", plain("_italic_"));
		assertEquals("underline", plain("__underline__"));
		assertEquals("struck", plain("~~struck~~"));
		assertEquals("code", plain("`code`"));
	}

	@Test
	void emphasisNests() {
		assertEquals("bold and italic here", plain("**bold and *italic* here**"));
		assertEquals("outer inner", plain("__outer `inner`__"));
	}

	/**
	 * Adjacent identical markers such as "***" are ambiguous and are not
	 * resolved: the inner marker is left as literal text rather than guessed at.
	 * Separating them, as in "**bold** *italic*", works.
	 */
	@Test
	void adjacentIdenticalMarkersAreLeftAlone() {
		// The inner and trailing markers both survive as literal text.
		assertEquals("bold and *italic*", plain("**bold and *italic***"));
		assertEquals("bold italic", plain("**bold** *italic*"));
	}

	@Test
	void headingMarkersAreRemovedFromTheVisibleText() {
		assertEquals("Title", plain("# Title"));
		assertEquals("Section", plain("## Section"));
		assertEquals("Detail", plain("### Detail"));
	}

	@Test
	void headingsApplyPerLineAndKeepTheRest() {
		assertEquals("Heading\nbody text", plain("## Heading\nbody text"));
		assertEquals("first\nSecond\nthird", plain("first\n# Second\nthird"));
	}

	/**
	 * A heading needs the space after its hashes. Without that rule "#1" and a
	 * colour such as "#ff0000" would both lose characters the author typed.
	 */
	@Test
	void hashesWithoutASpaceAreNotHeadings() {
		assertEquals("#1 rule", plain("#1 rule"));
		assertEquals("#ff0000", plain("#ff0000"));
		assertEquals("####### too many", plain("####### too many"));
	}

	@Test
	void headingsStillCarryInlineEmphasis() {
		assertEquals("Bold heading", plain("## **Bold** heading"));
	}

	@Test
	void newlinesSurviveRendering() {
		assertEquals("one\ntwo\n\nthree", plain("one\ntwo\n\nthree"));
	}

	/**
	 * An unmatched marker is text somebody typed on purpose. Swallowing it would
	 * silently delete characters from a message an operator wrote.
	 */
	@Test
	void unmatchedMarkersSurviveAsLiteralText() {
		assertEquals("2 * 3 = 6", plain("2 * 3 = 6"));
		assertEquals("**unclosed", plain("**unclosed"));
		assertEquals("a_b", plain("a_b"));
	}

	/** Nothing inside a code span is interpreted. */
	@Test
	void codeSpansAreLiteral() {
		assertEquals("**not bold**", plain("`**not bold**`"));
	}

	@Test
	void ordinaryTextIsUnchanged() {
		assertEquals("Sharing pauses briefly tonight.", plain("Sharing pauses briefly tonight."));
		assertEquals("", plain(""));
		assertEquals("", plain(null));
	}

	/** A malformed message must not cost meaningful time on the render thread. */
	@Test
	void pathologicalInputIsBounded() {
		String hostile = "*".repeat(5_000);
		assertDoesNotThrow(() -> MessageMarkdown.render(hostile));
		assertTrue(plain(hostile).length() <= 2_000);
	}
}
