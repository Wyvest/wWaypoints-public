package com.wwaypoints.client.screen;

/** Modal pointer capture for the library's legacy preset-remapping menu. */
final class PresetLibraryDropdownInput {
    private PresetLibraryDropdownInput() {}
    static boolean capturesPointer(PresetLibraryScreen screen) {
        return screen != null && capturesPointer(screen.deleteModalDropdownOpen, screen.deleteModalDropdownClosedAtMs);
    }
    static boolean capturesPointer(boolean open, long closedAtMs) {
        return open || closedAtMs > 0 && PresetLibraryRenderer.smoothAnimationProgress(closedAtMs, 130) < 1;
    }
    static boolean click(PresetLibraryScreen screen, double mouseX, double mouseY, int button) {
        if (!capturesPointer(screen)) return false;
        if (!screen.deleteModalDropdownOpen) return true;
        int x = screen.deleteModalX() + 18, y = screen.deleteModalY() + 170 + 46 + 3;
        int width = screen.deleteModalW() - 36;
        int visible = Math.min(4, screen.deleteModalReplacements.size());
        if (button == 0 && screen.deleteModalShowImpact && mouseX >= x && mouseX <= x + width
            && mouseY >= y && mouseY < y + visible * 46) {
            int index = (int)((mouseY - y + screen.deleteModalDropdownScroll) / 46);
            if (index >= 0 && index < screen.deleteModalReplacements.size()) {
                screen.deleteModalReplacement = screen.deleteModalReplacements.get(index);
            }
        }
        screen.closeDeleteModalDropdown();
        return true;
    }
}
