package com.wwaypoints.client.screen;

import com.wwaypoints.client.sharing.WaypointSharingService;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Account-wide ownership management; never loads remote waypoint payloads. */
final class CloudFoldersScreen extends ScaledModalScreen {
	private final WaypointSharingService sharing = WaypointSharingService.get();
	private List<WaypointSharingService.CloudFolder> folders = List.of();
	private int folderLimit = 1;
	private boolean loaded;
	private boolean busy;
	private String notice = "";
	private int page;
	private int rowsPerPage;

	CloudFoldersScreen(Screen parent) {
		super(parent, Component.literal("Cloud · Shared folders"), 480, 360, 240);
	}

	@Override protected int minimumLayoutWidth() { return 344; }
	@Override protected int minimumLayoutHeight() { return SharingUnavailableUi.minimumHeight(minimumPanelHeight + 24); }

	@Override
	protected void initModal() {
        if (SharingUnavailableUi.buildIfBlocked(this, null, "Cloud folders cannot be refreshed or managed. Existing local copies are kept.")) return;
		rowsPerPage = Math.max(1, (panelHeight - 110) / 46);
		page = Math.max(0, Math.min(page, (Math.max(1, folders.size()) - 1) / rowsPerPage));
		int footer = panelY + panelHeight - padding - buttonHeight;
		addModalWidget(new UiButton(panelX + padding, footer, 64, buttonHeight,
			Component.literal("Done"), this::closeToParent));
		UiButton reload = new UiButton(panelX + padding + 70, footer, 70, buttonHeight,
			Component.literal("Refresh"), this::load);
		reload.active = !busy;
		addModalWidget(reload);
		if (folders.size() > rowsPerPage) {
			UiButton previous = new UiButton(panelX + panelWidth - 150, footer, 64, buttonHeight,
				Component.literal("Previous"), () -> { page--; rebuild(); });
			previous.active = page > 0;
			addModalWidget(previous);
			UiButton next = new UiButton(panelX + panelWidth - 80, footer, 70, buttonHeight,
				Component.literal("Next"), () -> { page++; rebuild(); });
			next.active = (page + 1) * rowsPerPage < folders.size();
			addModalWidget(next);
		}
		for (int index = page * rowsPerPage; index < Math.min(folders.size(), (page + 1) * rowsPerPage); index++) {
			var folder = folders.get(index);
			UiButton stop = new UiButton(panelX + panelWidth - 102, panelY + 65 + (index % rowsPerPage) * 46,
				92, buttonHeight, Component.literal("Stop Sharing"), () -> confirmStop(folder), true, UiButton.Style.DANGER);
			stop.active = !busy;
			addModalWidget(stop);
		}
		if (!loaded && !busy) load();
	}

	private void load() {
		busy = true;
		notice = "Loading…";
		rebuild();
		sharing.cloudFolders(result -> {
			busy = false;
			loaded = true;
			if (result.successful()) {
				folders = result.value().folders();
				folderLimit = result.value().limit();
				notice = folders.isEmpty() ? "You have no shared folders." : "";
			} else notice = result.error();
			rebuild();
		});
	}

	private void confirmStop(WaypointSharingService.CloudFolder folder) {
		ScreenPopupHost.open(this, new StyledConfirmPopupScreen(this, Component.literal("Stop Sharing"),
			Component.literal("Stop sharing \"" + folder.name() + "\"? This frees a cloud slot. Existing local copies are kept."),
			confirmed -> {
				if (!confirmed) return;
				busy = true;
				rebuild();
				sharing.stopCloudFolder(folder, result -> {
					busy = false;
					if (result.successful()) load();
					else { notice = result.error(); rebuild(); }
				});
			}, Component.literal("Stop Sharing"), Component.literal("Keep Sharing")));
	}

	private void rebuild() {
		clearWidgets();
		initModal();
	}

	@Override
	protected void renderModalContent(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        if (SharingUnavailableUi.renderIfBlocked(this, graphics)) return;
		int x = panelX + padding;
		graphics.drawString(font, folders.size() + " / " + folderLimit + " owned folders · All worlds", x, panelY + 32, UiTheme.TEXT, false);
		graphics.drawString(font, UiRenderUtil.ellipsize(font, notice, panelWidth - padding * 2), x, panelY + 47, UiTheme.TEXT_MUTED, false);
		for (int index = page * rowsPerPage; index < Math.min(folders.size(), (page + 1) * rowsPerPage); index++) {
			var folder = folders.get(index);
			int y = panelY + 65 + (index % rowsPerPage) * 46;
			int textWidth = panelWidth - 122;
			graphics.drawString(font, UiRenderUtil.ellipsize(font, folder.name(), textWidth), x, y, UiTheme.TEXT, false);
			graphics.drawString(font, UiRenderUtil.ellipsize(font, folder.serverKey(), textWidth), x, y + 12, UiTheme.TEXT_MUTED, false);
			graphics.drawString(font, UiRenderUtil.ellipsize(font, folder.worldKey() + " \u00b7 " + folder.dimensionKey(), textWidth), x, y + 24, UiTheme.TEXT_MUTED, false);
		}
	}
}
