package com.wwaypoints.client.sharing;

import com.wwaypoints.client.label.compose.AngleVisibility;
import com.wwaypoints.client.label.compose.ElementStyle;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPreset;
import java.util.List;
import java.util.Objects;

/** Matches label appearance without consulting preset block properties or waypoint-bound content. */
public final class ReceivedLabelPresetMatcher {
    private static final List<String> KINDS = List.of("icon", "text", "distance", "shape");

    private ReceivedLabelPresetMatcher() {}

    /**
     * Visible layer semantics outrank any style difference. Equal matches retain library list order.
     * A preset must share at least one visible layer; otherwise retaining the sender's label is safer.
     */
    public static LabelPreset bestMatch(LabelComposition incoming, LabelGlobals globals, List<LabelPreset> candidates) {
        int incomingMask = visibleMask(incoming, globals);
        if (incomingMask == 0 || candidates == null) return null;
        LabelPreset best = null;
        int bestSemantic = Integer.MAX_VALUE;
        double bestStyle = Double.POSITIVE_INFINITY;
        for (LabelPreset candidate : candidates) {
            if (candidate == null || !candidate.visibleInLists || candidate.blockOnly) continue;
            int candidateMask = visibleMask(candidate.composition, candidate.globals);
            int shared = incomingMask & candidateMask;
            if (shared == 0) continue;
            int semantic = Integer.bitCount(incomingMask ^ candidateMask) * 8;
            if ((shared & 1) != 0 && iconSource(incoming) != iconSource(candidate.composition)) semantic += 2;
            if ((shared & 8) != 0 && incoming.shape.type != candidate.composition.shape.type) semantic++;
            double style = compositionDistance(incoming, candidate.composition, shared)
                + globalsDistance(globals, candidate.globals);
            if (semantic < bestSemantic || (semantic == bestSemantic && style < bestStyle)) {
                best = candidate;
                bestSemantic = semantic;
                bestStyle = style;
            }
        }
        return best;
    }

    private static int visibleMask(LabelComposition composition, LabelGlobals globals) {
        if (composition == null) return 0;
        List<String> order = composition.layerOrder != null ? composition.layerOrder : KINDS;
        int mask = 0;
        if (order.contains("icon") && composition.icon != null && composition.icon.visible) mask |= 1;
        if (order.contains("text") && composition.text != null && composition.text.visible) mask |= 2;
        if (order.contains("distance") && composition.distance != null && composition.distance.visible
            && (globals == null || globals.showDistance)) mask |= 4;
        if (order.contains("shape") && composition.shape != null && composition.shape.visible) mask |= 8;
        return mask;
    }

    private static IconElement.Source iconSource(LabelComposition composition) {
        return composition.icon.source != null ? composition.icon.source : IconElement.Source.FIRST_LETTER;
    }

    private static double compositionDistance(LabelComposition a, LabelComposition b, int shared) {
        double distance = difference(a.groupOffsetX, b.groupOffsetX, 16) + difference(a.groupOffsetY, b.groupOffsetY, 16);
        if ((shared & 1) != 0) {
            var x = a.icon;
            var y = b.icon;
            distance += transform(x.offsetX, x.offsetY, x.scale, y.offsetX, y.offsetY, y.scale)
                + styleDistance(x.style, y.style) + angleDistance(x.angleVisibility, y.angleVisibility)
                + mismatch(x.hideWhenNear, y.hideWhenNear) + mismatch(x.showOnlyWhenFacing, y.showOnlyWhenFacing)
                + mismatch(x.squareBackground, y.squareBackground) + mismatch(x.capitalizeInitial, y.capitalizeInitial);
        }
        if ((shared & 2) != 0) {
            var x = a.text;
            var y = b.text;
            distance += transform(x.offsetX, x.offsetY, x.scale, y.offsetX, y.offsetY, y.scale)
                + styleDistance(x.style, y.style) + angleDistance(x.angleVisibility, y.angleVisibility)
                + mismatch(x.hideWhenNear, y.hideWhenNear) + mismatch(x.showOnlyWhenFacing, y.showOnlyWhenFacing);
        }
        if ((shared & 4) != 0) {
            var x = a.distance;
            var y = b.distance;
            distance += transform(x.offsetX, x.offsetY, x.scale, y.offsetX, y.offsetY, y.scale)
                + styleDistance(x.style, y.style) + angleDistance(x.angleVisibility, y.angleVisibility)
                + mismatch(x.hideWhenNear, y.hideWhenNear) + mismatch(x.showOnlyWhenFacing, y.showOnlyWhenFacing)
                + mismatch(x.alwaysShow, y.alwaysShow) + mismatch(x.shortenDistance, y.shortenDistance)
                + difference(x.nearFadeBlocks, y.nearFadeBlocks, 20);
        }
        if ((shared & 8) != 0) {
            var x = a.shape;
            var y = b.shape;
            distance += transform(x.offsetX, x.offsetY, x.scaleX, y.offsetX, y.offsetY, y.scaleX)
                + difference(x.scaleY, y.scaleY, 1) + rotationDistance(x.rotationDeg, y.rotationDeg)
                + styleDistance(x.style, y.style) + angleDistance(x.angleVisibility, y.angleVisibility)
                + mismatch(x.hideWhenNear, y.hideWhenNear) + mismatch(x.showOnlyWhenFacing, y.showOnlyWhenFacing)
                + mismatch(x.coloredFill, y.coloredFill) + difference(x.fillOpacityPercent, y.fillOpacityPercent, 100)
                + mismatch(x.outlineEnabled, y.outlineEnabled);
            if (!x.coloredFill && !y.coloredFill) distance += rgbDistance(x.fillRgb, y.fillRgb);
            if (x.outlineEnabled && y.outlineEnabled) {
                distance += mismatch(x.coloredOutline, y.coloredOutline)
                    + difference(x.outlineOpacityPercent, y.outlineOpacityPercent, 100)
                    + difference(x.outlineThicknessPercent, y.outlineThicknessPercent, 100);
                if (!x.coloredOutline && !y.coloredOutline) distance += rgbDistance(x.outlineRgb, y.outlineRgb);
            }
        }
        // Only ordering of visible shared layers affects resemblance; hidden editor layers do not.
        for (int i = 0; i < KINDS.size(); i++) {
            for (int j = i + 1; j < KINDS.size(); j++) {
                if ((shared & (1 << i)) == 0 || (shared & (1 << j)) == 0) continue;
                List<String> orderA = a.layerOrder != null ? a.layerOrder : KINDS;
                List<String> orderB = b.layerOrder != null ? b.layerOrder : KINDS;
                distance += mismatch(orderA.indexOf(KINDS.get(i)) < orderA.indexOf(KINDS.get(j)),
                    orderB.indexOf(KINDS.get(i)) < orderB.indexOf(KINDS.get(j)));
            }
        }
        return distance;
    }

    private static double transform(float ax, float ay, float scaleA, float bx, float by, float scaleB) {
        return difference(ax, bx, 16) + difference(ay, by, 16) + difference(scaleA, scaleB, 1);
    }

    private static double styleDistance(ElementStyle a, ElementStyle b) {
        if (a == null) a = new ElementStyle();
        if (b == null) b = new ElementStyle();
        double distance = mismatch(a.backgroundEnabled, b.backgroundEnabled)
            + mismatch(a.outlineEnabled, b.outlineEnabled) + mismatch(a.shadowEnabled, b.shadowEnabled);
        if (a.backgroundEnabled && b.backgroundEnabled) {
            distance += difference(a.opacityPercent, b.opacityPercent, 100)
                + difference(a.paddingPercent, b.paddingPercent, 100)
                + mismatch(a.backgroundColorMode, b.backgroundColorMode) + mismatch(a.coloredFill, b.coloredFill);
            if (!a.coloredFill && !b.coloredFill) distance += rgbDistance(a.backgroundColorRgb, b.backgroundColorRgb);
        }
        if (a.outlineEnabled && b.outlineEnabled) {
            distance += mismatch(a.coloredOutline, b.coloredOutline)
                + difference(a.outlineThicknessPixels, b.outlineThicknessPixels, 4)
                + difference(a.outlineThicknessPercent, b.outlineThicknessPercent, 100);
        }
        if (a.shadowEnabled && b.shadowEnabled) distance += difference(a.shadowOpacityPercent, b.shadowOpacityPercent, 100);
        return distance;
    }

    private static double angleDistance(AngleVisibility a, AngleVisibility b) {
        if (a == null) a = new AngleVisibility();
        if (b == null) b = new AngleVisibility();
        return mismatch(a.enabled, b.enabled) + (a.enabled && b.enabled
            ? difference(a.hideAngleDeg, b.hideAngleDeg, 180) + difference(a.fadeAngleDeg, b.fadeAngleDeg, 180) : 0);
    }

    private static double globalsDistance(LabelGlobals a, LabelGlobals b) {
        if (a == null) a = new LabelGlobals();
        if (b == null) b = new LabelGlobals();
        return difference(a.totalScale, b.totalScale, 1)
            + difference(a.labelContentScale, b.labelContentScale, 1)
            + difference(a.distanceContentScale, b.distanceContentScale, 1)
            + difference(a.labelEyeOffset, b.labelEyeOffset, 4)
            + mismatch(a.showDistance, b.showDistance) + mismatch(a.alwaysShowDistance, b.alwaysShowDistance)
            + nullableDifference(a.labelFadeStartBlocks, b.labelFadeStartBlocks, 64)
            + nullableDifference(a.labelFadeEndBlocks, b.labelFadeEndBlocks, 64)
            + mismatch(a.colorLabels, b.colorLabels) + mismatch(a.textShadow, b.textShadow)
            + difference(a.textShadowOpacityPercent, b.textShadowOpacityPercent, 100)
            + difference(a.textShadowDarkenMul, b.textShadowDarkenMul, 1)
            + mismatch(a.alwaysCenterHorizontally, b.alwaysCenterHorizontally)
            + arrayDistance(a.scaleAnchorDistances, b.scaleAnchorDistances, 100)
            + arrayDistance(a.scaleAnchorSizes, b.scaleAnchorSizes, 32);
    }

    private static double arrayDistance(int[] a, int[] b, double range) {
        if (a == b) return 0;
        if (a == null || b == null) return 1;
        double distance = difference(a.length, b.length, 7);
        for (int i = 0; i < Math.min(a.length, b.length); i++) distance += difference(a[i], b[i], range);
        return distance;
    }

    private static double nullableDifference(Float a, Float b, double range) {
        if (a == null || b == null) return mismatch(a, b);
        return difference(a, b, range);
    }

    private static double rgbDistance(int a, int b) {
        return (difference((a >> 16) & 255, (b >> 16) & 255, 255)
            + difference((a >> 8) & 255, (b >> 8) & 255, 255) + difference(a & 255, b & 255, 255)) / 3;
    }

    private static double rotationDistance(int a, int b) {
        int delta = Math.abs(Math.floorMod(a, 360) - Math.floorMod(b, 360));
        return Math.min(delta, 360 - delta) / 180.0;
    }

    private static double difference(double a, double b, double range) {
        if (Double.compare(a, b) == 0) return 0;
        if (!Double.isFinite(a) || !Double.isFinite(b)) return 1;
        return Math.min(1, Math.abs(a - b) / range);
    }

    private static int mismatch(Object a, Object b) {
        return Objects.equals(a, b) ? 0 : 1;
    }
}
