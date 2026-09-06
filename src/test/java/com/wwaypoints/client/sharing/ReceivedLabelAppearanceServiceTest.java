package com.wwaypoints.client.sharing;

import com.google.gson.Gson;
import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.ModPaths;
import com.wwaypoints.client.SaveMigration;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointManager;
import com.wwaypoints.client.WaypointSharingCodec;
import com.wwaypoints.client.label.compose.IconElement;
import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.TextElement;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.client.label.preset.LabelPresetStore;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.*;

class ReceivedLabelAppearanceServiceTest {
    private static final Gson GSON = new Gson();
    @TempDir Path gameDir;
    private ModConfig previousConfig;
    private ModConfig testConfig;

    @BeforeEach
    void setUp() throws ReflectiveOperationException {
        var configField = WaypointsClient.class.getDeclaredField("config");
        configField.setAccessible(true);
        previousConfig = (ModConfig) configField.get(null);
        testConfig = new ModConfig();
        testConfig.receivedLabelAppearance = ReceivedLabelAppearance.BEST_FIT;
        configField.set(null, testConfig);
        ModPaths.setGameDirOverrideForTests(gameDir);
        SaveMigration.resetForTests();
        LabelPresetStore.resetForTests();
        ReceivedLabelAppearanceService.resetForTests();
    }

    @AfterEach
    void tearDown() throws ReflectiveOperationException {
        ReceivedLabelAppearanceService.resetForTests();
        LabelPresetStore.resetForTests();
        SaveMigration.resetForTests();
        ModPaths.setGameDirOverrideForTests(null);
        var configField = WaypointsClient.class.getDeclaredField("config");
        configField.setAccessible(true);
        configField.set(null, previousConfig);
    }

    @Test
    void adaptationKeepsSenderContentWhileCopyingLocalStyleIndependently() {
        LabelComposition incoming = composition(IconElement.Source.CUSTOM, "Sender's base");
        incoming.icon.iconId = "minecraft:diamond_block";
        incoming.icon.customIconFile = "sender-marker.png";
        LabelGlobals incomingGlobals = new LabelGlobals();
        LabelPreset preset = preset(IconElement.Source.CUSTOM);
        preset.composition.text.scale = 2.5f;
        preset.composition.icon.style.outlineEnabled = true;
        preset.globals.totalScale = 1.8f;
        var incomingBefore = GSON.toJsonTree(incoming);
        var globalsBefore = GSON.toJsonTree(incomingGlobals);
        var presetBefore = GSON.toJsonTree(preset);

        var adapted = ReceivedLabelAppearanceService.adapt(incoming, incomingGlobals, List.of(preset));

        assertNotNull(adapted);
        assertEquals("sender-marker.png", adapted.composition().icon.customIconFile);
        assertEquals("minecraft:diamond_block", adapted.composition().icon.iconId);
        assertEquals(TextElement.Source.LITERAL, adapted.composition().text.source);
        assertEquals("Sender's base", adapted.composition().text.literalText);
        assertEquals(2.5f, adapted.composition().text.scale);
        assertTrue(adapted.composition().icon.style.outlineEnabled);
        assertEquals(1.8f, adapted.globals().totalScale);
        assertNotSame(preset.composition.icon.style, adapted.composition().icon.style);
        assertNotSame(preset.globals.scaleAnchorSizes, adapted.globals().scaleAnchorSizes);
        adapted.composition().text.literalText = "Local edit";
        adapted.composition().icon.style.outlineEnabled = false;
        adapted.globals().scaleAnchorSizes[0] = 500;
        assertEquals(incomingBefore, GSON.toJsonTree(incoming));
        assertEquals(globalsBefore, GSON.toJsonTree(incomingGlobals));
        assertEquals(presetBefore, GSON.toJsonTree(preset));
    }

    @Test
    void blockIconContentAndMissingPresetGlobalsRetainSenderValues() {
        LabelComposition incoming = composition(IconElement.Source.BLOCK, "Mine");
        incoming.icon.iconId = "minecraft:gold_ore";
        LabelGlobals globals = new LabelGlobals();
        globals.totalScale = 1.6f;
        LabelPreset preset = preset(IconElement.Source.BLOCK);
        preset.globals = null;

        var adapted = ReceivedLabelAppearanceService.adapt(incoming, globals, List.of(preset));

        assertNotNull(adapted);
        assertEquals("minecraft:gold_ore", adapted.composition().icon.iconId);
        assertEquals(1.6f, adapted.globals().totalScale);
        assertNotSame(globals, adapted.globals());
    }

    @Test
    void unrelatedOrUnavailablePresetsFallBackWithoutChangingIncomingAppearance() {
        LabelComposition incoming = new LabelComposition();
        incoming.icon = new IconElement();
        LabelComposition textOnly = new LabelComposition();
        textOnly.text = new TextElement();
        LabelPreset unrelated = new LabelPreset("text", "Text", null, textOnly);
        var before = GSON.toJsonTree(incoming);

        assertNull(ReceivedLabelAppearanceService.adapt(incoming, new LabelGlobals(), List.of(unrelated)));
        assertNull(ReceivedLabelAppearanceService.adapt(incoming, null, List.of()));
        assertNull(ReceivedLabelAppearanceService.adapt(null, null, List.of(unrelated)));
        assertEquals(before, GSON.toJsonTree(incoming));
    }

    @Test
    void effectiveLabelAdaptsButBlockPropertiesAndResharedPayloadStayCanonical() {
        LabelPreset preset = preset(IconElement.Source.BLOCK);
        preset.composition.text.scale = 2.5f;
        preset.globals.totalScale = 1.8f;
        preset.blockRender = false;
        preset.blockThroughWalls = false;
        preset.fillOpacityPercent = 99;
        preset.outlineOpacityPercent = 99;
        preset.outlineThickness = 4f;
        preset.fixedColorRgb = 0xFF0000;
        preset.colorRule = ModConfig.DefaultColorRule.FIXED;
        LabelPresetStore.replaceMyPresets(List.of(preset));
        WaypointManager manager = new WaypointManager();
        Waypoint original = manager.createWaypointWithId("sender-appearance-test", new BlockPos(1, 2, 3),
            "Received", 0x44BBCC, "minecraft:diamond_block", false, Waypoint.Type.NORMAL);
        original.setLabelComposition(composition(IconElement.Source.BLOCK, "Sender's base"));
        original.setLabelGlobals(new LabelGlobals());
        original.setOutlineOpacityPercentOverride(43);
        original.setFillOpacityPercentOverride(27);
        original.setOutlineThicknessOverride(1.5f);
        original.setRenderThroughWallsOverride(true);
        Waypoint received = WaypointSharingCodec.importOneTime(manager,
            WaypointSharingCodec.snapshotWaypoint(manager, original), "appearance-test");
        assertNotNull(received);
        assertFalse(received.hasSourcePresetId(), "Received snapshots must not inherit a local creation preset");
        var before = WaypointSharingCodec.snapshotWaypoint(manager, received);
        assertEquals(1f, before.getAsJsonArray("items").get(0).getAsJsonObject()
            .getAsJsonObject("label").getAsJsonObject("customizations")
            .getAsJsonObject("composition").getAsJsonObject("text").get("scale").getAsFloat());
        ModConfig config = testConfig;

        LabelComposition effective = LabelPresetStore.effectiveComposition(received, config);

        assertEquals(2.5f, effective.text.scale);
        assertEquals(1.8f, LabelPresetStore.effectiveGlobals(received).totalScale);
        assertEquals(1f, received.getLabelGlobals().totalScale);
        assertEquals("Sender's base", effective.text.literalText);
        assertEquals(1f, received.getLabelComposition().text.scale);
        assertEquals(43, received.getOutlineOpacityPercentOverride());
        assertEquals(27, received.getFillOpacityPercentOverride());
        assertEquals(1.5f, received.getOutlineThicknessOverride());
        assertEquals(Boolean.TRUE, received.getRenderThroughWallsOverride());
        assertEquals(before, WaypointSharingCodec.snapshotWaypoint(manager, received));
        config.receivedLabelAppearance = ReceivedLabelAppearance.EXACT;
        assertSame(received.getLabelComposition(), LabelPresetStore.effectiveComposition(received, config));
        config.receivedLabelAppearance = ReceivedLabelAppearance.BEST_FIT;
        received.setSourcePresetId(preset.id);
        assertNull(ReceivedLabelAppearanceService.resolve(received, config));
    }

    private static LabelPreset preset(IconElement.Source source) {
        return new LabelPreset("test-local-preset", "Local preset", null, composition(source, "Preset text"));
    }

    private static LabelComposition composition(IconElement.Source source, String literal) {
        LabelComposition composition = new LabelComposition();
        composition.icon = new IconElement();
        composition.icon.source = source;
        composition.text = new TextElement();
        composition.text.source = TextElement.Source.LITERAL;
        composition.text.literalText = literal;
        return composition;
    }
}
