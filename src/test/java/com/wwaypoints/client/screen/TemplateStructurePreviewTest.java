package com.wwaypoints.client.screen;

import com.wwaypoints.client.BlockModelShape;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointTemplates;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TemplateStructurePreviewTest {
    private final String previousDev = System.getProperty(com.wwaypoints.client.dev.DeveloperPreviewState.ENABLE_PROPERTY);
    @org.junit.jupiter.api.BeforeEach void automaticCamera() {
        System.setProperty(com.wwaypoints.client.dev.DeveloperPreviewState.ENABLE_PROPERTY, "true");
        com.wwaypoints.client.dev.TemplatePreviewDevState.setCamera(com.wwaypoints.client.dev.TemplatePreviewDevState.Mode.AUTO);
    }
    @org.junit.jupiter.api.AfterEach void restoreCamera() {
        com.wwaypoints.client.dev.TemplatePreviewDevState.reset();
        if (previousDev == null) System.clearProperty(com.wwaypoints.client.dev.DeveloperPreviewState.ENABLE_PROPERTY);
        else System.setProperty(com.wwaypoints.client.dev.DeveloperPreviewState.ENABLE_PROPERTY, previousDev);
    }
    @Test void summaryCountsBlocksSeparatelyFromShapeBoxesAndRefreshesAfterSameTemplateEdit() {
        var template = template();
        template.group = new WaypointTemplates.Group();
        template.members.add(member(0, 0, 0));
        assertEquals("1 block - 1 x 1 x 1", TemplatePreviewRenderer.summary(template));
        template.members.add(member(4, 3, 2));
        assertEquals("2 blocks - 5 x 4 x 3", TemplatePreviewRenderer.summary(template));
        template.members.get(1).dx = 6;
        template.group = new WaypointTemplates.Group(); // Actual editor replaces a cloned group on the same template.
        assertEquals("2 blocks - 7 x 4 x 3", TemplatePreviewRenderer.summary(template));
        template.members.get(1).dx = 8;
        TemplateStructurePreview.invalidate(template);
        assertEquals("2 blocks - 9 x 4 x 3", TemplatePreviewRenderer.summary(template));
    }

    @Test void clumpChildrenAreRelativeToTemplateAnchorRatherThanClumpParent() {
        var template = template();
        var clump = member(100, 40, -20);
        clump.type = Waypoint.Type.CLUMP;
        var child = new WaypointTemplates.ClumpMember();
        child.dx = -3; child.dy = 2; child.dz = 8; child.colorRgb = 0xCC8844;
        clump.clumpMembers = List.of(child);
        template.members.add(clump);
        var geometry = TemplateStructureModel.build(template);
        assertEquals(1, geometry.boxes().size());
        var box = geometry.boxes().get(0);
        assertEquals(-3, box.x0()); assertEquals(2, box.y0()); assertEquals(8, box.z0());
        assertEquals(0xCC8844, box.rgb());
    }

    @Test void capturedShapesKeepSlabsAndRejectInvalidBoxesWithoutLosingTheMember() {
        var template = template();
        var slab = member(4, -2, 7);
        slab.blockModelShape = new BlockModelShape();
        var shape = new BlockModelShape.Box();
        shape.maxX = 1; shape.maxY = .5; shape.maxZ = 1;
        slab.blockModelShape.boxes.add(shape);
        template.members.add(slab);
        var invalid = member(0, 0, 0);
        invalid.blockModelShape = new BlockModelShape();
        var nan = new BlockModelShape.Box(); nan.minX = Double.NaN;
        invalid.blockModelShape.boxes.add(nan);
        template.members.add(invalid);
        var boxes = TemplateStructureModel.build(template).boxes();
        assertEquals(2, boxes.size());
        assertEquals(2, TemplateStructureModel.build(template).stats().blocks());
        assertEquals(-1.5, boxes.get(0).y1());
        assertEquals(1, boxes.get(1).x1());
        assertEquals(1, boxes.get(1).y1());
    }

    @Test void fittingCentersTheWholeStructureIncludingExtremeCoordinates() {
        var template = template();
        template.members.add(member(Integer.MIN_VALUE, -500, 12));
        template.members.add(member(Integer.MAX_VALUE, 1000, -90));
        var model = TemplateStructureModel.build(template);
        var view = TemplateStructureCamera.chooseView(model.boxes());
        double[] bounds = TemplateStructureCamera.bounds(model.boxes(), view);
        assertTrue(Double.isFinite(bounds[0] + bounds[1] + bounds[2] + bounds[3]));
        assertTrue(bounds[2] > bounds[0]);
        assertTrue(bounds[3] > bounds[1]);
        assertFalse(TemplateStructureRaster.build(model, 128).spans().isEmpty());
    }

    @Test void transparentGeometryIsIndependentOfMemberOrder() {
        var back = new TemplateStructureModel.Cuboid(0, 0, 0, 1, 1, 1, 0x2244FF);
        var front = new TemplateStructureModel.Cuboid(1, 1, 1, 2, 2, 2, 0xFF5522);
        var first = TemplateStructureRaster.build(new TemplateStructureModel.Model(List.of(back, front), 2, false), 96);
        var second = TemplateStructureRaster.build(new TemplateStructureModel.Model(List.of(front, back), 2, false), 96);
        assertEquals(first.spans(), second.spans());
        assertTrue(first.spans().stream().anyMatch(span -> (span.argb() >>> 24) > 0 && (span.argb() >>> 24) < 100));
    }

    @Test void largeModelsAggregateAllMembersInsteadOfTruncatingTheFarEnd() {
        var template = template();
        for (int i = 0; i < 5000; i++) template.members.add(member(i, i % 3, 0));
        var model = TemplateStructureModel.build(template);
        assertTrue(model.aggregated());
        assertEquals(5000, model.sourceBoxes());
        assertTrue(model.boxes().size() <= TemplateStructureModel.MAX_DETAIL_BOXES);
        assertEquals(0, model.boxes().stream().mapToDouble(TemplateStructureModel.Cuboid::x0).min().orElseThrow());
        assertEquals(5000, model.boxes().stream().mapToDouble(TemplateStructureModel.Cuboid::x1).max().orElseThrow());
        assertTrue(TemplateStructureRaster.build(model, 500).size() <= TemplateStructureRaster.MAX_SIZE);
    }

    @Test void emptyAndDegenerateTemplatesRemainSafe() {
        assertTrue(TemplateStructureModel.build(null).boxes().isEmpty());
        assertTrue(TemplateStructureRaster.build(TemplateStructureModel.build(template()), 0).spans().isEmpty());
        var template = template();
        var emptyClump = member(2, 3, 4); emptyClump.type = Waypoint.Type.CLUMP;
        emptyClump.clumpMembers = List.of(); template.members.add(emptyClump);
        assertEquals(1, TemplateStructureModel.build(template).boxes().size());
    }

    @Test void flatLayoutsUseTopDownWithJoinedTransparentFootprints() {
        var boxes = List.of(new TemplateStructureModel.Cuboid(0, -3, 0, 1, -2, 1, 0xFFFF00),
            new TemplateStructureModel.Cuboid(1, -3, 0, 2, -2, 1, 0xFFFF00));
        assertTrue(TemplateStructureCamera.chooseView(boxes).topDown());
        assertArrayEquals(new double[] {0, 0, 2, 1},
            TemplateStructureCamera.bounds(boxes, TemplateStructureCamera.chooseView(boxes)), 1e-8);
        var image = TemplateStructureDrawing.draw(boxes, 200);
        assertEquals(48, image.getRGB(100, 100) >>> 24);
        assertEquals(0, image.getRGB(0, 0) >>> 24);
    }

    @Test void multipleLayersUseStableObliqueCameraAndKeepOutlinesInsideFrame() {
        var boxes = List.of(new TemplateStructureModel.Cuboid(0, 0, 0, 1, 1, 1, 0x00FF00),
            new TemplateStructureModel.Cuboid(0, 1, 0, 1, 4, 1, 0xFFFF00));
        var view = TemplateStructureCamera.chooseView(boxes);
        assertFalse(view.topDown());
        assertEquals(view, TemplateStructureCamera.chooseView(boxes));
        var image = TemplateStructureDrawing.draw(boxes, 256);
        int colored = 0;
        for (int y = 0; y < 256; y++) for (int x = 0; x < 256; x++) {
            if ((image.getRGB(x, y) >>> 24) == 0) continue;
            colored++;
            assertTrue(x > 1 && x < 254 && y > 1 && y < 254);
        }
        assertTrue(colored > 100);
    }

    @Test void topDownCameraPreservesAnExplicitYawForExperimenting() {
        var view = new TemplateStructureCamera.View(Math.PI / 2, Math.PI / 2, true);
        var point = view.project(1, 2, 3);
        assertEquals(-3, point.x(), 1e-8);
        assertEquals(1, point.y(), 1e-8);
        assertEquals(2, point.depth(), 1e-8);
    }

    private static WaypointTemplates.Template template() {
        var template = new WaypointTemplates.Template();
        template.members = new ArrayList<>();
        return template;
    }

    private static WaypointTemplates.Member member(int x, int y, int z) {
        var member = new WaypointTemplates.Member();
        member.dx = x; member.dy = y; member.dz = z;
        member.type = Waypoint.Type.NORMAL; member.colorRgb = 0x66BBEE;
        return member;
    }
}
