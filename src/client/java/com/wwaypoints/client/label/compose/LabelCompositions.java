package com.wwaypoints.client.label.compose;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.ModConfig;
import java.util.ArrayList;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.util.Mth;

@Environment(EnvType.CLIENT)
public final class LabelCompositions {
   private static final java.util.List<String> STANDARD_LAYER_ORDER = java.util.List.of("icon", "text", "distance", "shape");

   private LabelCompositions() {
   }

   public static LabelComposition fromLegacy(ModConfig cfg) {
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
      icon.style.paddingPercent = legacyPaddingPercent(cfg);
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
         text.style.paddingPercent = legacyPaddingPercent(cfg);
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
      dist.style.paddingPercent = legacyPaddingPercent(cfg);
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

   private static int legacyPaddingPercent(ModConfig cfg) {
      return Mth.clamp(Math.round(cfg.labelBgPad * 10.0F), 0, 100);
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

   /**
    * Migrates an older composition to the current schema version. Currently a no-op; kept
    * as a single chokepoint so future schema bumps have one place to land.
    */
   public static LabelComposition migrate(LabelComposition c) {
      if (c == null) return null;
      if (c.layerOrder == null) {
         c.layerOrder = new ArrayList<>(java.util.List.of("icon", "text", "distance", "shape"));
      }
      // Ensure element styles are non-null when their element is non-null (defensive).
      if (c.icon != null && c.icon.style == null) c.icon.style = new ElementStyle();
      if (c.text != null && c.text.style == null) c.text.style = new ElementStyle();
      if (c.distance != null && c.distance.style == null) c.distance.style = new ElementStyle();
      if (c.shape != null && c.shape.style == null) c.shape.style = new ElementStyle();
      if (c.icon != null && c.icon.angleVisibility == null) c.icon.angleVisibility = new AngleVisibility();
      if (c.text != null && c.text.angleVisibility == null) c.text.angleVisibility = new AngleVisibility();
      if (c.distance != null && c.distance.angleVisibility == null) c.distance.angleVisibility = new AngleVisibility();
      if (c.shape != null && c.shape.angleVisibility == null) c.shape.angleVisibility = new AngleVisibility();
      c.schemaVersion = LabelComposition.CURRENT_SCHEMA_VERSION;
      return c;
   }

   /** Deep structural equality for two compositions. Used to distinguish pristine from customized. */
   public static boolean equals(LabelComposition a, LabelComposition b) {
      if (a == b) return true;
      if (a == null || b == null) return false;
      if (a.groupOffsetX != b.groupOffsetX) return false;
      if (a.groupOffsetY != b.groupOffsetY) return false;
      if (!java.util.Objects.equals(a.layerOrder, b.layerOrder)) return false;
      if (!equalsIcon(a.icon, b.icon)) return false;
      if (!equalsText(a.text, b.text)) return false;
      if (!equalsDist(a.distance, b.distance)) return false;
      if (!equalsShape(a.shape, b.shape)) return false;
      return true;
   }

   /**
    * Equality for reset-origin checks. The stylist can append hidden schema layers to a preset at
    * runtime; that bookkeeping must not make an unchanged preset look customized.
    */
   public static boolean equalsPresetOrigin(LabelComposition current, LabelComposition origin) {
      if (current == origin) return true;
      if (current == null || origin == null) return false;
      if (current.groupOffsetX != origin.groupOffsetX) return false;
      if (current.groupOffsetY != origin.groupOffsetY) return false;
      if (!java.util.Objects.equals(visibleLayerOrder(current, origin), visibleLayerOrder(origin, current))) return false;
      if (!equalsIcon(current.icon, origin.icon)) return false;
      if (!equalsText(current.text, origin.text)) return false;
      if (!equalsDist(current.distance, origin.distance)) return false;
      if (!equalsShape(current.shape, origin.shape)) return false;
      return true;
   }

   /**
    * Like {@link #equals(LabelComposition, LabelComposition)} but ignores the icon source/value
    * (icon.source, icon.iconId, icon.customIconFile). Picking a different icon source for a
    * waypoint isn't considered a Stylist-level customization for the purposes of the
    * "[Customized]" tag in the waypoint label preset dropdown.
    */
   public static boolean equalsIgnoringIconSource(LabelComposition a, LabelComposition b) {
      if (a == b) return true;
      if (a == null || b == null) return false;
      if (a.groupOffsetX != b.groupOffsetX) return false;
      if (a.groupOffsetY != b.groupOffsetY) return false;
      if (!java.util.Objects.equals(a.layerOrder, b.layerOrder)) return false;
      if (!equalsIconIgnoringSource(a.icon, b.icon)) return false;
      if (!equalsText(a.text, b.text)) return false;
      if (!equalsDist(a.distance, b.distance)) return false;
      if (!equalsShape(a.shape, b.shape)) return false;
      return true;
   }

   /**
    * Source fields are waypoint data, not shared preset styling. This ignores fields that resolve
    * content from a specific waypoint or user asset while still comparing layout, scale, colors,
    * visibility, opacity, and other visual styling.
    */
   public static boolean equalsIgnoringSourcedFields(LabelComposition a, LabelComposition b) {
      return equalsIgnoringSourcedFields(a, b, false);
   }

   /** Reset-source comparison that also ignores hidden layer-order bookkeeping added by the editor. */
   public static boolean equalsPresetOriginIgnoringSourcedFields(LabelComposition a, LabelComposition b) {
      return equalsIgnoringSourcedFields(a, b, true);
   }

   private static boolean equalsIgnoringSourcedFields(LabelComposition a, LabelComposition b, boolean presetOrigin) {
      if (a == b) return true;
      if (a == null || b == null) return false;
      if (a.groupOffsetX != b.groupOffsetX) return false;
      if (a.groupOffsetY != b.groupOffsetY) return false;
      if (presetOrigin) {
         if (!java.util.Objects.equals(visibleLayerOrder(a, b), visibleLayerOrder(b, a))) return false;
      } else if (!java.util.Objects.equals(a.layerOrder, b.layerOrder)) return false;
      if (!equalsIconIgnoringSource(a.icon, b.icon)) return false;
      if (!equalsTextIgnoringSource(a.text, b.text)) return false;
      if (!equalsDist(a.distance, b.distance)) return false;
      if (!equalsShape(a.shape, b.shape)) return false;
      return true;
   }

   public static LabelComposition copyWithSourcedFieldsFrom(LabelComposition styleSource, LabelComposition sourcedFieldSource) {
      LabelComposition out = deepCopy(styleSource);
      if (out == null || sourcedFieldSource == null) {
         return out;
      }
      preserveSourcedFields(out, sourcedFieldSource);
      return out;
   }

   public static void preserveSourcedFields(LabelComposition target, LabelComposition source) {
      if (target == null || source == null) {
         return;
      }
      if (target.icon != null && source.icon != null) {
         target.icon.source = source.icon.source;
         target.icon.iconId = source.icon.iconId;
         target.icon.customIconFile = source.icon.customIconFile;
      }
      if (target.text != null && source.text != null) {
         target.text.source = source.text.source;
         target.text.literalText = source.text.literalText;
      }
   }

   private static boolean equalsStyle(ElementStyle a, ElementStyle b) {
      if (a == b) return true;
      if (a == null || b == null) return false;
      return a.opacityPercent == b.opacityPercent
         && a.paddingPercent == b.paddingPercent
         && a.backgroundEnabled == b.backgroundEnabled
         && a.backgroundColorMode == b.backgroundColorMode
         && a.backgroundColorRgb == b.backgroundColorRgb
         && a.coloredFill == b.coloredFill
         && a.outlineEnabled == b.outlineEnabled
         && a.outlineThicknessPixels == b.outlineThicknessPixels
         && a.outlineThicknessPercent == b.outlineThicknessPercent
         && a.coloredOutline == b.coloredOutline
         && a.shadowEnabled == b.shadowEnabled
         && a.shadowOpacityPercent == b.shadowOpacityPercent;
   }

   private static java.util.List<String> visibleLayerOrder(LabelComposition composition, LabelComposition peer) {
      java.util.ArrayList<String> order = new java.util.ArrayList<>();
      appendVisibleLayerOrder(order, composition.layerOrder, composition, peer);
      appendVisibleLayerOrder(order, STANDARD_LAYER_ORDER, composition, peer);
      return order;
   }

   private static void appendVisibleLayerOrder(
      java.util.List<String> out,
      java.util.List<String> layerOrder,
      LabelComposition composition,
      LabelComposition peer
   ) {
      if (layerOrder == null) return;
      for (String kind : layerOrder) {
         if (kind == null || out.contains(kind)) continue;
         if (elementVisible(composition, kind) || elementVisible(peer, kind)) {
            out.add(kind);
         }
      }
   }

   private static boolean elementVisible(LabelComposition composition, String kind) {
      if (composition == null) return false;
      Object el = composition.elementForKind(kind);
      if (el instanceof IconElement ie) return ie.visible;
      if (el instanceof TextElement te) return te.visible;
      if (el instanceof DistanceElement de) return de.visible;
      if (el instanceof ShapeElement se) return se.visible;
      return false;
   }

   private static boolean equalsAngle(AngleVisibility a, AngleVisibility b) {
      if (a == b) return true;
      if (a == null || b == null) return false;
      return a.enabled == b.enabled
         && Float.compare(a.hideAngleDeg, b.hideAngleDeg) == 0
         && Float.compare(a.fadeAngleDeg, b.fadeAngleDeg) == 0;
   }

   private static boolean equalsIcon(IconElement a, IconElement b) {
      if (a == b) return true;
      if (a == null || b == null) return false;
      return a.visible == b.visible
         && a.hideWhenNear == b.hideWhenNear
         && a.showOnlyWhenFacing == b.showOnlyWhenFacing
         && a.source == b.source
         && java.util.Objects.equals(a.iconId, b.iconId)
         && java.util.Objects.equals(a.customIconFile, b.customIconFile)
         && a.capitalizeInitial == b.capitalizeInitial
         && a.squareBackground == b.squareBackground
         && a.offsetX == b.offsetX
         && a.offsetY == b.offsetY
         && Float.compare(a.scale, b.scale) == 0
         && equalsStyle(a.style, b.style)
         && equalsAngle(a.angleVisibility, b.angleVisibility);
   }

   private static boolean equalsIconIgnoringSource(IconElement a, IconElement b) {
      if (a == b) return true;
      if (a == null || b == null) return false;
      return a.visible == b.visible
         && a.hideWhenNear == b.hideWhenNear
         && a.showOnlyWhenFacing == b.showOnlyWhenFacing
         && a.capitalizeInitial == b.capitalizeInitial
         && a.squareBackground == b.squareBackground
         && a.offsetX == b.offsetX
         && a.offsetY == b.offsetY
         && Float.compare(a.scale, b.scale) == 0
         && equalsStyle(a.style, b.style)
         && equalsAngle(a.angleVisibility, b.angleVisibility);
   }

   private static boolean equalsTextIgnoringSource(TextElement a, TextElement b) {
      if (a == b) return true;
      if (a == null || b == null) return false;
      return a.visible == b.visible
         && a.hideWhenNear == b.hideWhenNear
         && a.showOnlyWhenFacing == b.showOnlyWhenFacing
         && a.offsetX == b.offsetX
         && a.offsetY == b.offsetY
         && Float.compare(a.scale, b.scale) == 0
         && equalsStyle(a.style, b.style)
         && equalsAngle(a.angleVisibility, b.angleVisibility);
   }

   private static boolean equalsText(TextElement a, TextElement b) {
      if (a == b) return true;
      if (a == null || b == null) return false;
      return a.visible == b.visible
         && a.hideWhenNear == b.hideWhenNear
         && a.showOnlyWhenFacing == b.showOnlyWhenFacing
         && a.source == b.source
         && java.util.Objects.equals(a.literalText, b.literalText)
         && a.offsetX == b.offsetX
         && a.offsetY == b.offsetY
         && Float.compare(a.scale, b.scale) == 0
         && equalsStyle(a.style, b.style)
         && equalsAngle(a.angleVisibility, b.angleVisibility);
   }

   private static boolean equalsDist(DistanceElement a, DistanceElement b) {
      if (a == b) return true;
      if (a == null || b == null) return false;
      return a.visible == b.visible
         && a.hideWhenNear == b.hideWhenNear
         && a.showOnlyWhenFacing == b.showOnlyWhenFacing
         && a.alwaysShow == b.alwaysShow
         && a.shortenDistance == b.shortenDistance
         && a.nearFadeBlocks == b.nearFadeBlocks
         && a.offsetX == b.offsetX
         && a.offsetY == b.offsetY
         && Float.compare(a.scale, b.scale) == 0
         && equalsStyle(a.style, b.style)
         && equalsAngle(a.angleVisibility, b.angleVisibility);
   }

   private static boolean equalsShape(ShapeElement a, ShapeElement b) {
      if (a == b) return true;
      if (a == null || b == null) return false;
      return a.visible == b.visible
         && a.hideWhenNear == b.hideWhenNear
         && a.showOnlyWhenFacing == b.showOnlyWhenFacing
         && a.type == b.type
         && a.offsetX == b.offsetX
         && a.offsetY == b.offsetY
         && Float.compare(a.scaleX, b.scaleX) == 0
         && Float.compare(a.scaleY, b.scaleY) == 0
         && a.rotationDeg == b.rotationDeg
         && a.fillRgb == b.fillRgb
         && a.coloredFill == b.coloredFill
         && a.fillOpacityPercent == b.fillOpacityPercent
         && a.outlineEnabled == b.outlineEnabled
         && a.outlineRgb == b.outlineRgb
         && a.coloredOutline == b.coloredOutline
         && a.outlineOpacityPercent == b.outlineOpacityPercent
         && a.outlineThicknessPercent == b.outlineThicknessPercent
         && equalsStyle(a.style, b.style)
         && equalsAngle(a.angleVisibility, b.angleVisibility);
   }

   /**
    * Takes over what someone else changed in {@code live} since {@code base}, except in the parts this
    * draft changed itself. Layers are updated in place because open controls keep editing them.
    */
   public static void takeOthersChanges(LabelComposition draft, LabelComposition base, LabelComposition live) {
      if (draft == null || base == null || live == null || equals(base, live)) return;
      if (draft.groupOffsetX == base.groupOffsetX) draft.groupOffsetX = live.groupOffsetX;
      if (draft.groupOffsetY == base.groupOffsetY) draft.groupOffsetY = live.groupOffsetY;
      if (java.util.Objects.equals(draft.layerOrder, base.layerOrder) && live.layerOrder != null) {
         draft.layerOrder = new ArrayList<>(live.layerOrder);
      }
      if (equalsIcon(draft.icon, base.icon)) draft.icon = copyIcon(draft.icon, live.icon);
      if (equalsText(draft.text, base.text)) draft.text = copyText(draft.text, live.text);
      if (equalsDist(draft.distance, base.distance)) draft.distance = copyDist(draft.distance, live.distance);
      if (equalsShape(draft.shape, base.shape)) draft.shape = copyShape(draft.shape, live.shape);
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
         c.icon = copyIcon(null, src.icon);
         c.text = copyText(null, src.text);
         c.distance = copyDist(null, src.distance);
         c.shape = copyShape(null, src.shape);
         return c;
      }
   }

   private static ElementStyle copyStyle(ElementStyle into, ElementStyle s) {
      if (s == null) {
         return new ElementStyle();
      } else {
         ElementStyle n = into != null ? into : new ElementStyle();
         n.opacityPercent = s.opacityPercent;
         n.paddingPercent = s.paddingPercent;
         n.backgroundEnabled = s.backgroundEnabled;
         n.backgroundColorMode = s.backgroundColorMode;
         n.backgroundColorRgb = s.backgroundColorRgb;
         n.coloredFill = s.coloredFill;
         n.outlineEnabled = s.outlineEnabled;
         n.outlineThicknessPixels = s.outlineThicknessPixels;
         n.outlineThicknessPercent = s.outlineThicknessPercent;
         n.coloredOutline = s.coloredOutline;
         n.shadowEnabled = s.shadowEnabled;
         n.shadowOpacityPercent = s.shadowOpacityPercent;
         return n;
      }
   }

   private static AngleVisibility copyAngle(AngleVisibility into, AngleVisibility a) {
      if (a == null) {
         return new AngleVisibility();
      } else {
         AngleVisibility n = into != null ? into : new AngleVisibility();
         n.enabled = a.enabled;
         n.hideAngleDeg = a.hideAngleDeg;
         n.fadeAngleDeg = a.fadeAngleDeg;
         return n;
      }
   }

   private static IconElement copyIcon(IconElement into, IconElement e) {
      if (e == null) {
         return null;
      } else {
         IconElement n = into != null ? into : new IconElement();
         n.visible = e.visible;
         n.hideWhenNear = e.hideWhenNear;
         n.showOnlyWhenFacing = e.showOnlyWhenFacing;
         n.source = e.source;
         n.iconId = e.iconId;
         n.customIconFile = e.customIconFile;
         n.capitalizeInitial = e.capitalizeInitial;
         n.squareBackground = e.squareBackground;
         n.offsetX = e.offsetX;
         n.offsetY = e.offsetY;
         n.scale = e.scale;
         n.style = copyStyle(n.style, e.style);
         n.angleVisibility = copyAngle(n.angleVisibility, e.angleVisibility);
         return n;
      }
   }

   private static TextElement copyText(TextElement into, TextElement e) {
      if (e == null) {
         return null;
      } else {
         TextElement n = into != null ? into : new TextElement();
         n.visible = e.visible;
         n.hideWhenNear = e.hideWhenNear;
         n.showOnlyWhenFacing = e.showOnlyWhenFacing;
         n.source = e.source;
         n.literalText = e.literalText;
         n.offsetX = e.offsetX;
         n.offsetY = e.offsetY;
         n.scale = e.scale;
         n.style = copyStyle(n.style, e.style);
         n.angleVisibility = copyAngle(n.angleVisibility, e.angleVisibility);
         return n;
      }
   }

   private static DistanceElement copyDist(DistanceElement into, DistanceElement e) {
      if (e == null) {
         return null;
      } else {
         DistanceElement n = into != null ? into : new DistanceElement();
         n.visible = e.visible;
         n.hideWhenNear = e.hideWhenNear;
         n.showOnlyWhenFacing = e.showOnlyWhenFacing;
         n.alwaysShow = e.alwaysShow;
         n.shortenDistance = e.shortenDistance;
         n.nearFadeBlocks = e.nearFadeBlocks;
         n.offsetX = e.offsetX;
         n.offsetY = e.offsetY;
         n.scale = e.scale;
         n.style = copyStyle(n.style, e.style);
         n.angleVisibility = copyAngle(n.angleVisibility, e.angleVisibility);
         return n;
      }
   }

   private static ShapeElement copyShape(ShapeElement into, ShapeElement e) {
      if (e == null) {
         return null;
      } else {
         ShapeElement n = into != null ? into : new ShapeElement();
         n.visible = e.visible;
         n.hideWhenNear = e.hideWhenNear;
         n.showOnlyWhenFacing = e.showOnlyWhenFacing;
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
         n.style = copyStyle(n.style, e.style);
         n.angleVisibility = copyAngle(n.angleVisibility, e.angleVisibility);
         return n;
      }
   }
}
