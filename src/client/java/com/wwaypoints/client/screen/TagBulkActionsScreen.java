package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WwConfig;
import com.wwaypoints.client.WwTags;
import com.wwaypoints.wWaypointsClient;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class TagBulkActionsScreen extends Screen {
	private static final String NONE = "__none__";

	private enum BulkAction {
		SET_DISPLAY_MODE("Set Display Mode"),
		SET_COLOR("Set Color (#RRGGBB)"),
		SET_SHOW_DISTANCE("Set Show Distance"),
		SET_BLOCK_THROUGH_WALLS("Set Block Through Walls"),
		MOVE_TO_GROUP("Move To Group"),
		LOCK("Lock"),
		UNLOCK("Unlock"),
		DELETE("Delete");

		final String label;

		BulkAction(String label) {
			this.label = label;
		}
	}

	private final Screen parent;

	private CycleButton<String> tagChoice;
	private CycleButton<BulkAction> actionChoice;
	private Button includeLockedToggle;

	private CycleButton<Waypoint.DisplayMode> displayModeChoice;
	private EditBox colorHex;
	private CycleButton<Boolean> showDistanceChoice;
	private CycleButton<Boolean> blockThroughWallsChoice;
	private CycleButton<String> targetGroupChoice;

	private boolean includeLocked;

	public TagBulkActionsScreen(Screen parent) {
		super(Component.literal("Bulk Actions"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		int contentW = Math.min(this.width - 16, 460);
		int left = (this.width - contentW) / 2;
		int y = 32;
		int rowH = 20;
		int gap = 6;

		WwConfig cfg = wWaypointsClient.getConfig();

		List<String> tags = new ArrayList<>();
		tags.add(NONE);
		tags.addAll(WwTags.allTagIds(cfg));

		CycleButton.Builder<String> tagBuilder = CycleButton.builder(
			id -> Component.literal(id.equals(NONE) ? "(Select tag…)" : WwTags.displayName(cfg, id)),
			NONE
		);
		tagBuilder.withValues(tags);
		tagChoice = tagBuilder.create(left, y, contentW, rowH, Component.literal("Tag"), (btn, value) -> {});
		addRenderableWidget(tagChoice);
		y += rowH + gap;

		CycleButton.Builder<BulkAction> actionBuilder = CycleButton.builder(a -> Component.literal(a.label), BulkAction.SET_DISPLAY_MODE);
		actionBuilder.withValues(List.of(BulkAction.values()));
		actionChoice = actionBuilder.create(left, y, contentW, rowH, Component.literal("Action"), (btn, value) -> updateVisibility());
		addRenderableWidget(actionChoice);
		y += rowH + gap;

		includeLockedToggle = Button.builder(Component.literal(onOff("Include locked", includeLocked)), b -> {
			includeLocked = !includeLocked;
			b.setMessage(Component.literal(onOff("Include locked", includeLocked)));
		}).bounds(left, y, contentW, rowH).build();
		addRenderableWidget(includeLockedToggle);
		y += rowH + 12;

		CycleButton.Builder<Waypoint.DisplayMode> modeBuilder = CycleButton.builder(m -> Component.literal(m.name()), Waypoint.DisplayMode.BOTH);
		modeBuilder.withValues(List.of(Waypoint.DisplayMode.BOTH, Waypoint.DisplayMode.LABEL_ONLY, Waypoint.DisplayMode.BLOCK_ONLY, Waypoint.DisplayMode.HIDDEN));
		displayModeChoice = modeBuilder.create(left, y, contentW, rowH, Component.literal("Display Mode"), (btn, value) -> {});
		addRenderableWidget(displayModeChoice);
		y += rowH + gap;

		colorHex = new EditBox(this.font, left, y, contentW, rowH, Component.literal("Color"));
		colorHex.setHint(Component.literal("#RRGGBB"));
		addRenderableWidget(colorHex);
		y += rowH + gap;

		CycleButton.Builder<Boolean> onOffBuilder = CycleButton.builder(v -> Component.literal(Boolean.TRUE.equals(v) ? "ON" : "OFF"), Boolean.TRUE);
		onOffBuilder.withValues(List.of(Boolean.TRUE, Boolean.FALSE));
		showDistanceChoice = onOffBuilder.create(left, y, contentW, rowH, Component.literal("Show Distance"), (btn, value) -> {});
		addRenderableWidget(showDistanceChoice);
		y += rowH + gap;

		CycleButton.Builder<Boolean> onOffBuilder2 = CycleButton.builder(v -> Component.literal(Boolean.TRUE.equals(v) ? "ON" : "OFF"), Boolean.TRUE);
		onOffBuilder2.withValues(List.of(Boolean.TRUE, Boolean.FALSE));
		blockThroughWallsChoice = onOffBuilder2.create(left, y, contentW, rowH, Component.literal("Block Through Walls"), (btn, value) -> {});
		addRenderableWidget(blockThroughWallsChoice);
		y += rowH + gap;

		targetGroupChoice = buildGroupChoice(left, y, contentW, rowH);
		addRenderableWidget(targetGroupChoice);
		y += rowH + 14;

		Button apply = Button.builder(Component.literal("Apply"), b -> applyBulkAction())
			.bounds(left, y, contentW, rowH).build();
		addRenderableWidget(apply);

		Button close = Button.builder(Component.literal("Close"), b -> {
			if (this.minecraft != null) {
				this.minecraft.setScreen(parent);
			}
		}).bounds(left, this.height - 28, contentW, 20).build();
		addRenderableWidget(close);

		updateVisibility();
	}

	private CycleButton<String> buildGroupChoice(int x, int y, int w, int h) {
		WaypointManager manager = wWaypointsClient.waypointManager;
		List<Waypoint> groups = new ArrayList<>();
		for (Waypoint wp : manager.getWaypoints()) {
			if (wp != null && wp.getType() == Waypoint.Type.GROUP) {
				groups.add(wp);
			}
		}
		groups.sort(Comparator.comparing(wp -> {
			String n = wp.getName() != null ? wp.getName().trim() : "";
			return n.toLowerCase(Locale.ROOT);
		}));

		List<String> ids = new ArrayList<>();
		ids.add(NONE);
		for (Waypoint g : groups) {
			ids.add(g.getId());
		}

		CycleButton.Builder<String> builder = CycleButton.builder(id -> {
			if (id.equals(NONE)) {
				return Component.literal("(Ungroup)");
			}
			Waypoint group = manager.getById(id);
			if (group == null) {
				return Component.literal("(Missing group)");
			}
			String n = group.getName() != null ? group.getName().trim() : "";
			if (n.isEmpty()) n = "(Unnamed group)";
			return Component.literal(n);
		}, NONE);
		builder.withValues(ids);
		return builder.create(x, y, w, h, Component.literal("Group"), (btn, value) -> {});
	}

	private void updateVisibility() {
		BulkAction action = actionChoice != null ? actionChoice.getValue() : BulkAction.SET_DISPLAY_MODE;
		boolean showMode = action == BulkAction.SET_DISPLAY_MODE;
		boolean showColor = action == BulkAction.SET_COLOR;
		boolean showDist = action == BulkAction.SET_SHOW_DISTANCE;
		boolean showWalls = action == BulkAction.SET_BLOCK_THROUGH_WALLS;
		boolean showGroup = action == BulkAction.MOVE_TO_GROUP;

		if (displayModeChoice != null) displayModeChoice.visible = showMode;
		if (colorHex != null) colorHex.visible = showColor;
		if (showDistanceChoice != null) showDistanceChoice.visible = showDist;
		if (blockThroughWallsChoice != null) blockThroughWallsChoice.visible = showWalls;
		if (targetGroupChoice != null) targetGroupChoice.visible = showGroup;
	}

	private void applyBulkAction() {
		String tagId = tagChoice != null ? tagChoice.getValue() : NONE;
		if (tagId == null || NONE.equals(tagId)) {
			return;
		}

		BulkAction action = actionChoice != null ? actionChoice.getValue() : BulkAction.SET_DISPLAY_MODE;
		if (action == BulkAction.DELETE && this.minecraft != null) {
			ConfirmScreen confirm = new ConfirmScreen(confirmed -> {
				if (confirmed) {
					applyBulkActionInternal(tagId, action);
				}
				this.minecraft.setScreen(this);
			}, Component.literal("Delete matching items?"), Component.literal("This cannot be undone."));
			this.minecraft.setScreen(confirm);
			return;
		}

		applyBulkActionInternal(tagId, action);
	}

	private void applyBulkActionInternal(String tagId, BulkAction action) {
		WaypointManager manager = wWaypointsClient.waypointManager;
		List<Waypoint> snapshot = new ArrayList<>(manager.getWaypoints());

		int changed = 0;
		for (Waypoint wp : snapshot) {
			if (wp == null) continue;
			if (wp.getType() != Waypoint.Type.NORMAL && wp.getType() != Waypoint.Type.CLUMP && wp.getType() != Waypoint.Type.GROUP) continue;
			if (!includeLocked && wp.isLocked()) continue;
			if (!WwTags.matches(wp, tagId)) continue;

			switch (action) {
				case SET_DISPLAY_MODE -> {
					Waypoint.DisplayMode dm = displayModeChoice != null ? displayModeChoice.getValue() : Waypoint.DisplayMode.BOTH;
					wp.setDisplayMode(dm);
					if (wp.getDisplayMode().includesLabel() && wp.getLabelType() == Waypoint.LabelType.NONE) {
						wp.setLabelType(Waypoint.LabelType.INITIAL);
					}
					changed++;
				}
				case SET_COLOR -> {
					Integer rgb = parseRgb(colorHex != null ? colorHex.getValue() : null);
					if (rgb != null) {
						wp.setColor(rgb);
						changed++;
					}
				}
				case SET_SHOW_DISTANCE -> {
					Boolean v = showDistanceChoice != null ? showDistanceChoice.getValue() : Boolean.TRUE;
					wp.setShowDistanceOverride(Boolean.TRUE.equals(v));
					changed++;
				}
				case SET_BLOCK_THROUGH_WALLS -> {
					Boolean v = blockThroughWallsChoice != null ? blockThroughWallsChoice.getValue() : Boolean.TRUE;
					wp.setRenderThroughWallsOverride(Boolean.TRUE.equals(v));
					changed++;
				}
				case MOVE_TO_GROUP -> {
					if (wp.getType() == Waypoint.Type.GROUP) {
						continue;
					}
					String groupId = targetGroupChoice != null ? targetGroupChoice.getValue() : NONE;
					if (groupId == null || NONE.equals(groupId)) {
						manager.removeWaypointFromGroup(wp.getId());
						changed++;
						continue;
					}
					Waypoint group = manager.getById(groupId);
					if (group != null && group.getType() == Waypoint.Type.GROUP) {
						if (manager.addMemberToGroup(group, wp)) {
							changed++;
						}
					}
				}
				case LOCK -> {
					wp.setLocked(true);
					changed++;
				}
				case UNLOCK -> {
					wp.setLocked(false);
					changed++;
				}
				case DELETE -> {
					manager.removeWaypoint(wp);
					changed++;
				}
			}
		}

		if (changed > 0) {
			wWaypointsClient.saveWaypoints();
			if (parent instanceof WaypointListScreen list) {
				list.requestRefresh();
			}
		}
	}

	private static Integer parseRgb(String hex) {
		if (hex == null) {
			return null;
		}
		String s = hex.trim();
		if (s.startsWith("#")) {
			s = s.substring(1);
		}
		if (s.length() != 6) {
			return null;
		}
		try {
			return Integer.parseInt(s, 16) & 0xFFFFFF;
		} catch (Exception ignored) {
			return null;
		}
	}

	private static String onOff(String label, boolean on) {
		return label + ": " + (on ? "ON" : "OFF");
	}

	@Override
	public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
		guiGraphics.fill(0, 0, this.width, this.height, 0xA0000000);
		super.render(guiGraphics, mouseX, mouseY, partialTick);
		guiGraphics.drawCenteredString(this.font, this.title, this.width / 2, 14, 0xFFFFFFFF);
	}

	@Override
	public void onClose() {
		if (this.minecraft != null) {
			this.minecraft.setScreen(parent);
		}
	}
}
