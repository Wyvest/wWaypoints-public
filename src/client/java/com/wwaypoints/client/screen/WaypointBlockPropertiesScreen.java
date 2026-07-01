package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

final class WaypointBlockPropertiesScreen extends ScaledModalScreen {
	private final WaypointListScreen owner;
	private ToggleRowWidget blockDisplayToggle;
	private ToggleRowWidget throughWallsToggle;
	private PercentSlider fillOpacitySlider;
	private PercentSlider outlineOpacitySlider;

	WaypointBlockPropertiesScreen(WaypointListScreen owner) {
		super(owner, Component.literal("Block Properties"), 360, 198, 184);
		this.owner = owner;
	}

	@Override
	protected void initModal() {
		int rowH = 22;
		int gap = 8;
		int x = panelX + padding;
		int y = panelY + 34;
		int w = panelWidth - padding * 2;

		blockDisplayToggle = new ToggleRowWidget(x, y, w, rowH, "Block Display", this::blockDisplayEnabled, () -> {
			WaypointListBlockLabelEditActions.toggleBlockEnabled(owner);
			refreshState();
		});
		addModalWidget(blockDisplayToggle);
		y += rowH + gap;

		throughWallsToggle = new ToggleRowWidget(x, y, w, rowH, "Render Through Walls", this::renderThroughWalls, () -> {
			WaypointListBlockLabelEditActions.toggleRenderThroughBlocks(owner);
			refreshState();
		});
		addModalWidget(throughWallsToggle);
		y += rowH + gap;

		fillOpacitySlider = new PercentSlider(x, y, w, rowH,
			() -> WaypointListBlockOpacityController.getFillOpacityHeaderPercent(owner),
			value -> {
				WaypointListBlockOpacityController.setFillOpacityHeaderPercent(owner, value, true);
				owner.updateActionButtons();
			},
			value -> Component.literal("Fill Opacity: " + value + "%"),
			WaypointsClient.getConfig().fillOpacityPercent
		);
		addModalWidget(fillOpacitySlider);
		y += rowH + gap;

		outlineOpacitySlider = new PercentSlider(x, y, w, rowH,
			() -> WaypointListBlockOpacityController.getOutlineOpacityHeaderPercent(owner),
			value -> {
				WaypointListBlockOpacityController.setOutlineOpacityHeaderPercent(owner, value, true);
				owner.updateActionButtons();
			},
			value -> Component.literal("Outline Opacity: " + value + "%"),
			WaypointsClient.getConfig().outlineOpacityPercent
		);
		addModalWidget(outlineOpacitySlider);

		int buttonW = 104;
		int bottomY = panelY + panelHeight - padding - buttonHeight;
		addModalWidget(new UiButton(panelX + padding, bottomY, buttonW, buttonHeight, Component.literal("Apply to All"), this::applyToAll));
		addModalWidget(new UiButton(panelX + panelWidth - padding - 78, bottomY, 78, buttonHeight, Component.literal("Done"), this::closeToParent));
		refreshState();
	}

	@Override
	protected void renderModalContent(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
		BlockPropertiesUi.renderDisabledOverlay(this, graphics, blockDisplayEnabled(), throughWallsToggle, outlineOpacitySlider);
	}

	@Override
	protected int modalPanelBackground() {
		return BlockPropertiesUi.MODAL_BG;
	}

	@Override
	protected int modalHeaderBackground() {
		return BlockPropertiesUi.MODAL_HEADER_BG;
	}

	private void refreshState() {
		boolean blockEnabled = blockDisplayEnabled();
		boolean editable = blockEditable();
		BlockPropertiesUi.setActive(blockDisplayToggle, editable, editable && blockEnabled, throughWallsToggle, fillOpacitySlider, outlineOpacitySlider);
		owner.updateActionButtons();
	}

	private boolean blockDisplayEnabled() {
		return WaypointListBlockLabelEditActions.isBlockEnabled(owner);
	}

	private boolean renderThroughWalls() {
		return WaypointListBlockLabelEditActions.getCurrentEditRenderThroughWallsEffective(owner);
	}

	private boolean blockEditable() {
		return owner != null && !owner.isCurrentEditLocked() && !WaypointListBlockLabelEditActions.isDynamicYLocked(owner);
	}

	private void applyToAll() {
		if (owner == null || WaypointsClient.waypointManager == null) {
			return;
		}
		boolean blockEnabled = blockDisplayEnabled();
		boolean throughWalls = renderThroughWalls();
		int fillOpacity = Mth.clamp(WaypointListBlockOpacityController.getFillOpacityHeaderPercent(owner), 0, 100);
		int outlineOpacity = Mth.clamp(WaypointListBlockOpacityController.getOutlineOpacityHeaderPercent(owner), 0, 100);
		ModConfig cfg = WaypointsClient.getConfig();
		boolean globalThroughWalls = cfg != null && cfg.renderThroughWalls;
		int globalFillOpacity = cfg != null ? cfg.fillOpacityPercent : 10;
		int globalOutlineOpacity = cfg != null ? cfg.outlineOpacityPercent : 100;

		owner.pushUndoState();
		boolean changed = false;
		for (Waypoint waypoint : WaypointsClient.waypointManager.getInternal()) {
			if (!supportsBlockProperties(waypoint) || waypoint.isLocked()) {
				continue;
			}
			Waypoint.DisplayMode nextMode = displayModeWithBlock(waypoint.getDisplayMode(), blockEnabled);
			if (waypoint.getDisplayMode() != nextMode) {
				waypoint.setDisplayMode(nextMode);
				changed = true;
			}
			if (throughWalls == globalThroughWalls) {
				if (waypoint.hasRenderThroughWallsOverride()) {
					waypoint.clearRenderThroughWallsOverride();
					changed = true;
				}
			} else if (!waypoint.hasRenderThroughWallsOverride() || !Boolean.valueOf(throughWalls).equals(waypoint.getRenderThroughWallsOverride())) {
				waypoint.setRenderThroughWallsOverride(throughWalls);
				changed = true;
			}
			if (fillOpacity == globalFillOpacity) {
				if (waypoint.hasFillOpacityPercentOverride()) {
					waypoint.clearFillOpacityPercentOverride();
					changed = true;
				}
			} else if (!waypoint.hasFillOpacityPercentOverride() || waypoint.getFillOpacityPercentOverride() != fillOpacity) {
				waypoint.setFillOpacityPercentOverride(fillOpacity);
				changed = true;
			}
			if (outlineOpacity == globalOutlineOpacity) {
				if (waypoint.hasOutlineOpacityPercentOverride()) {
					waypoint.clearOutlineOpacityPercentOverride();
					changed = true;
				}
			} else if (!waypoint.hasOutlineOpacityPercentOverride() || waypoint.getOutlineOpacityPercentOverride() != outlineOpacity) {
				waypoint.setOutlineOpacityPercentOverride(outlineOpacity);
				changed = true;
			}
		}
		if (changed) {
			WaypointsClient.saveWaypoints();
			owner.updateActionButtons();
		}
	}

	private static boolean supportsBlockProperties(Waypoint waypoint) {
		return waypoint != null && waypoint.getType() != Waypoint.Type.GROUP && waypoint.getType() != Waypoint.Type.FOLDER;
	}

	private static Waypoint.DisplayMode displayModeWithBlock(Waypoint.DisplayMode current, boolean blockEnabled) {
		Waypoint.DisplayMode mode = WaypointListRules.normalizeDisplayMode(current);
		boolean labelEnabled = mode.includesLabel();
		if (blockEnabled) {
			return labelEnabled ? Waypoint.DisplayMode.BOTH : Waypoint.DisplayMode.BLOCK_ONLY;
		}
		return labelEnabled ? Waypoint.DisplayMode.LABEL_ONLY : Waypoint.DisplayMode.HIDDEN;
	}
}
