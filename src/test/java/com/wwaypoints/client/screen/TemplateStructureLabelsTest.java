package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointTemplateService;
import com.wwaypoints.client.WaypointTemplates;
import java.util.List;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TemplateStructureLabelsTest {
    @Test void mapPreviewPreservesTheCapturedStyle() {
        var member = new WaypointTemplates.Member();
        member.name = "Corner";
        member.labelType = Waypoint.LabelType.INITIAL;
        member.sourcePresetId = "example";
        member.fillOpacityPercentOverride = 38;
        var preview = WaypointTemplateService.previewMember(member, "preview", new BlockPos(3, 4, 5));
        assertEquals("preview", preview.getId());
        assertEquals(new BlockPos(3, 4, 5), preview.getPosition());
        assertEquals(Waypoint.LabelType.STYLIST, preview.getLabelType());
        assertEquals("example", preview.getSourcePresetId());
        assertEquals(38, preview.getFillOpacityPercentOverride());
        assertEquals(Waypoint.LabelType.INITIAL, member.labelType);
    }

    @Test void memberLabelsPreservePresetAndHideBlockOnlyMembers() {
        var template = new WaypointTemplates.Template();
        var member = new WaypointTemplates.Member();
        member.name = "Corner";
        member.dx = 2; member.dy = 3; member.dz = 4;
        member.labelType = Waypoint.LabelType.INITIAL;
        member.sourcePresetId = "example";
        var hidden = new WaypointTemplates.Member();
        hidden.labelType = Waypoint.LabelType.NONE;
        template.members = List.of(member, hidden);
        var labels = TemplateStructureLabels.build(template);
        assertEquals(1, labels.size());
        assertEquals("example", labels.get(0).waypoint().getSourcePresetId());
        assertEquals(Waypoint.LabelType.STYLIST, labels.get(0).waypoint().getLabelType());
        assertEquals(2.5, labels.get(0).x());
        assertEquals(4, labels.get(0).y());
        assertEquals(4.5, labels.get(0).z());
        assertEquals(Waypoint.LabelType.INITIAL, member.labelType);
    }
    @Test void clumpLabelsUseCapturedBoundsRatherThanParentOffset() {
        var template = new WaypointTemplates.Template();
        var member = new WaypointTemplates.Member();
        member.type = Waypoint.Type.CLUMP;
        member.dx = 100; member.dy = 100; member.dz = 100;
        var child = new WaypointTemplates.ClumpMember();
        child.dx = -3; child.dy = 2; child.dz = 8;
        member.clumpMembers = List.of(child);
        template.members = List.of(member);
        var label = TemplateStructureLabels.build(template).get(0);
        assertEquals(-2.5, label.x());
        assertEquals(3, label.y());
        assertEquals(8.5, label.z());
    }
    @Test void expandedThumbnailsShowMemberStylesEvenWhenSavedBlockOnly() {
        var template = new WaypointTemplates.Template();
        template.group = new WaypointTemplates.Group();
        template.group.collapsed = true; // Capture default does not collapse the structure thumbnail.
        var member = new WaypointTemplates.Member();
        member.name = "Member";
        member.labelType = Waypoint.LabelType.STYLIST;
        member.iconId = "minecraft:diamond";
        member.displayMode = Waypoint.DisplayMode.BLOCK_ONLY;
        template.members = List.of(member);
        var labels = TemplateStructureLabels.build(template);
        assertEquals(1, labels.size());
        assertFalse(labels.get(0).group());
        assertEquals("minecraft:diamond", labels.get(0).waypoint().getIconId());
        assertTrue(labels.get(0).waypoint().getDisplayMode().includesLabel());
        assertEquals(Waypoint.DisplayMode.BLOCK_ONLY, member.displayMode);
        assertTrue(template.group.collapsed);
        var collapsed = TemplateStructureLabels.build(template, true);
        assertEquals(1, collapsed.size());
        assertTrue(collapsed.get(0).group());
    }
}
