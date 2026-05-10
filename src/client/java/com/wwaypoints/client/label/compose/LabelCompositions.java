package com.wwaypoints.client.label.compose;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WwConfig;
import java.util.ArrayList;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;

@Environment(EnvType.CLIENT)
public final class LabelCompositions {
   private LabelCompositions() {
   }

   public static LabelComposition fromLegacy(WwConfig cfg) {
      LabelComposition c = new LabelComposition();
      IconElement icon = new IconElement();
      icon.visible = true;
      if (cfg.defaultLabelType == Waypoint.LabelType.ICON) {
         icon.source = IconElement.Source.BLOCK;
         icon.iconId = cfg.labelIconFallbackId != null ? cfg.labelIconFallbackId : "minecraft:grass_block";
      } else {
         icon.source = IconElement.Source.FIRST_LETTER;
      }

      icon.capitalizeInitial = cfg.initialAlwaysCapitalize;
      icon.squareBackground = cfg.initialSquareBackground;
      icon.scale = cfg.labelContentScale;
      icon.style.opacityPercent = cfg.labelOpacityPercent;
      icon.style.paddingPercent = Math.max(0, Math.min(100, Math.round(cfg.labelBgPad * 10.0F)));
      icon.style.backgroundEnabled = true;
      icon.style.backgroundColorMode = 0;
      icon.style.shadowEnabled = cfg.labelTextShadow != null ? cfg.labelTextShadow : true;
      icon.style.shadowOpacityPercent = cfg.labelTextShadowOpacityPercent;
      c.icon = icon;
      if (cfg.defaultLabelType == Waypoint.LabelType.TEXT) {
         TextElement text = new TextElement();
         text.visible = true;
         text.source = TextElement.Source.WAYPOINT_NAME;
         text.scale = cfg.labelContentScale;
         text.style.opacityPercent = cfg.labelOpacityPercent;
         text.style.paddingPercent = Math.max(0, Math.min(100, Math.round(cfg.labelBgPad * 10.0F)));
         text.style.backgroundEnabled = true;
         text.style.backgroundColorMode = 0;
         text.style.shadowEnabled = cfg.labelTextShadow != null ? cfg.labelTextShadow : true;
         text.style.shadowOpacityPercent = cfg.labelTextShadowOpacityPercent;
         c.text = text;
         c.icon.visible = false;
      }

      DistanceElement dist = new DistanceElement();
      dist.visible = cfg.showDistance;
      dist.alwaysShow = cfg.alwaysShowDistance;
      dist.scale = 1.0F;
      dist.style.opacityPercent = cfg.labelOpacityPercent;
      dist.style.paddingPercent = Math.max(0, Math.min(100, Math.round(cfg.labelBgPad * 10.0F)));
      dist.style.backgroundEnabled = true;
      dist.style.backgroundColorMode = 0;
      dist.style.shadowEnabled = cfg.labelTextShadow != null ? cfg.labelTextShadow : true;
      dist.style.shadowOpacityPercent = cfg.labelTextShadowOpacityPercent;
      c.distance = dist;
      c.layerOrder.clear();
      if (cfg.defaultLabelType == Waypoint.LabelType.TEXT) {
         c.layerOrder.add("text");
      } else {
         c.layerOrder.add("icon");
      }

      c.layerOrder.add("distance");
      return c;
   }

   public static LabelComposition defaultComposition() {
      LabelComposition c = new LabelComposition();
      IconElement icon = new IconElement();
      icon.visible = true;
      icon.source = IconElement.Source.FIRST_LETTER;
      icon.capitalizeInitial = true;
      icon.squareBackground = true;
      c.icon = icon;
      DistanceElement dist = new DistanceElement();
      dist.visible = true;
      dist.alwaysShow = true;
      c.distance = dist;
      c.layerOrder.clear();
      c.layerOrder.add("icon");
      c.layerOrder.add("distance");
      return c;
   }

   public static LabelComposition deepCopy(LabelComposition src) {
      if (src == null) {
         return null;
      } else {
         LabelComposition c = new LabelComposition();
         c.schemaVersion = src.schemaVersion;
         c.groupOffsetX = src.groupOffsetX;
         c.groupOffsetY = src.groupOffsetY;
         c.layerOrder = new ArrayList<>(src.layerOrder);
         c.icon = copyIcon(src.icon);
         c.text = copyText(src.text);
         c.distance = copyDist(src.distance);
         c.shape = copyShape(src.shape);
         return c;
      }
   }

   private static ElementStyle copyStyle(ElementStyle s) {
      if (s == null) {
         return new ElementStyle();
      } else {
         ElementStyle n = new ElementStyle();
         n.opacityPercent = s.opacityPercent;
         n.paddingPercent = s.paddingPercent;
         n.backgroundEnabled = s.backgroundEnabled;
         n.backgroundColorMode = s.backgroundColorMode;
         n.backgroundColorRgb = s.backgroundColorRgb;
         n.coloredFill = s.coloredFill;
         n.outlineEnabled = s.outlineEnabled;
         n.coloredOutline = s.coloredOutline;
         n.shadowEnabled = s.shadowEnabled;
         n.shadowOpacityPercent = s.shadowOpacityPercent;
         return n;
      }
   }

   private static AngleVisibility copyAngle(AngleVisibility a) {
      if (a == null) {
         return new AngleVisibility();
      } else {
         AngleVisibility n = new AngleVisibility();
         n.enabled = a.enabled;
         n.hideAngleDeg = a.hideAngleDeg;
         n.fadeAngleDeg = a.fadeAngleDeg;
         return n;
      }
   }

   private static IconElement copyIcon(IconElement e) {
      if (e == null) {
         return null;
      } else {
         IconElement n = new IconElement();
         n.visible = e.visible;
         n.source = e.source;
         n.iconId = e.iconId;
         n.customIconFile = e.customIconFile;
         n.capitalizeInitial = e.capitalizeInitial;
         n.squareBackground = e.squareBackground;
         n.offsetX = e.offsetX;
         n.offsetY = e.offsetY;
         n.scale = e.scale;
         n.style = copyStyle(e.style);
         n.angleVisibility = copyAngle(e.angleVisibility);
         return n;
      }
   }

   private static TextElement copyText(TextElement e) {
      if (e == null) {
         return null;
      } else {
         TextElement n = new TextElement();
         n.visible = e.visible;
         n.source = e.source;
         n.literalText = e.literalText;
         n.offsetX = e.offsetX;
         n.offsetY = e.offsetY;
         n.scale = e.scale;
         n.style = copyStyle(e.style);
         n.angleVisibility = copyAngle(e.angleVisibility);
         return n;
      }
   }

   private static DistanceElement copyDist(DistanceElement e) {
      if (e == null) {
         return null;
      } else {
         DistanceElement n = new DistanceElement();
         n.visible = e.visible;
         n.alwaysShow = e.alwaysShow;
         n.nearFadeBlocks = e.nearFadeBlocks;
         n.offsetX = e.offsetX;
         n.offsetY = e.offsetY;
         n.scale = e.scale;
         n.style = copyStyle(e.style);
         n.angleVisibility = copyAngle(e.angleVisibility);
         return n;
      }
   }

   private static ShapeElement copyShape(ShapeElement e) {
      if (e == null) {
         return null;
      } else {
         ShapeElement n = new ShapeElement();
         n.visible = e.visible;
         n.type = e.type;
         n.offsetX = e.offsetX;
         n.offsetY = e.offsetY;
         n.scaleX = e.scaleX;
         n.scaleY = e.scaleY;
         n.rotationDeg = e.rotationDeg;
         n.fillRgb = e.fillRgb;
         n.coloredFill = e.coloredFill;
         n.fillOpacityPercent = e.fillOpacityPercent;
         n.outlineEnabled = e.outlineEnabled;
         n.outlineRgb = e.outlineRgb;
         n.coloredOutline = e.coloredOutline;
         n.outlineOpacityPercent = e.outlineOpacityPercent;
         n.outlineThicknessPercent = e.outlineThicknessPercent;
         n.style = copyStyle(e.style);
         n.angleVisibility = copyAngle(e.angleVisibility);
         return n;
      }
   }
}
