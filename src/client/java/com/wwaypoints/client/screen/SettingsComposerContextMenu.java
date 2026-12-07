package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.label.compose.LabelComposition;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

final class SettingsComposerContextMenu {
	private static final int PAD = 4;
	private static final int ROW_H = 18;
	private static final int SCREEN_MARGIN = 4;

	private SettingsComposerContextMenu() {
	}

	static int width(Font font, List<ComposerContextAction> actions) {
		int w = 0;
		for (ComposerContextAction action : actions) {
			if (action != null && font != null) {
				w = Math.max(w, font.width(action.label));
			}
		}
		return Math.max(140, w + 24);
	}

	static int height(List<ComposerContextAction> actions) {
		return PAD * 2 + actions.size() * ROW_H;
	}

	static int fitToScreen(int anchor, int panelSize, int screenSize) {
		return UiRenderUtil.clampInt(anchor, SCREEN_MARGIN, Math.max(SCREEN_MARGIN, screenSize - panelSize - SCREEN_MARGIN));
	}

	static boolean contains(
		boolean active,
		List<ComposerContextAction> actions,
		Font font,
		int x,
		int y,
		double mouseX,
		double mouseY
	) {
		if (!active || actions.isEmpty()) {
			return false;
		}
		int w = width(font, actions);
		int h = height(actions);
		return mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
	}

	static boolean click(
		boolean active,
		List<ComposerContextAction> actions,
		Font font,
		int x,
		int y,
		double mouseX,
		double mouseY
	) {
		if (!active || actions.isEmpty() || !contains(active, actions, font, x, y, mouseX, mouseY)) {
			return false;
		}
		int idx = UiListViewport.rowIndexAt(mouseY, y + PAD, ROW_H, actions.size());
		if (idx >= 0) {
			ComposerContextAction action = actions.get(idx);
			if (action != null && action.enabled && action.action != null) {
				action.action.run();
			}
		}
		return true;
	}

	static boolean render(
		GuiGraphics g,
		Font font,
		List<ComposerContextAction> actions,
		int x,
		int y,
		int mouseX,
		int mouseY,
		boolean open,
		boolean closing,
		long openedAtMs,
		long closingAtMs,
		float closingFromEased,
		long animationMs
	) {
		if (!open || actions.isEmpty() || font == null) {
			return false;
		}
		int w = width(font, actions);
		int h = height(actions);
		long now = System.currentTimeMillis();
		float eased;
		if (!UiAnimations.enabled()) {
			eased = 1.0F;
		} else if (closing) {
			long elapsed = Math.max(0L, now - closingAtMs);
			float progress = Math.min(1.0F, (float) elapsed / (float) animationMs);
			float closeEase = (float)Math.pow(1.0F - progress, 5.0);
			eased = closingFromEased * closeEase;
			if (progress >= 1.0F) {
				return true;
			}
		} else {
			long elapsed = Math.max(0L, now - openedAtMs);
			float progress = Math.min(1.0F, (float) elapsed / (float) animationMs);
			eased = 1.0F - (float)Math.pow(1.0F - progress, 5.0);
		}
		int visibleH = Math.max(1, Math.round(h * eased));
		int alpha = Math.round(224.0F * eased);
		g.enableScissor(x - 2, y - 2, x + w + 2, y + visibleH + 2);
		int bodyBg = (alpha & 0xFF) << 24;
		g.fill(x - 1, y - 1, x + w + 1, y + h + 1, bodyBg);
		g.fill(x, y, x + w, y + h, (alpha & 0xFF) << 24);
		com.wwaypoints.client.compat.GuiCompat.renderOutline(g, x, y, w, h, Math.round(255.0F * eased) << 24 | 5020415);
		g.fill(x, y, x + w, y + 1, Math.round(255.0F * eased) << 24 | 5020415);
		int rowY = y + PAD;
		int textA = Math.round(255.0F * eased);
		for (ComposerContextAction action : actions) {
			if (action != null) {
				boolean hovered = action.enabled && mouseX >= x && mouseX <= x + w && mouseY >= rowY && mouseY < rowY + ROW_H;
				if (hovered) {
					g.fill(x + 1, rowY, x + w - 1, rowY + ROW_H, Math.round(51.0F * eased) << 24 | 5020415);
				}
				int rgb = !action.enabled ? 5592405 : (action.destructive ? 14510955 : 15132390);
				g.drawString(font, Component.literal(action.label), x + 10, rowY + 5, textA << 24 | rgb, false);
				rowY += ROW_H;
			}
		}
		g.disableScissor();
		return false;
	}

	static void open(SettingsScreen screen, int x, int y, List<ComposerContextAction> actions) {
		closeImmediate(screen);
		if (actions != null && !actions.isEmpty()) {
			screen.composerContextMenuOpen = true;
			screen.composerContextMenuX = fitToScreen(x, width(screen.screenFont(), actions), screen.width);
			screen.composerContextMenuY = fitToScreen(y, height(actions), screen.height);
			screen.composerContextMenuActions.addAll(actions);
			screen.composerContextMenuOpenedAtMs = System.currentTimeMillis();
		}
	}

	static void close(SettingsScreen screen) {
		if (!screen.composerContextMenuOpen || screen.composerContextMenuClosing) {
			return;
		}
		if (!UiAnimations.enabled()) {
			closeImmediate(screen);
			return;
		}
		long elapsed = Math.max(0L, System.currentTimeMillis() - screen.composerContextMenuOpenedAtMs);
		float progress = Math.min(1.0F, (float) elapsed / (float) SettingsScreen.COMPOSER_CTX_MENU_ANIM_MS);
		screen.composerContextMenuClosingFromEased = 1.0F - (float)Math.pow(1.0F - progress, 5.0);
		screen.composerContextMenuClosing = true;
		screen.composerContextMenuClosingAtMs = System.currentTimeMillis();
	}

	static void closeImmediate(SettingsScreen screen) {
		screen.composerContextMenuOpen = false;
		screen.composerContextMenuClosing = false;
		screen.composerContextMenuActions.clear();
	}

	static boolean active(SettingsScreen screen) {
		return screen.composerContextMenuOpen && !screen.composerContextMenuClosing;
	}

	static boolean handleClick(SettingsScreen screen, double mouseX, double mouseY) {
		if (click(
			active(screen),
			screen.composerContextMenuActions,
			screen.screenFont(),
			screen.composerContextMenuX,
			screen.composerContextMenuY,
			mouseX,
			mouseY
		)) {
			close(screen);
			return true;
		}
		return false;
	}

	static void render(SettingsScreen screen, GuiGraphics g, int mouseX, int mouseY) {
		if (render(
			g,
			screen.screenFont(),
			screen.composerContextMenuActions,
			screen.composerContextMenuX,
			screen.composerContextMenuY,
			mouseX,
			mouseY,
			screen.composerContextMenuOpen,
			screen.composerContextMenuClosing,
			screen.composerContextMenuOpenedAtMs,
			screen.composerContextMenuClosingAtMs,
			screen.composerContextMenuClosingFromEased,
			SettingsScreen.COMPOSER_CTX_MENU_ANIM_MS
		)) {
			closeImmediate(screen);
		}
	}

	static List<ComposerContextAction> buildLayerActions(SettingsScreen screen, ModConfig cfg, LabelComposition comp, String kind) {
		List<ComposerContextAction> actions = new ArrayList<>();
		boolean multi = screen.composerSelectionSize() >= 2 && screen.composerSelection.contains(kind);
		if (!multi) {
			actions.add(new ComposerContextAction("Bring to Front", false, true, () -> screen.composerMoveLayer(cfg, kind, Integer.MAX_VALUE)));
			actions.add(new ComposerContextAction("Send to Back", false, true, () -> screen.composerMoveLayer(cfg, kind, Integer.MIN_VALUE)));
			actions.add(
				new ComposerContextAction(
					screen.composerIsVisible(comp, kind) ? "Hide" : "Show", false, true, () -> {
						screen.composerToggleVisibilityPreserveY(cfg, comp, kind);
						screen.init();
					}
				)
			);
			{
				Object elH = screen.composerElementForKind(comp, kind);
				boolean hEnabledSingle = elH != null && SettingsComposerChangeCoordinator.elementNeedsCentering(screen, cfg, comp, List.of(kind), true, false);
				if (cfg == null || !cfg.labelStylistAlwaysCenterHorizontally) {
					actions.add(new ComposerContextAction("Center X", false, hEnabledSingle, () -> {
						if (SettingsComposerChangeCoordinator.centerElementKindsBounds(screen, cfg, comp, List.of(kind), true, false)) {
							SettingsComposerChangeCoordinator.save(screen, cfg, comp);
							screen.init();
						}
					}));
				}
				boolean vEnabledSingle = elH != null && SettingsComposerChangeCoordinator.elementNeedsCentering(screen, cfg, comp, List.of(kind), false, true);
				actions.add(new ComposerContextAction("Center Y", false, vEnabledSingle, () -> {
					if (SettingsComposerChangeCoordinator.centerElementKindsBounds(screen, cfg, comp, List.of(kind), false, true)) {
						SettingsComposerChangeCoordinator.save(screen, cfg, comp);
						screen.init();
					}
				}));
			}
			actions.add(new ComposerContextAction("Reset transforms", false, true, () -> {
				Object el = screen.composerElementForKind(comp, kind);
				if (el != null) {
					screen.composerSetOffsets(el, 0.0F, 0.0F);
					screen.composerSetElementScale(el, 1.0F);
					SettingsComposerChangeCoordinator.save(screen, cfg, comp);
				}
			}));
			return actions;
		} else {
			List<String> group = new ArrayList<>(screen.composerSelection);
			boolean anyVisible = false;

			for (String g : group) {
				if (screen.composerIsVisible(comp, g)) {
					anyVisible = true;
					break;
				}
			}

			boolean targetHide = anyVisible;
			actions.add(new ComposerContextAction(targetHide ? "Hide selected" : "Show selected", false, true, () -> {
				for (String gx : group) {
					if (screen.composerIsVisible(comp, gx) == targetHide) {
						screen.composerToggleVisibilityPreserveY(cfg, comp, gx);
					}
				}
				screen.init();
			}));
			boolean hEnabled = SettingsComposerChangeCoordinator.elementNeedsCentering(screen, cfg, comp, group, true, false);
			boolean vEnabled = SettingsComposerChangeCoordinator.elementNeedsCentering(screen, cfg, comp, group, false, true);
			if (cfg == null || !cfg.labelStylistAlwaysCenterHorizontally) {
				actions.add(new ComposerContextAction("Center X", false, hEnabled, () -> {
					if (SettingsComposerChangeCoordinator.centerElementKindsBounds(screen, cfg, comp, group, true, false)) {
						SettingsComposerChangeCoordinator.save(screen, cfg, comp);
						screen.init();
					}
				}));
			}
			actions.add(new ComposerContextAction("Center Y", false, vEnabled, () -> {
				if (SettingsComposerChangeCoordinator.centerElementKindsBounds(screen, cfg, comp, group, false, true)) {
					SettingsComposerChangeCoordinator.save(screen, cfg, comp);
					screen.init();
				}
			}));
			actions.add(new ComposerContextAction("Reset transforms", false, true, () -> {
				for (String gx : group) {
					Object el = screen.composerElementForKind(comp, gx);
					if (el != null) {
						screen.composerSetOffsets(el, 0.0F, 0.0F);
						screen.composerSetElementScale(el, 1.0F);
					}
				}

				SettingsComposerChangeCoordinator.save(screen, cfg, comp);
			}));
			return actions;
		}
	}

	static List<ComposerContextAction> buildCanvasActions(SettingsScreen screen, ModConfig cfg, LabelComposition comp) {
		List<ComposerContextAction> actions = new ArrayList<>();
		boolean hasSelection = !screen.composerSelection.isEmpty();
		actions.add(new ComposerContextAction("Select All", false, true, () -> {
			List<String> kinds = screen.composerKinds(comp);
			screen.composerSelection.clear();

			for (String k : kinds) {
				screen.composerSelection.add(k);
			}

			screen.composerSelectedKind = screen.composerSelection.isEmpty() ? "" : screen.composerSelection.iterator().next();
			screen.init();
		}));
		actions.add(new ComposerContextAction("Clear Selection", false, hasSelection, () -> {
			screen.composerSelectClear();
			screen.init();
		}));
		boolean viewChanged = SettingsComposerCanvasViewport.canvasViewChanged(screen);
		actions.add(new ComposerContextAction("Reset view", false, viewChanged, () -> SettingsComposerCanvasViewport.resetCanvasView(screen)));
		actions.add(new ComposerContextAction(
			(screen.composerCenterGuides ? "Hide" : "Show") + " guides", false, true, () -> screen.composerCenterGuides = !screen.composerCenterGuides
		));
		actions.add(new ComposerContextAction(
			(screen.composerCheckerboard ? "Hide" : "Show") + " checker", false, true, () -> screen.composerCheckerboard = !screen.composerCheckerboard
		));
		return actions;
	}
}







