package com.wwaypoints.client.sharing;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.label.compose.DistanceElement;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.ShapeElement;
import com.wwaypoints.client.label.compose.TextElement;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPreset;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class ReceivedLabelPresetMatcherTest {
    @Test
    void visibleLayerSemanticsOutrankStyleResemblance() {
        LabelComposition incoming = text();
        incoming.text.offsetY = 15;
        LabelPreset textPreset = preset("text", text());
        textPreset.composition.text.scale = 20;
        LabelPreset mixedPreset = preset("mixed", text());
        mixedPreset.composition.text.offsetY = 15;
        mixedPreset.composition.icon = new IconElement();

        assertSame(textPreset, match(incoming, mixedPreset, textPreset));
        assertSame(textPreset, match(incoming, preset("icon", icon(IconElement.Source.BLOCK)), textPreset));
    }

    @Test
    void iconSourceWinsOverSimilarTransformsAndColors() {
        LabelComposition incoming = icon(IconElement.Source.BLOCK);
        LabelPreset letter = preset("letter", icon(IconElement.Source.FIRST_LETTER));
        LabelPreset custom = preset("custom", icon(IconElement.Source.CUSTOM));
        LabelPreset block = preset("block", icon(IconElement.Source.BLOCK));
        block.composition.icon.scale = 10;
        block.composition.icon.offsetY = 100;

        assertSame(block, match(incoming, letter, custom, block));
    }

    @Test
    void shapeTypeWinsOverStyleDifferences() {
        LabelComposition incoming = shape(ShapeElement.Type.CIRCLE);
        LabelPreset square = preset("square", shape(ShapeElement.Type.SQUARE));
        LabelPreset circle = preset("circle", shape(ShapeElement.Type.CIRCLE));
        circle.composition.shape.scaleX = 20;

        assertSame(circle, match(incoming, square, circle));
    }

    @Test
    void hiddenBlockOnlyAndEmptyPresetsAreNotCandidates() {
        LabelPreset hidden = preset("hidden", text());
        hidden.visibleInLists = false;
        LabelPreset blockOnly = preset("block-only", text());
        blockOnly.blockOnly = true;
        LabelPreset empty = preset("empty", new LabelComposition());
        LabelPreset invisible = preset("invisible", text());
        invisible.composition.text.visible = false;
        LabelPreset usable = preset("usable", text());
        usable.composition.text.scale = 2;

        assertSame(usable, ReceivedLabelPresetMatcher.bestMatch(text(), null,
            Arrays.asList(null, hidden, blockOnly, empty, invisible, usable)));
    }

    @Test
    void layerOrderAndGlobalDistanceVisibilityDetermineVisibleSemantics() {
        LabelComposition incoming = text();
        LabelPreset hiddenIcon = preset("hidden-icon", text());
        hiddenIcon.composition.icon = new IconElement();
        hiddenIcon.composition.layerOrder = List.of("text", "distance");
        hiddenIcon.composition.distance = new DistanceElement();
        hiddenIcon.globals.showDistance = false;
        LabelPreset visibleIcon = preset("visible-icon", text());
        visibleIcon.composition.icon = new IconElement();

        assertSame(hiddenIcon, match(incoming, visibleIcon, hiddenIcon));
    }

    @Test
    void exactStyleAndLayoutArePreferredWithinSameSemantics() {
        LabelComposition incoming = text();
        incoming.text.scale = 1.5f;
        incoming.text.offsetY = 8;
        incoming.text.style.outlineEnabled = true;
        LabelPreset ordinary = preset("ordinary", text());
        LabelPreset matching = preset("matching", text());
        matching.composition.text.scale = 1.5f;
        matching.composition.text.offsetY = 8;
        matching.composition.text.style.outlineEnabled = true;

        assertSame(matching, match(incoming, ordinary, matching));
    }

    @Test
    void matchingScaleCurveWinsWhenCompositionsMatch() {
        LabelGlobals globals = new LabelGlobals();
        globals.scaleAnchorSizes = new int[]{40, 30, 20, 15, 10, 8, 8};
        LabelPreset ordinary = preset("ordinary", text());
        LabelPreset matching = preset("matching", text());
        matching.globals = LabelGlobals.copy(globals);

        assertSame(matching, ReceivedLabelPresetMatcher.bestMatch(text(), globals, List.of(ordinary, matching)));
    }

    @Test
    void waypointContentAndPresetBlockPropertiesDoNotInfluenceMatching() {
        LabelComposition incoming = icon(IconElement.Source.BLOCK);
        incoming.icon.iconId = "minecraft:gold_block";
        incoming.text = new TextElement();
        incoming.text.source = TextElement.Source.LITERAL;
        incoming.text.literalText = "Treasure";
        LabelPreset first = preset("first", icon(IconElement.Source.BLOCK));
        first.composition.text = new TextElement();
        first.composition.text.source = TextElement.Source.WAYPOINT_NAME;
        first.composition.text.literalText = "Home";
        first.blockRender = false;
        first.blockThroughWalls = true;
        first.fillOpacityPercent = 90;
        first.colorRule = ModConfig.DefaultColorRule.FIXED;
        first.fixedColorRgb = 0xFF0000;
        LabelPreset second = preset("second", incoming);

        assertSame(first, match(incoming, first, second));
    }

    @Test
    void exactTiesKeepLibraryOrderAndIgnorePresetIdentity() {
        LabelPreset first = preset("z", text());
        LabelPreset second = preset("a", text());

        assertSame(first, match(text(), first, second));
        assertSame(second, match(text(), second, first));
    }

    @Test
    void emptyAndUnrelatedLabelsHaveNoMeaningfulMatch() {
        LabelPreset candidate = preset("text", text());

        assertNull(ReceivedLabelPresetMatcher.bestMatch(null, null, List.of(candidate)));
        assertNull(match(new LabelComposition(), candidate));
        assertNull(match(icon(IconElement.Source.BLOCK), candidate));
        assertNull(ReceivedLabelPresetMatcher.bestMatch(text(), null, null));
        assertNull(match(text()));
    }

    @Test
    void nonFiniteValuesCannotPoisonRanking() {
        LabelPreset invalid = preset("invalid", text());
        invalid.composition.text.scale = Float.NaN;
        LabelPreset finite = preset("finite", text());

        assertSame(finite, match(text(), invalid, finite));
    }

    private static LabelPreset match(LabelComposition incoming, LabelPreset... candidates) {
        return ReceivedLabelPresetMatcher.bestMatch(incoming, new LabelGlobals(), List.of(candidates));
    }

    private static LabelPreset preset(String id, LabelComposition composition) {
        return new LabelPreset(id, id, null, composition);
    }

    private static LabelComposition text() {
        LabelComposition composition = new LabelComposition();
        composition.text = new TextElement();
        return composition;
    }

    private static LabelComposition icon(IconElement.Source source) {
        LabelComposition composition = new LabelComposition();
        composition.icon = new IconElement();
        composition.icon.source = source;
        return composition;
    }

    private static LabelComposition shape(ShapeElement.Type type) {
        LabelComposition composition = new LabelComposition();
        composition.shape = new ShapeElement();
        composition.shape.type = type;
        return composition;
    }
}
