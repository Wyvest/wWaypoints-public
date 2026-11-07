package com.wwaypoints.client.screen;

/** Keeps menu coordinates separate from the pointer hidden from background content. */
public record UiDropdownPointer(int x, int y, boolean captured) {
    public static final int HIDDEN = -100000;
    public static UiDropdownPointer capture(int x, int y) {
        return capture(x, y, false);
    }
    public static UiDropdownPointer capture(int x, int y, boolean additionalCapture) {
        return new UiDropdownPointer(x, y, additionalCapture || UiDropdown.capturesPointer());
    }
    public int backgroundX() { return captured ? HIDDEN : x; }
    public int backgroundY() { return captured ? HIDDEN : y; }
}
