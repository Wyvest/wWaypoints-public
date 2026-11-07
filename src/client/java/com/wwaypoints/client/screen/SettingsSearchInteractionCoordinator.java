package com.wwaypoints.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import org.lwjgl.glfw.GLFW;

final class SettingsSearchInteractionCoordinator {
   private SettingsSearchInteractionCoordinator() {
   }

   static void recordSearchEntry(SettingsScreen screen, String label, String description) {
      if (screen.searchIndexingMode && screen.searchIndexPage != null) {
         screen.searchState.recordEntry(screen.searchIndexPage, screen.searchIndexSection, label, description);
      }
   }

   static SettingsSearchJumpTarget findSearchJumpTargetAt(SettingsScreen screen, int mouseX, int mouseY) {
      return screen.searchState.jumpTargetAt(mouseX, mouseY, screen.contentScroll, screen.contentTop, screen.contentBottom);
   }

   static SettingsSearchJumpTarget findSearchJumpTargetForRow(SettingsScreen screen, RowText row) {
      return screen.searchState.jumpTargetForRow(screen.page, row);
   }

   static void renderJumpHighlight(SettingsScreen screen, GuiGraphics guiGraphics) {
      if (screen.jumpHighlightUntilMs <= 0L) return;
      SettingsSearchHighlight.Bounds bounds = SettingsShellRenderer.rowHighlightBounds(
         screen.contentCards, screen.rowTexts, screen.panelLeft, screen.panelRight,
         screen.jumpHighlightSection, screen.jumpHighlightLabel
      );
      if (bounds == null) {
         bounds = new SettingsSearchHighlight.Bounds(screen.jumpHighlightBaseX, screen.jumpHighlightBaseY,
            screen.jumpHighlightW, screen.jumpHighlightH, false, false);
      }
      boolean expired = SettingsAnimationRenderer.renderJumpHighlight(
         guiGraphics,
         screen.jumpHighlightUntilMs,
         bounds,
         screen.contentScroll,
         screen.contentTop,
         screen.contentBottom
      );
      if (expired) {
         screen.jumpHighlightUntilMs = 0L;
         screen.jumpHighlightBaseX = -1;
         screen.jumpHighlightBaseY = -1;
      }
   }

   static SettingsHeader findClickableHeaderAt(SettingsScreen screen, int mouseX, int mouseY) {
      return SettingsContentLayout.clickableHeaderAt(
         screen.headers,
         screen.screenFont(),
         mouseX,
         mouseY,
         screen.contentScroll,
         screen.contentTop,
         screen.contentBottom,
         screen.panelLeft
      );
   }

   static RowActionTarget findRowActionTargetAt(SettingsScreen screen, int mouseX, int mouseY) {
      return SettingsContentLayout.rowActionTargetAt(
         screen.rowActionTargets,
         mouseX,
         mouseY,
         screen.contentScroll,
         screen.contentTop,
         screen.contentBottom
      );
   }

   static void updatePointerCursor(SettingsScreen screen, int mouseX, int mouseY) {
      Minecraft minecraft = screen.minecraftClient();
      if (minecraft != null && minecraft.getWindow() != null) {
         long windowHandle = minecraft.getWindow().handle();
         boolean useHand = findClickableHeaderAt(screen, mouseX, mouseY) != null
            || findSearchJumpTargetAt(screen, mouseX, mouseY) != null
            || findRowActionTargetAt(screen, mouseX, mouseY) != null;
         if (useHand) {
            if (SettingsScreen.handCursorHandle == 0L) {
               SettingsScreen.handCursorHandle = GLFW.glfwCreateStandardCursor(221188);
            }

            if (SettingsScreen.handCursorHandle != 0L) {
               GLFW.glfwSetCursor(windowHandle, SettingsScreen.handCursorHandle);
            }
         } else {
            resetPointerCursor(screen);
         }
      }
   }

   static void resetPointerCursor(SettingsScreen screen) {
      Minecraft minecraft = screen.minecraftClient();
      if (minecraft != null && minecraft.getWindow() != null) {
         long windowHandle = minecraft.getWindow().handle();
         if (SettingsScreen.arrowCursorHandle == 0L) {
            SettingsScreen.arrowCursorHandle = GLFW.glfwCreateStandardCursor(221185);
         }

         GLFW.glfwSetCursor(windowHandle, SettingsScreen.arrowCursorHandle);
      }
   }
}







