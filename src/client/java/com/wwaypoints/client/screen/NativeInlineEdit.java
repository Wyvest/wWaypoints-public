package com.wwaypoints.client.screen;

/**
 * Lets a native (OneClient) front end draw a widget's inline number entry in place while the
 * widget keeps the edit state and handles its keys and commit path exactly as in classic.
 */
interface NativeInlineEdit {
	boolean nativeInlineEditing();

	String nativeInlineText();

	int nativeInlineCaret();

	boolean nativeInlineSelectAll();

	/** Unit drawn after the typed text (classic percent sliders show "%"). */
	default String nativeInlineSuffix() {
		return "";
	}

	void nativeCommitInline(String text);

	void nativeCancelInline();
}
