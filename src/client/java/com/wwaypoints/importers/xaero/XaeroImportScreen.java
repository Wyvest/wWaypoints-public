package com.wwaypoints.importers.xaero;

import com.wwaypoints.client.compat.WidgetVisibility;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.compat.GuiCompat;
import com.wwaypoints.client.screen.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** One source-driven import form. Optional appearance expands in the same scrollable body. */
public final class XaeroImportScreen extends com.wwaypoints.client.compat.CompatScreen implements ImportUiChrome.ScaleOwner {
    private static final int PAD = 16, ROW = 20, STEP = 26;
    private final Screen parent;
    private final XaeroImportSession session = new XaeroImportSession();
    private final XaeroImportAppearance appearance = new XaeroImportAppearance(this);
    private final XaeroFormViewport viewport = new XaeroFormViewport();
    private record Label(String text, int x, int y) {}
    private final List<Label> labels = new ArrayList<>();
    private XaeroWaypointImporter.DuplicateMode duplicateMode = XaeroWaypointImporter.DuplicateMode.SKIP;
    private boolean createFolder = true, customizeAppearance, closed;
    private String folderName = "Xaero Import";
    private float screenScale = 1;
    private int panelX, panelY, panelW, panelH, focusIndex = -1;
    int blockTipX, blockTipY, blockTipW, blockTipH;
    private UiButton importButton;

    public XaeroImportScreen(Screen parent) {
        super(Component.literal("Import from Xaero's Minimap"));
        this.parent = parent;
    }

    @Override public float importUiScale() { return screenScale; }

    @Override protected void init() {
        clearWidgets();
        labels.clear();
        UiDropdown.closeAnyMenu();
        blockTipW = blockTipH = 0;
        appearance.normalizePresetSelection();
        var mc = Minecraft.getInstance();
        int actualW = mc.getWindow().getGuiScaledWidth(), actualH = mc.getWindow().getGuiScaledHeight();
        // Expansion scrolls instead of changing the font size or moving the frame.
        screenScale = ModalScaleFit.fit(ImportUiChrome.parentScale(parent),
            mc.getWindow().getGuiScale(), actualW, actualH, 504, 344);
        width = Math.max(1, Math.round(actualW / screenScale));
        height = Math.max(1, Math.round(actualH / screenScale));
        panelW = Math.min(480, width - 24);
        panelH = Math.min(height - 24, session.hasSource() ? 360 : 176);
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;
        addRenderableWidget(ImportUiChrome.closeButton(panelX + panelW, panelY, this::closeScreen));
        viewport.reset(panelY + 44, panelY + panelH - (session.hasSource() ? 76 : 52));
        if (!session.sources.isEmpty()) buildSourceForm();
        else viewport.contentBottom = viewport.top;
        buildFooter();
        viewport.apply(session.busy());
        restoreFocus();
        if (session.phase == XaeroImportSession.Phase.IDLE) startScan();
    }

    <T extends AbstractWidget> T addFormWidget(T widget) {
        addRenderableWidget(widget);
        viewport.add(widget);
        return widget;
    }
    <T extends AbstractWidget> T addFormWidget(T widget, int rowY, int rowHeight) {
        addRenderableWidget(widget);
        viewport.add(widget, rowY, rowHeight);
        return widget;
    }
    void addFormLabel(String text, int x, int y) { labels.add(new Label(text, x, y)); }
    void rebuildForm() {
        focusIndex = -1;
        for (int i = 0; i < viewport.entries.size(); i++)
            if (viewport.entries.get(i).widget() == getFocused()) focusIndex = i;
        init();
    }
    private void restoreFocus() {
        if (focusIndex < 0 || focusIndex >= viewport.entries.size()) return;
        viewport.reveal(focusIndex, session.busy());
        setFocused(viewport.entries.get(focusIndex).widget());
    }

    private void buildSourceForm() {
        int x = panelX + PAD, w = panelW - PAD * 2 - 8;
        int cx = x + 116, cw = w - 116, y = viewport.top;
        var source = addFormWidget(new UiDropdown<>(cx, y, cw, ROW, session.sources, session.selected,
            p -> p == null ? "Choose a saved world..." : p.displayName(),
            p -> { session.select(p); viewport.scroll = 0; rebuildForm(); }));
        source.setMessage(Component.literal("Xaero source"));
        addFormLabel("Source", x, y + 6);
        y += 30;
        if (!session.hasSource()) {
            viewport.contentBottom = y + 30;
            return;
        }
        addFormLabel(countLabel() + " available", cx, y);
        y += 22;
        addFormLabel("Destination", x, y);
        addFormLabel(Minecraft.getInstance().level == null ? "No world open" : ImportUiChrome.destination().replaceFirst("^Into: ", ""), cx, y);
        y += 26;
        var duplicates = addFormWidget(new UiDropdown<>(cx, y, cw, ROW,
            List.of(XaeroWaypointImporter.DuplicateMode.SKIP, XaeroWaypointImporter.DuplicateMode.OVERWRITE_EXISTING), duplicateMode,
            v -> v == XaeroWaypointImporter.DuplicateMode.SKIP ? "Keep existing waypoints" : "Replace matching waypoints",
            v -> duplicateMode = v));
        duplicates.setMessage(Component.literal("Duplicate waypoints"));
        addFormLabel("Duplicates", x, y + 6);
        y += STEP;
        var folder = addFormWidget(new UiToggle(cx + cw - 28, y + 4, 28, 12, () -> createFolder,
            v -> { createFolder = Boolean.TRUE.equals(v); rebuildForm(); }), y, ROW);
        folder.setMessage(Component.literal("Create a folder"));
        addFormLabel("Create a folder", x, y + 6);
        y += STEP;
        if (createFolder) {
            EditBox name = addFormWidget(new EditBox(font, cx, y, cw, ROW, Component.literal("Folder name")));
            name.setValue(folderName);
            name.setResponder(v -> folderName = v);
            addFormLabel("Folder name", x, y + 6);
            y += STEP;
        }
        y += 12;
        addFormWidget(new UiButton(cx, y, cw, ROW,
            Component.literal(customizeAppearance ? "Hide appearance options" : appearance.summary() + " - Customize..."),
            () -> { customizeAppearance = !customizeAppearance; rebuildForm(); }));
        addFormLabel("Appearance", x, y + 6);
        y += STEP + 4;
        if (customizeAppearance) y = appearance.build(x, y, w, cx, cw);
        viewport.contentBottom = y + 6;
    }

    private String countLabel() { int count = session.count(session.selected); return count + (count == 1 ? " waypoint" : " waypoints"); }

    private void buildFooter() {
        int y = ImportUiChrome.footerActionTop(panelY + panelH, ImportUiChrome.ACTION_FOOTER_HEIGHT, ROW);
        int rescanX = panelX + panelW - PAD - (session.hasSource() ? 164 + 8 + 76 : 76);
        addRenderableWidget(new UiButton(rescanX - 84, y, 76, ROW, Component.literal("Close"), this::closeScreen));
        UiButton rescan = new UiButton(rescanX, y, 76, ROW, Component.literal("Rescan"), this::startScan);
        rescan.active = !session.busy();
        addRenderableWidget(rescan);
        importButton = null;
        if (session.hasSource()) {
            importButton = addRenderableWidget(new UiButton(panelX + panelW - PAD - 164, y, 164, ROW,
                Component.literal(session.phase == XaeroImportSession.Phase.IMPORTING ? "Importing..." : "Import " + countLabel()),
                this::startImport, true, UiButton.Style.PRIMARY));
            importButton.active = validationMessage() == null;
        }
    }

    private String validationMessage() {
        if (session.busy()) return session.phase == XaeroImportSession.Phase.IMPORTING ? "Importing waypoints..." : "Looking for Xaero waypoints...";
        if (!session.hasSource()) return "Choose a source first.";
        if (Minecraft.getInstance().level == null) return "Open a world or server before importing.";
        if (com.wwaypoints.client.label.preset.LabelPresetStore.findById(appearance.selectedLabelPresetId) == null) return "Choose a label preset.";
        if (XaeroWaypointImporter.presetHasVisibleIcon(com.wwaypoints.client.label.preset.LabelPresetStore.findById(appearance.selectedLabelPresetId))) {
            if (appearance.iconMode == XaeroWaypointImporter.IconMode.CUSTOM && appearance.customIconFile.isBlank()) return "Choose a custom image in Appearance.";
            if (appearance.iconMode == XaeroWaypointImporter.IconMode.BLOCK
                && appearance.blockIconMode == XaeroWaypointImporter.BlockIconMode.SET_BLOCK_FOR_ALL && appearance.fixedBlockIconId.isBlank()) return "Choose a block in Appearance.";
        }
        return null;
    }

    private void startScan() {
        if (session.busy()) return;
        long request = session.beginScan();
        viewport.scroll = 0;
        init();
        XaeroWaypointImporter.scanAsync(Minecraft.getInstance().gameDirectory.toPath()).whenComplete((result, failure) ->
            Minecraft.getInstance().execute(() -> {
                if (closed) return;
                if (failure != null) org.slf4j.LoggerFactory.getLogger("wwaypoints").warn("Could not scan Xaero saves", failure);
                session.finishScan(request, result, result == null ? null : XaeroWaypointImporter.resolveCurrentSessionProfile(result), failure);
                init();
            }));
    }

    private void startImport() {
        if (validationMessage() != null) return;
        var scan = session.scan;
        var source = session.selected;
        var options = new XaeroWaypointImporter.ImportOptions(duplicateMode, createFolder, folderName, appearance.addBlockDisplays,
            appearance.selectedLabelPresetId, appearance.iconMode, appearance.blockIconMode, appearance.fixedBlockIconId,
            appearance.customIconFile, appearance.labelHeightSource);
        WaypointsClient.saveWaypoints();
        XaeroImportTarget target = XaeroImportTarget.capture();
        long request = session.beginImport();
        init();
        CompletableFuture.supplyAsync(() -> XaeroWaypointImporter.importIntoWorld(scan, source, options, target))
            .whenComplete((result, failure) -> Minecraft.getInstance().execute(() -> {
                session.finishImport(request, result, failure);
                if (failure != null) org.slf4j.LoggerFactory.getLogger("wwaypoints").warn("Could not import Xaero waypoints", failure);
                if (closed) return;
                init();
                if (failure == null && result != null) WaypointsClient.toast("Xaero import: " + session.notice);
            }));
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        int mx = Math.round(mouseX / screenScale), my = Math.round(mouseY / screenScale);
        var pointer = com.wwaypoints.client.screen.UiDropdownPointer.capture(mx, my);
        mx = pointer.backgroundX(); my = pointer.backgroundY();
        GuiCompat.pose(g).pushMatrix();
        GuiCompat.pose(g).scale(screenScale, screenScale);
        if (!ScreenPopupHost.isRenderingHostedPopup()) g.fill(0, 0, width, height, UiTheme.OVERLAY_DIM);
        ImportUiChrome.frame(g, font, title, panelX, panelY, panelW, panelH, session.hasSource() ? 68 : 44);
        g.enableScissor(panelX + PAD, viewport.top, panelX + panelW - PAD, viewport.bottom);
        if (session.sources.isEmpty()) renderEmptyState(g);
        else {
            for (Label label : labels) {
                int y = label.y() - viewport.scroll;
                if (XaeroFormViewport.containsRow(y - 6, ROW, viewport.top, viewport.bottom))
                    g.drawString(font, font.plainSubstrByWidth(label.text(), panelX + panelW - PAD - label.x()), label.x(), y,
                        label.text().endsWith("available") ? UiTheme.TEXT_SUBTLE : UiTheme.TEXT, false);
            }
            if (!session.hasSource()) ImportUiChrome.paragraph(g, font, "Choose the saved world whose waypoints you want to import.",
                panelX + PAD, viewport.top + 36, panelW - PAD * 2, UiTheme.TEXT_SUBTLE);
        }
        g.disableScissor();
        ImportUiChrome.listScrollbar(g, panelX + PAD, viewport.top, panelW - PAD * 2, viewport.bottom - viewport.top,
            viewport.contentBottom - viewport.top, viewport.scroll);
        super.render(g, mx, my, delta);
        if (session.hasSource()) {
            String notice = session.notice != null ? session.notice : validationMessage();
            if (notice != null) {
                int y = panelY + panelH - 64;
                for (var line : font.split(Component.literal(notice), panelW - PAD * 2).stream().limit(2).toList()) {
                    g.drawString(font, line, panelX + PAD, y, UiTheme.TEXT_MUTED, false);
                    y += font.lineHeight + 2;
                }
            }
        }
        UiDropdown.renderGlobalMenu(g, pointer.x(), pointer.y());
        GuiCompat.pose(g).popMatrix();
        renderTooltips(g, mx, my, mouseX, mouseY);
    }

    private void renderEmptyState(GuiGraphics g) {
        String heading, help;
        if (session.phase == XaeroImportSession.Phase.SCAN_FAILED) {
            heading = "Could not read Xaero saves";
            help = "Check that your Xaero files are accessible, then try Rescan.";
        } else if (session.phase == XaeroImportSession.Phase.SCANNING || session.phase == XaeroImportSession.Phase.IDLE) {
            heading = "Looking for Xaero waypoints...";
            help = "Checking this Minecraft profile for saved waypoints.";
        } else if (session.onlyUnsupportedDimensions()) {
            heading = "These Xaero waypoints can't be imported";
            help = "They are all in custom dimensions. Only Overworld, Nether and End waypoints can be imported.";
        } else {
            heading = "No Xaero waypoints found";
            help = "Place Xaero saves in xaero/minimap or mods/XaeroWaypoints in this Minecraft profile, then choose Rescan.";
        }
        int y = ImportUiChrome.paragraph(g, font, heading, panelX + PAD, viewport.top + 6, panelW - PAD * 2, UiTheme.TEXT);
        ImportUiChrome.paragraph(g, font, help, panelX + PAD, y + 10, panelW - PAD * 2, UiTheme.TEXT_SUBTLE);
    }

    private void renderTooltips(GuiGraphics g, int mx, int my, int screenX, int screenY) {
        if (UiDropdown.isAnyMenuOpen() || mx < panelX + PAD || mx > panelX + panelW - PAD || my < viewport.top || my > viewport.bottom) return;
        int bodyMouseY = my + viewport.scroll;
        if (blockTipW > 0 && XaeroFormViewport.containsRow(blockTipY - viewport.scroll, ROW, viewport.top, viewport.bottom) && mx >= blockTipX && mx <= blockTipX + blockTipW && bodyMouseY >= blockTipY && bodyMouseY <= blockTipY + blockTipH)
            GuiCompat.tooltip(g, font, List.of(Component.literal("Shows a block marker at each waypoint"), Component.literal("while keeping its label visible.")), screenX, screenY);
        for (Label label : labels) {
            if (!XaeroFormViewport.containsRow(label.y() - 6 - viewport.scroll, ROW, viewport.top, viewport.bottom)
                || bodyMouseY < label.y() - 6 || bodyMouseY > label.y() + 14) continue;
            if (label.text().equals("Label height")) GuiCompat.tooltip(g, font,
                List.of(Component.literal("Preset height follows the label preset."), Component.literal("Xaero uses its default height of 1.0.")), screenX, screenY);
            if (label.text().equals("Duplicates")) GuiCompat.tooltip(g, font,
                List.of(Component.literal("Matches use the same block position."), Component.literal("Keep skips them; Replace updates them.")), screenX, screenY);
        }
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event == null) return false;
        var scaled = scale(event);
        if (UiDropdown.handleGlobalClick(scaled, doubleClick)) return true;
        for (var child : children()) if (child instanceof AbstractWidget widget && WidgetVisibility.get(widget) && widget.isMouseOver(scaled.x(), scaled.y())) setFocused(widget);
        int next = ImportUiChrome.listScrollAt(scaled.x(), scaled.y(), panelX + PAD, viewport.top,
            panelW - PAD * 2, viewport.bottom - viewport.top, viewport.contentBottom - viewport.top);
        if (next >= 0) { viewport.scroll = next; viewport.apply(session.busy()); return true; }
        boolean result = super.mouseClicked(scaled, doubleClick);
        if (!children().contains(getFocused())) restoreFocus();
        return result;
    }
    @Override public boolean mouseReleased(MouseButtonEvent event) { return super.mouseReleased(scale(event)); }
    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) { return super.mouseDragged(scale(event), dx / screenScale, dy / screenScale); }
    private MouseButtonEvent scale(MouseButtonEvent e) { return e == null ? null : new MouseButtonEvent(e.x() / screenScale, e.y() / screenScale, e.buttonInfo()); }

    @Override public boolean mouseScrolled(double mouseX, double mouseY,
        //? if >=1.20.2
        double deltaX,
        double deltaY) {
        double mx = mouseX / screenScale, my = mouseY / screenScale;
        if (UiDropdown.handleGlobalScroll(mx, my, deltaY)) return true;
        if (mx >= panelX && mx <= panelX + panelW && my >= viewport.top && my <= viewport.bottom) {
            viewport.scroll -= (int)Math.round(deltaY * STEP);
            viewport.apply(session.busy());
            return true;
        }
        return false;
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (event == null) return false;
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
            if (UiDropdown.isAnyMenuOpen()) UiDropdown.closeAnyMenu(); else closeScreen();
            return true;
        }
        if (event.key() == GLFW.GLFW_KEY_TAB && !UiDropdown.isAnyMenuOpen()) {
            var controls = children().stream().filter(c -> c instanceof AbstractWidget w && w.active).toList();
            if (controls.isEmpty()) return true;
            int current = controls.indexOf(getFocused());
            int next = Math.floorMod(current + (com.wwaypoints.client.compat.InputCompat.isShiftDown(event) ? -1 : 1), controls.size());
            var target = (AbstractWidget)controls.get(next);
            for (int i = 0; i < viewport.entries.size(); i++) if (viewport.entries.get(i).widget() == target) viewport.reveal(i, session.busy());
            setFocused(target);
            return true;
        }
        return super.keyPressed(event);
    }
    @Override public void onClose() { closeScreen(); }
    private void closeScreen() { closed = true; ScreenPopupHost.closeTo(parent); }
}
