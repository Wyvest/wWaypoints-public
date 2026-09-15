package com.wwaypoints.client.screen;

import org.lwjgl.glfw.GLFW;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.UiScale;
import com.wwaypoints.render.LabelCompositionRenderer;
import com.wwaypoints.render.WaypointOverlayLabelRenderer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.input.KeyEvent;
// MouseButtonEvent - used fully qualified
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.client.gui.screens.Screen;

@Environment(EnvType.CLIENT)
public final class LabelScaleCurveScreen extends com.wwaypoints.client.compat.CompatScreen {
   private static final int PANEL_W = 680;
   private static final int PANEL_H = 520;
   private static final int PAD = 18;
   private static final int[] SAMPLE_DISTANCES = new int[]{10, 100, 1000};
   private static final int BASE_ICON_PX = 16;
   private static final int MIN_ICON_PX = 6;
   private static final int MAX_ICON_PX = 26;
   private static final float REF_DISTANCE = 50.0F;
   private static final double CHART_DIST_MIN = 5.0;
   private static final double CHART_DIST_MAX = 2000.0;
   private static final LabelScaleCurveScreen.Preset[] PRESETS = new LabelScaleCurveScreen.Preset[]{
      new LabelScaleCurveScreen.Preset("Flat", 0.01), new LabelScaleCurveScreen.Preset("Balanced", 0.1), new LabelScaleCurveScreen.Preset("Strong", 0.25)
   };
   private final Screen parent;
   private final ModConfig cfg;
   private final Waypoint previewWaypoint = new Waypoint(
      "scale_curve_preview", BlockPos.ZERO, "wWaypoint", 16777215, "minecraft:grass_block", false, Waypoint.Type.NORMAL
   );
   private float screenScale = 1.0F;
   private int panelX;
   private int panelY;
   private int panelW;
   private int panelH;
   private int[] presetRects = new int[0];

   public LabelScaleCurveScreen(Screen parent, ModConfig cfg) {
      super(Component.literal("Scale curve"));
      this.parent = parent;
      this.cfg = cfg;
   }

   protected void init() {
      this.clearWidgets();
      Minecraft mc = Minecraft.getInstance();
      this.screenScale = UiScale.menuScaleFactor(mc, WaypointsClient.getConfig());
      int actualW = mc.getWindow().getGuiScaledWidth();
      int actualH = mc.getWindow().getGuiScaledHeight();
      this.width = Math.max(1, Math.round(actualW / this.screenScale));
      this.height = Math.max(1, Math.round(actualH / this.screenScale));
      int maxW = Math.max(360, this.width - 40);
      int maxH = Math.max(300, this.height - 40);
      this.panelW = Math.min(680, maxW);
      this.panelH = Math.min(520, maxH);
      this.panelX = (this.width - this.panelW) / 2;
      this.panelY = (this.height - this.panelH) / 2;
      int rowH = 24;
      int btnAreaX = this.panelX + 18;
      int btnAreaW = this.panelW - 36;
      int gap = 10;
      int btnW = (btnAreaW - gap * (PRESETS.length - 1)) / PRESETS.length;
      int btnY = this.panelY + 48;
      this.presetRects = new int[PRESETS.length * 4];

      for (int i = 0; i < PRESETS.length; i++) {
         int idx = i;
         int bx = btnAreaX + i * (btnW + gap);
         this.presetRects[i * 4] = bx;
         this.presetRects[i * 4 + 1] = btnY;
         this.presetRects[i * 4 + 2] = btnW;
         this.presetRects[i * 4 + 3] = rowH;
         UiButton b = new UiButton(bx, btnY, btnW, rowH, Component.literal(PRESETS[i].label()), () -> {
            if (this.cfg != null) {
               this.cfg.waypointScaleExponent = PRESETS[idx].exponent();
               WaypointsClient.saveConfig();
            }
         });
         this.addRenderableWidget(b);
      }

      int doneW = 80;
      int doneY = this.panelY + this.panelH - 18 - rowH;
      UiButton done = new UiButton(
         this.panelX + this.panelW - 18 - doneW, doneY, doneW, rowH, Component.literal("Done"), this::closeScreen, true, UiButton.Style.PRIMARY
      );
      this.addRenderableWidget(done);
   }

   private int previewIconPxAt(int distance) {
      if (this.cfg == null) {
         return 16;
      } else {
         double exp = Mth.clamp(this.cfg.waypointScaleExponent, 0.0, 2.0);
         double distScale = Math.pow(50.0 / Math.max(0.01, (double)distance), exp);
         double desired = 16.0F * Math.max(0.05F, this.cfg.iconScale) * distScale;
         return (int)Math.round(Mth.clamp(desired, 6.0, 26.0));
      }
   }

   private int activePresetIndex() {
      if (this.cfg == null) {
         return -1;
      } else {
         double cur = this.cfg.waypointScaleExponent;
         int best = -1;
         double bestDelta = Double.POSITIVE_INFINITY;

         for (int i = 0; i < PRESETS.length; i++) {
            double d = Math.abs(PRESETS[i].exponent() - cur);
            if (d < bestDelta) {
               bestDelta = d;
               best = i;
            }
         }

         return bestDelta <= 0.03 ? best : -1;
      }
   }

   public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
      mouseX = Math.round(mouseX / this.screenScale);
      mouseY = Math.round(mouseY / this.screenScale);
      com.wwaypoints.client.compat.GuiCompat.pose(g).pushMatrix();
      com.wwaypoints.client.compat.GuiCompat.pose(g).scale(this.screenScale, this.screenScale);
      g.fill(0, 0, this.width, this.height, -1946157056);
      g.fill(this.panelX - 6, this.panelY - 6, this.panelX + this.panelW + 6, this.panelY + this.panelH + 6, 805306368);
      g.fill(this.panelX, this.panelY, this.panelX + this.panelW, this.panelY + this.panelH, -1341124592);
      com.wwaypoints.client.compat.GuiCompat.renderOutline(g, this.panelX, this.panelY, this.panelW, this.panelH, 822083583);
      g.fill(this.panelX, this.panelY, this.panelX + this.panelW, this.panelY + 24, -2145378272);
      g.drawCenteredString(this.font, this.title, this.panelX + this.panelW / 2, this.panelY + 8, -1381654);
      int active = this.activePresetIndex();
      if (active >= 0 && this.presetRects.length >= (active + 1) * 4) {
         int bx = this.presetRects[active * 4];
         int by = this.presetRects[active * 4 + 1];
         int bw = this.presetRects[active * 4 + 2];
         int bh = this.presetRects[active * 4 + 3];
         g.fill(bx + 2, by + bh - 2, bx + bw - 2, by + bh, -11756801);
      }

      int chartX = this.panelX + 18;
      int chartY = this.panelY + 98;
      int chartW = this.panelW - 36;
      int chartH = 110;
      g.fill(chartX, chartY, chartX + chartW, chartY + chartH, -15856114);
      com.wwaypoints.client.compat.GuiCompat.renderOutline(g, chartX, chartY, chartW, chartH, 822083583);
      g.fill(chartX + 1, chartY + 1, chartX + chartW - 1, chartY + 2, 553648127);
      g.fill(chartX + 1, chartY + chartH - 2, chartX + chartW - 1, chartY + chartH - 1, 553648127);
      double logSpan = Math.log(400.0);

      for (int xi = 0; xi < chartW - 2; xi++) {
         double t = (double)xi / (chartW - 2);
         double dist = 5.0 * Math.exp(t * logSpan);
         int px = this.previewIconPxAt((int)Math.round(dist));
         float yn = (float)(px - 6) / Math.max(1, 20);
         int py = chartY + chartH - 2 - Math.round(yn * (chartH - 4));
         g.fill(chartX + 1 + xi, py, chartX + 2 + xi, py + 2, -11756801);
      }

      int cellW2 = (this.panelW - 36) / SAMPLE_DISTANCES.length;

      for (int i = 0; i < SAMPLE_DISTANCES.length; i++) {
         int d = SAMPLE_DISTANCES[i];
         double t = Math.log(Math.max(5.0, Math.min(2000.0, (double)d)) / 5.0) / logSpan;
         int dotX = chartX + 1 + (int)Math.round(t * (chartW - 2));
         int px = this.previewIconPxAt(d);
         float yn = (float)(px - 6) / Math.max(1, 20);
         int dotY = chartY + chartH - 2 - Math.round(yn * (chartH - 4));
         int cellCx = this.panelX + 18 + i * cellW2 + cellW2 / 2;
         int guideTop = dotY + 4;
         int guideBottom = chartY + chartH + 6;
         int dash = 3;

         for (int yy = guideTop; yy < guideBottom; yy += dash * 2) {
            g.fill(dotX, yy, dotX + 1, Math.min(guideBottom, yy + dash), 1615633151);
         }

         int dxSign = Integer.signum(cellCx - dotX);
         if (dxSign != 0) {
            int steps = Math.abs(cellCx - dotX);

            for (int s = 0; s < steps; s++) {
               int y = guideBottom + s / 2;
               int x = dotX + dxSign * s;
               g.fill(x, y, x + 1, y + 1, 1615633151);
            }
         }

         g.fill(dotX - 2, dotY - 2, dotX + 3, dotY + 3, -1);
         String distChip = d >= 1000 ? d / 1000 + "km" : d + "m";
         int cw = this.font.width(distChip);
         g.fill(dotX - cw / 2 - 3, dotY - 18, dotX + cw / 2 + 3, dotY - 6, -1073741824);
         g.drawString(this.font, Component.literal(distChip), dotX - cw / 2, dotY - 16, -1, false);
      }

      int previewRowY = chartY + chartH + 22;
      int previewRowH = 176;
      int cellW = (this.panelW - 36) / SAMPLE_DISTANCES.length;
      g.fill(chartX, previewRowY, chartX + chartW, previewRowY + previewRowH, -15856114);
      com.wwaypoints.client.compat.GuiCompat.renderOutline(g, chartX, previewRowY, chartW, previewRowH, 822083583);

      for (int i = 1; i < SAMPLE_DISTANCES.length; i++) {
         int dx = chartX + i * cellW;
         g.fill(dx, previewRowY + 1, dx + 1, previewRowY + previewRowH - 1, 822083583);
      }

      if (this.cfg != null && this.cfg.defaultLabelComposition != null && this.minecraft != null) {
         Minecraft mc = this.minecraft;

         for (int i = 0; i < SAMPLE_DISTANCES.length; i++) {
            int d = SAMPLE_DISTANCES[i];
            int cx = this.panelX + 18 + i * cellW + cellW / 2;
            int labelStripH = 34;
            int cy = previewRowY + (previewRowH - labelStripH) / 2;
            float previewMag = 1.4F;
            g.enableScissor(chartX + i * cellW + 1, previewRowY + 1, chartX + (i + 1) * cellW, previewRowY + previewRowH - labelStripH);
            com.wwaypoints.client.compat.GuiCompat.pose(g).pushMatrix();
            com.wwaypoints.client.compat.GuiCompat.pose(g).translate(cx, cy);
            com.wwaypoints.client.compat.GuiCompat.pose(g).scale(previewMag, previewMag);
            com.wwaypoints.client.compat.GuiCompat.pose(g).translate(-cx, -cy);
            LabelCompositionRenderer.renderCompositionPreview(
               g, this.font, mc, this.cfg, this.cfg.defaultLabelComposition, this.previewWaypoint, cx, cy, d, this.cfg.iconScale
            );
            com.wwaypoints.client.compat.GuiCompat.pose(g).popMatrix();
            g.disableScissor();
            String distStr = d >= 1000 ? d / 1000 + " km" : d + " m";
            int px = this.previewIconPxAt(d);
            String sizeStr = px + (px != 6 && px != 26 ? " px" : " (clamp)");
            g.drawString(
               this.font,
               Component.literal(distStr),
               cx - this.font.width(distStr) / 2,
               previewRowY + previewRowH - 26,
               -4208688,
               false
            );
            g.drawString(
               this.font,
               Component.literal(sizeStr),
               cx - this.font.width(sizeStr) / 2,
               previewRowY + previewRowH - 14,
               -4473925,
               false
            );
         }
      }

      super.render(g, mouseX, mouseY, delta);
      com.wwaypoints.client.compat.GuiCompat.pose(g).popMatrix();
   }

   public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
      if (event != null && event.key() == GLFW.GLFW_KEY_ESCAPE) {
         this.closeScreen();
         return true;
      } else {
         return super.keyPressed(event);
      }
   }

   public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
      if (event != null) {
         event = new net.minecraft.client.input.MouseButtonEvent(event.x() / this.screenScale, event.y() / this.screenScale, event.buttonInfo());
      }

      return super.mouseClicked(event, doubleClick);
   }

   public boolean mouseDragged(net.minecraft.client.input.MouseButtonEvent event, double dragX, double dragY) {
      if (event != null) {
         event = new net.minecraft.client.input.MouseButtonEvent(event.x() / this.screenScale, event.y() / this.screenScale, event.buttonInfo());
      }

      return super.mouseDragged(event, dragX / this.screenScale, dragY / this.screenScale);
   }

   public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
      if (event != null) {
         event = new net.minecraft.client.input.MouseButtonEvent(event.x() / this.screenScale, event.y() / this.screenScale, event.buttonInfo());
      }

      return super.mouseReleased(event);
   }

   public boolean mouseScrolled(
      double mouseX,
      double mouseY,
      //? if >=1.20.2
      double deltaX,
      double deltaY
   ) {
      //? if <1.20.2
      //double deltaX = 0.0;
      //? if >=1.20.2 {
      return super.mouseScrolled(mouseX / this.screenScale, mouseY / this.screenScale, deltaX, deltaY);
      //?} else {
      /*return super.mouseScrolled(mouseX / this.screenScale, mouseY / this.screenScale, deltaY);
      *///?}
   }

   public void onClose() {
      this.closeScreen();
   }

   private void closeScreen() {
      Minecraft mc = Minecraft.getInstance();
      if (mc != null) {
         mc.setScreen(this.parent);
      }
   }

   @Environment(EnvType.CLIENT)
   private record Preset(String label, double exponent) {
   }
}
