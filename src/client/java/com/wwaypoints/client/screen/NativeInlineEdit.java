package com.wwaypoints.client.screen;

/**
 * Lets a native (OneClient) front end show a widget's inline number entry as its own dialog
 * while the value still goes through the widget's classic commit path.
 */
interface NativeInlineEdit {
	boolean nativeInlineEditing();

	String nativeInlineText();

	void nativeCommitInline(String text);

	void nativeCancelInline();
}
