package com.wwaypoints.client.screen;

import com.wwaypoints.client.WwConfig;
import com.wwaypoints.client.WwTagRegistry;
import com.wwaypoints.client.WwTags;
import com.wwaypoints.wWaypointsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

public final class WaypointTagsScreen extends Screen {
	private static final String NONE = "__none__";

	private final Screen parent;
	private final Consumer<List<String>> onApply;
	private final List<String> autoTags;
	private final Set<String> selectedTagIds;

	private EditBox createName;
	private GlassyButton createButton;

	private GlassyDropdown<String> manageTag;
	private EditBox renameName;
	private GlassyButton renameButton;
	private GlassyButton deleteButton;

	private final List<GlassyButton> tagButtons = new ArrayList<>();

	public WaypointTagsScreen(Screen parent, List<String> selectedTagIds, List<String> autoTags, Consumer<List<String>> onApply) {
		super(Component.literal("Tags"));
		this.parent = parent;
		this.onApply = onApply != null ? onApply : ids -> {};
		this.autoTags = autoTags != null ? new ArrayList<>(autoTags) : List.of();
		this.selectedTagIds = new HashSet<>(selectedTagIds != null ? selectedTagIds : List.of());
	}

	@Override
	protected void init() {
		GlassyDropdown.closeAnyMenu();
		int contentW = Math.min(this.width - 16, 420);
		int left = (this.width - contentW) / 2;
		int top = 32;
		int rowH = 20;
		int gap = 6;

		WwConfig cfg = wWaypointsClient.getConfig();

		createName = new EditBox(this.font, left, top, contentW - 84 - gap, rowH, Component.literal("New tag"));
		createName.setHint(Component.literal("New tag..."));
		addRenderableWidget(createName);

		createButton = new GlassyButton(left + (contentW - 84), top, 84, rowH, Component.literal("Create"), () -> {
			String id = WwTagRegistry.create(cfg, createName.getValue());
			if (id != null) {
				selectedTagIds.add(id);
				wWaypointsClient.saveConfig();
				if (this.minecraft != null) {
					this.minecraft.setScreen(new WaypointTagsScreen(parent, new ArrayList<>(selectedTagIds), autoTags, onApply));
				}
			}
		});
		addRenderableWidget(createButton);
		top += rowH + 10;

		List<WwConfig.CustomTag> customTags = new ArrayList<>(WwTagRegistry.tags(cfg));
		customTags.removeIf(t -> t == null || t.id == null || t.id.isBlank() || t.name == null || t.name.isBlank());
		customTags.sort(Comparator.comparing(t -> t.name.toLowerCase()));

		List<String> manageIds = new ArrayList<>();
		manageIds.add(NONE);
		for (WwConfig.CustomTag t : customTags) {
			manageIds.add(t.id);
		}

		manageTag = new GlassyDropdown<>(left, top, contentW, rowH,
			manageIds,
			NONE,
			id -> id != null && id.equals(NONE) ? "(Select tag…)" : WwTagRegistry.nameForId(cfg, id),
			value -> {
				if (renameName == null) {
					return;
				}
				if (value != null && !NONE.equals(value)) {
					renameName.setValue(WwTagRegistry.nameForId(cfg, value));
				} else {
					renameName.setValue("");
				}
				updateManageButtons();
			}
		);
		addRenderableWidget(manageTag);
		top += rowH + gap;

		renameName = new EditBox(this.font, left, top, contentW - 84 - gap, rowH, Component.literal("Rename"));
		renameName.setHint(Component.literal("New name..."));
		addRenderableWidget(renameName);

		renameButton = new GlassyButton(left + (contentW - 84), top, 84, rowH, Component.literal("Rename"), () -> {
			String id = manageTag != null ? manageTag.getValue() : null;
			if (id == null || NONE.equals(id)) {
				return;
			}
			if (WwTagRegistry.rename(cfg, id, renameName.getValue())) {
				wWaypointsClient.saveConfig();
				if (this.minecraft != null) {
					this.minecraft.setScreen(new WaypointTagsScreen(parent, new ArrayList<>(selectedTagIds), autoTags, onApply));
				}
			}
		});
		addRenderableWidget(renameButton);
		top += rowH + gap;

		deleteButton = new GlassyButton(left, top, contentW, rowH, Component.literal("Delete Tag"), () -> {
			String id = manageTag != null ? manageTag.getValue() : null;
			if (id == null || NONE.equals(id) || this.minecraft == null) {
				return;
			}
			ConfirmScreen confirm = new ConfirmScreen(confirmed -> {
				if (confirmed) {
					WwTagRegistry.delete(cfg, id);
					selectedTagIds.remove(id);
					wWaypointsClient.saveConfig();
				}
				this.minecraft.setScreen(new WaypointTagsScreen(parent, new ArrayList<>(selectedTagIds), autoTags, onApply));
			}, Component.literal("Delete tag?"), Component.literal("This does not delete any waypoints."));
			this.minecraft.setScreen(confirm);
		});
		addRenderableWidget(deleteButton);
		top += rowH + 14;

		{
			boolean on = selectedTagIds.contains(WwTags.BUILTIN_HIDDEN);
			final GlassyButton[] holder = new GlassyButton[1];
			holder[0] = new GlassyButton(left, top, contentW, rowH, Component.literal(toggleLabel("Hidden", on)), () -> {
				if (selectedTagIds.contains(WwTags.BUILTIN_HIDDEN)) {
					selectedTagIds.remove(WwTags.BUILTIN_HIDDEN);
				} else {
					selectedTagIds.add(WwTags.BUILTIN_HIDDEN);
				}
				if (holder[0] != null) {
					holder[0].setMessage(Component.literal(toggleLabel("Hidden", selectedTagIds.contains(WwTags.BUILTIN_HIDDEN))));
				}
			});
			GlassyButton btn = holder[0];
			tagButtons.add(btn);
			addRenderableWidget(btn);
			top += rowH + gap;
		}

		for (WwConfig.CustomTag t : customTags) {
			boolean on = selectedTagIds.contains(t.id);
			final GlassyButton[] holder = new GlassyButton[1];
			holder[0] = new GlassyButton(left, top, contentW, rowH, Component.literal(toggleLabel(t.name, on)), () -> {
				if (selectedTagIds.contains(t.id)) {
					selectedTagIds.remove(t.id);
				} else {
					selectedTagIds.add(t.id);
				}
				if (holder[0] != null) {
					holder[0].setMessage(Component.literal(toggleLabel(t.name, selectedTagIds.contains(t.id))));
				}
			});
			GlassyButton btn = holder[0];
			tagButtons.add(btn);
			addRenderableWidget(btn);
			top += rowH + gap;
		}

		GlassyButton done = new GlassyButton(left, this.height - 28, contentW, 20, Component.literal("Done"), () -> {
			this.onApply.accept(new ArrayList<>(selectedTagIds));
			if (this.minecraft != null) {
				this.minecraft.setScreen(parent);
			}
		});
		addRenderableWidget(done);

		updateManageButtons();
	}

	private void updateManageButtons() {
		boolean hasSelection = manageTag != null && manageTag.getValue() != null && !NONE.equals(manageTag.getValue());
		if (renameButton != null) renameButton.active = hasSelection;
		if (deleteButton != null) deleteButton.active = hasSelection;
	}

	private static String toggleLabel(String name, boolean on) {
		String safe = name != null ? name : "";
		return (on ? "[x] " : "[ ] ") + safe;
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
		WwConfig cfg = wWaypointsClient.getConfig();
		int darkness = cfg != null ? Math.max(0, Math.min(100, cfg.menuBackgroundDarknessPercent)) : 60;
		int alpha = (int) Math.round((darkness / 100.0) * 255.0);
		guiGraphics.fill(0, 0, this.width, this.height, (alpha << 24));

		int contentW = Math.min(this.width - 16, 420);
		int left = (this.width - contentW) / 2;
		int top = 22;
		int bottom = this.height - 10;
		int x0 = left - 6;
		int x1 = left + contentW + 6;
		guiGraphics.fill(x0, top - 6, x1, bottom, GlassyTheme.PANEL_BG);
		guiGraphics.renderOutline(x0, top - 6, x1 - x0, bottom - (top - 6), GlassyTheme.PANEL_BORDER);
		guiGraphics.fill(x0, top - 6, x1, top + 18, GlassyTheme.PANEL_HEADER_BG);

		super.render(guiGraphics, mouseX, mouseY, partialTick);
		GlassyDropdown.renderGlobalMenu(guiGraphics, mouseX, mouseY);

		int y = 14;
		guiGraphics.drawCenteredString(this.font, this.title, this.width / 2, y, 0xFFFFFFFF);

		String auto;
		if (autoTags == null || autoTags.isEmpty()) {
			auto = "Auto tags: (none)";
		} else {
			List<String> names = new ArrayList<>();
			for (String id : autoTags) {
				names.add(WwTags.displayName(cfg, id));
			}
			auto = "Auto tags: " + String.join(", ", names);
		}
		guiGraphics.drawCenteredString(this.font, Component.literal(auto), this.width / 2, 24, 0xFF8FA0B3);
	}

	@Override
	public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
		if (GlassyDropdown.handleGlobalClick(event)) {
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
		if (GlassyDropdown.handleGlobalScroll(mouseX, mouseY, deltaY)) {
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, deltaX, deltaY);
	}

	@Override
	public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
		if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE && GlassyDropdown.isAnyMenuOpen()) {
			GlassyDropdown.closeAnyMenu();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void onClose() {
		if (this.minecraft != null) {
			this.minecraft.setScreen(parent);
		}
	}
}
