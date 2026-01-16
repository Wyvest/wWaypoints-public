package com.wwaypoints.client.screen;

import com.wwaypoints.client.WwConfig;
import com.wwaypoints.client.WwTagRegistry;
import com.wwaypoints.client.WwTags;
import com.wwaypoints.wWaypointsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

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
	private Button createButton;

	private CycleButton<String> manageTag;
	private EditBox renameName;
	private Button renameButton;
	private Button deleteButton;

	private final List<Button> tagButtons = new ArrayList<>();

	public WaypointTagsScreen(Screen parent, List<String> selectedTagIds, List<String> autoTags, Consumer<List<String>> onApply) {
		super(Component.literal("Tags"));
		this.parent = parent;
		this.onApply = onApply != null ? onApply : ids -> {};
		this.autoTags = autoTags != null ? new ArrayList<>(autoTags) : List.of();
		this.selectedTagIds = new HashSet<>(selectedTagIds != null ? selectedTagIds : List.of());
	}

	@Override
	protected void init() {
		int contentW = Math.min(this.width - 16, 420);
		int left = (this.width - contentW) / 2;
		int top = 32;
		int rowH = 20;
		int gap = 6;

		WwConfig cfg = wWaypointsClient.getConfig();

		createName = new EditBox(this.font, left, top, contentW - 84 - gap, rowH, Component.literal("New tag"));
		createName.setHint(Component.literal("New tag..."));
		addRenderableWidget(createName);

		createButton = Button.builder(Component.literal("Create"), b -> {
			String id = WwTagRegistry.create(cfg, createName.getValue());
			if (id != null) {
				selectedTagIds.add(id);
				wWaypointsClient.saveConfig();
				this.minecraft.setScreen(new WaypointTagsScreen(parent, new ArrayList<>(selectedTagIds), autoTags, onApply));
			}
		}).bounds(left + (contentW - 84), top, 84, rowH).build();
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

		CycleButton.Builder<String> manageBuilder = CycleButton.builder(
			id -> Component.literal(id.equals(NONE) ? "(Select tag…)" : WwTagRegistry.nameForId(cfg, id)),
			NONE
		);
		manageBuilder.withValues(manageIds);
		manageTag = manageBuilder.create(left, top, contentW, rowH, Component.literal("Manage"), (btn, value) -> {
			if (!NONE.equals(value)) {
				renameName.setValue(WwTagRegistry.nameForId(cfg, value));
			} else {
				renameName.setValue("");
			}
			updateManageButtons();
		});
		addRenderableWidget(manageTag);
		top += rowH + gap;

		renameName = new EditBox(this.font, left, top, contentW - 84 - gap, rowH, Component.literal("Rename"));
		renameName.setHint(Component.literal("New name..."));
		addRenderableWidget(renameName);

		renameButton = Button.builder(Component.literal("Rename"), b -> {
			String id = manageTag.getValue();
			if (id == null || NONE.equals(id)) {
				return;
			}
			if (WwTagRegistry.rename(cfg, id, renameName.getValue())) {
				wWaypointsClient.saveConfig();
				this.minecraft.setScreen(new WaypointTagsScreen(parent, new ArrayList<>(selectedTagIds), autoTags, onApply));
			}
		}).bounds(left + (contentW - 84), top, 84, rowH).build();
		addRenderableWidget(renameButton);
		top += rowH + gap;

		deleteButton = Button.builder(Component.literal("Delete Tag"), b -> {
			String id = manageTag.getValue();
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
		}).bounds(left, top, contentW, rowH).build();
		addRenderableWidget(deleteButton);
		top += rowH + 14;

		for (WwConfig.CustomTag t : customTags) {
			boolean on = selectedTagIds.contains(t.id);
			Button btn = Button.builder(Component.literal(toggleLabel(t.name, on)), b -> {
				if (selectedTagIds.contains(t.id)) {
					selectedTagIds.remove(t.id);
				} else {
					selectedTagIds.add(t.id);
				}
				b.setMessage(Component.literal(toggleLabel(t.name, selectedTagIds.contains(t.id))));
			}).bounds(left, top, contentW, rowH).build();
			tagButtons.add(btn);
			addRenderableWidget(btn);
			top += rowH + gap;
		}

		Button done = Button.builder(Component.literal("Done"), b -> {
			this.onApply.accept(new ArrayList<>(selectedTagIds));
			if (this.minecraft != null) {
				this.minecraft.setScreen(parent);
			}
		}).bounds(left, this.height - 28, contentW, 20).build();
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
		guiGraphics.fill(0, 0, this.width, this.height, 0xA0000000);
		super.render(guiGraphics, mouseX, mouseY, partialTick);

		int y = 14;
		guiGraphics.drawCenteredString(this.font, this.title, this.width / 2, y, 0xFFFFFFFF);

		WwConfig cfg = wWaypointsClient.getConfig();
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
	public void onClose() {
		if (this.minecraft != null) {
			this.minecraft.setScreen(parent);
		}
	}
}
