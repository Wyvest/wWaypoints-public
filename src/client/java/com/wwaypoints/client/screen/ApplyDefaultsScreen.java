package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WwConfig;
import com.wwaypoints.client.WwTags;
import com.wwaypoints.wWaypointsClient;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public final class ApplyDefaultsScreen extends Screen {
	private static final String ALL = "__all__";

	private final Screen parent;

	private CycleButton<String> tagFilter;
	private CycleButton<String> groupFilter;

	private boolean onlyUnlocked = true;
	private boolean scopeWaypoints = true;
	private boolean scopeClumps = true;
	private boolean scopeGroups = true;

	private boolean applyDisplayMode = true;
	private boolean applyLabel = true;
	private boolean applyBlock = true;
	private boolean applyColor = true;

	public ApplyDefaultsScreen(Screen parent) {
		super(Component.literal("Apply Defaults"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		this.clearWidgets();
		int w = Math.min(this.width - 16, 460);
		int x = (this.width - w) / 2;
		int y = 34;
		int btnH = 20;
		int gap = 6;

		WwConfig cfg = wWaypointsClient.getConfig();
		WaypointManager manager = wWaypointsClient.waypointManager;

		List<String> tagValues = new ArrayList<>();
		tagValues.add(ALL);
		tagValues.addAll(WwTags.allTagIds(cfg));
		CycleButton.Builder<String> tagBuilder = CycleButton.builder(v -> Component.literal(v.equals(ALL) ? "Tag: All" : ("Tag: " + WwTags.displayName(cfg, v))), ALL);
		tagBuilder.withValues(tagValues);
		tagFilter = tagBuilder.create(x, y, w, btnH, Component.empty(), (b, v) -> {});
		addRenderableWidget(tagFilter);
		y += btnH + gap;

		List<Waypoint> groups = new ArrayList<>();
		for (Waypoint wp : manager.getWaypoints()) {
			if (wp != null && wp.getType() == Waypoint.Type.GROUP) {
				groups.add(wp);
			}
		}
		groups.sort(Comparator.comparing(g -> {
			String n = g.getName() != null ? g.getName().trim() : "";
			return n.toLowerCase(Locale.ROOT);
		}));
		List<String> groupValues = new ArrayList<>();
		groupValues.add(ALL);
		for (Waypoint g : groups) {
			groupValues.add(g.getId());
		}
		CycleButton.Builder<String> groupBuilder = CycleButton.builder(v -> {
			if (v.equals(ALL)) return Component.literal("Group: All");
			Waypoint g = manager.getById(v);
			String name = g != null && g.getName() != null ? g.getName().trim() : "";
			if (name.isEmpty()) name = "(Unnamed group)";
			return Component.literal("Group: " + name);
		}, ALL);
		groupBuilder.withValues(groupValues);
		groupFilter = groupBuilder.create(x, y, w, btnH, Component.empty(), (b, v) -> {});
		addRenderableWidget(groupFilter);
		y += btnH + gap + 10;

		Button unlocked = Button.builder(Component.literal(onOff("Only unlocked", onlyUnlocked)), b -> {
			onlyUnlocked = !onlyUnlocked;
			b.setMessage(Component.literal(onOff("Only unlocked", onlyUnlocked)));
		}).bounds(x, y, w, btnH).build();
		addRenderableWidget(unlocked);
		y += btnH + gap;

		Button scopes = Button.builder(Component.literal("Scope: " + scopeLabel()), b -> {
			cycleScopes();
			b.setMessage(Component.literal("Scope: " + scopeLabel()));
		}).bounds(x, y, w, btnH).build();
		addRenderableWidget(scopes);
		y += btnH + gap + 10;

		Button applyWhat = Button.builder(Component.literal("Apply: " + applyLabel()), b -> {
			cycleApplyWhat();
			b.setMessage(Component.literal("Apply: " + applyLabel()));
		}).bounds(x, y, w, btnH).build();
		addRenderableWidget(applyWhat);
		y += btnH + gap;

		Button apply = Button.builder(Component.literal("Apply Now"), b -> {
			if (this.minecraft == null) return;
			ConfirmScreen confirm = new ConfirmScreen(confirmed -> {
				if (confirmed) {
					applyDefaults();
				}
				this.minecraft.setScreen(this);
			}, Component.literal("Apply defaults to matching items?"), Component.literal("This overwrites existing settings."));
			this.minecraft.setScreen(confirm);
		}).bounds(x, y, w, btnH).build();
		addRenderableWidget(apply);

		Button close = Button.builder(Component.literal("Close"), b -> {
			if (this.minecraft != null) {
				this.minecraft.setScreen(parent);
			}
		}).bounds(x, this.height - 28, w, 20).build();
		addRenderableWidget(close);
	}

	private void cycleScopes() {
		if (scopeWaypoints && scopeClumps && scopeGroups) {
			scopeWaypoints = true;
			scopeClumps = false;
			scopeGroups = false;
			return;
		}
		if (scopeWaypoints && !scopeClumps && !scopeGroups) {
			scopeWaypoints = false;
			scopeClumps = true;
			scopeGroups = false;
			return;
		}
		if (!scopeWaypoints && scopeClumps && !scopeGroups) {
			scopeWaypoints = false;
			scopeClumps = false;
			scopeGroups = true;
			return;
		}
		scopeWaypoints = true;
		scopeClumps = true;
		scopeGroups = true;
	}

	private String scopeLabel() {
		List<String> parts = new ArrayList<>();
		if (scopeWaypoints) parts.add("Waypoints");
		if (scopeClumps) parts.add("Clumps");
		if (scopeGroups) parts.add("Groups");
		return parts.isEmpty() ? "(none)" : String.join(", ", parts);
	}

	private void cycleApplyWhat() {
		if (applyDisplayMode && applyLabel && applyBlock && applyColor) {
			applyDisplayMode = true;
			applyLabel = true;
			applyBlock = false;
			applyColor = false;
			return;
		}
		if (applyDisplayMode && applyLabel && !applyBlock && !applyColor) {
			applyDisplayMode = false;
			applyLabel = false;
			applyBlock = true;
			applyColor = true;
			return;
		}
		applyDisplayMode = true;
		applyLabel = true;
		applyBlock = true;
		applyColor = true;
	}

	private String applyLabel() {
		List<String> parts = new ArrayList<>();
		if (applyDisplayMode) parts.add("Display");
		if (applyLabel) parts.add("Label");
		if (applyBlock) parts.add("Block");
		if (applyColor) parts.add("Color");
		return parts.isEmpty() ? "(none)" : String.join(", ", parts);
	}

	private void applyDefaults() {
		WwConfig cfg = wWaypointsClient.getConfig();
		WaypointManager manager = wWaypointsClient.waypointManager;
		String tag = tagFilter != null ? tagFilter.getValue() : ALL;
		String group = groupFilter != null ? groupFilter.getValue() : ALL;

		for (Waypoint wp : manager.getWaypoints()) {
			if (wp == null) continue;
			if (wp.getType() == Waypoint.Type.NORMAL && !scopeWaypoints) continue;
			if (wp.getType() == Waypoint.Type.CLUMP && !scopeClumps) continue;
			if (wp.getType() == Waypoint.Type.GROUP && !scopeGroups) continue;
			if (wp.getType() != Waypoint.Type.NORMAL && wp.getType() != Waypoint.Type.CLUMP && wp.getType() != Waypoint.Type.GROUP) continue;
			if (onlyUnlocked && wp.isLocked()) continue;

			if (tag != null && !ALL.equals(tag) && !WwTags.matches(wp, tag)) continue;

			if (group != null && !ALL.equals(group)) {
				if (wp.getType() == Waypoint.Type.GROUP) {
					if (!group.equals(wp.getId())) continue;
				} else {
					String gid = manager.getGroupIdForWaypoint(wp.getId());
					if (gid == null || !gid.equals(group)) continue;
				}
			}

			WwConfig.TypeDefaults d = defaultsForType(cfg, wp.getType());
			if (d == null) continue;

			if (applyDisplayMode) {
				wp.setDisplayMode(d.displayMode != null ? d.displayMode : Waypoint.DisplayMode.BOTH);
			}

			if (applyLabel) {
				boolean labelEnabled = wp.getDisplayMode().includesLabel();
				if (labelEnabled) {
					Waypoint.LabelType lt = (d.labelType != null && d.labelType != Waypoint.LabelType.NONE) ? d.labelType : Waypoint.LabelType.INITIAL;
					wp.setLabelType(lt);
				}
				wp.setShowDistanceOverride(d.showDistance);
				if (d.iconScale != null && Float.isFinite(d.iconScale)) {
					wp.setIconScaleOverride(d.iconScale);
				} else {
					wp.clearIconScaleOverride();
				}
			}

			if (applyBlock) {
				wp.setRenderThroughWallsOverride(d.blockThroughWalls);
				if (d.outlineOpacityPercent >= 0) wp.setOutlineOpacityPercentOverride(d.outlineOpacityPercent); else wp.clearOutlineOpacityPercentOverride();
				if (d.fillOpacityPercent >= 0) wp.setFillOpacityPercentOverride(d.fillOpacityPercent); else wp.clearFillOpacityPercentOverride();
				if (d.outlineThickness != null && Float.isFinite(d.outlineThickness)) {
					wp.setOutlineThicknessOverride(d.outlineThickness);
				} else {
					wp.clearOutlineThicknessOverride();
				}
			}

			if (applyColor) {
				applyColorRule(cfg, manager, wp, d);
			}
		}

		wWaypointsClient.saveWaypoints();
	}

	private static WwConfig.TypeDefaults defaultsForType(WwConfig cfg, Waypoint.Type type) {
		if (cfg == null) return null;
		if (type == Waypoint.Type.CLUMP) return cfg.clumpDefaults;
		if (type == Waypoint.Type.GROUP) return cfg.groupDefaults;
		return cfg.singleWaypointDefaults;
	}

	private static void applyColorRule(WwConfig cfg, WaypointManager manager, Waypoint wp, WwConfig.TypeDefaults d) {
		WwConfig.DefaultColorRule rule = d.colorRule != null ? d.colorRule : WwConfig.DefaultColorRule.RANDOM;
		switch (rule) {
			case FIXED -> wp.setColor(d.fixedColorRgb);
			case RANDOM -> wp.setColor(wWaypointsClient.pickNewWaypointColor(wp.getType()));
			case INHERIT -> {
				if (wp.getType() == Waypoint.Type.GROUP) {
					wp.setColor(d.fixedColorRgb);
					return;
				}
				String gid = manager.getGroupIdForWaypoint(wp.getId());
				Waypoint group = gid != null ? manager.getById(gid) : null;
				if (group != null) {
					wp.setColor(group.getColor());
				}
			}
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
