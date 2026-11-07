package com.wwaypoints.client.screen;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointTemplates;
import com.wwaypoints.client.compat.GuiCompat;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.LabelGlobals;
import com.wwaypoints.render.WaypointOverlayLabelRenderer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;

/** Uses the actual group/member label compositions rather than thumbnail text approximations. */
final class TemplateStructureLabels {
    record Label(Waypoint waypoint, double x, double y, double z, boolean group) {}
    private TemplateStructureLabels() {}

    static List<Label> build(WaypointTemplates.Template template) {
        return build(template, false);
    }

    static List<Label> build(WaypointTemplates.Template template, boolean collapsed) {
        List<Label> labels = new ArrayList<>();
        if (template == null) return List.of();
        if (collapsed) {
            Waypoint group = TemplatePreviewRenderer.templatePreviewWaypoint(template);
            return group != null ? List.of(new Label(group, 0, 0, 0, true)) : List.of();
        }
        if (template.members == null) return labels;
        int memberCount = 0;
        for (var member : template.members) {
            if (member == null || member.type == Waypoint.Type.GROUP || member.type == Waypoint.Type.FOLDER
                || member.labelType == Waypoint.LabelType.NONE) continue;
            if (memberCount++ >= 4) break;
            Waypoint label = new Waypoint("template_member_preview", BlockPos.ZERO,
                member.name != null ? member.name : "", member.colorRgb, member.iconId, member.locked, Waypoint.Type.NORMAL);
            label.setDisplayMode(Waypoint.DisplayMode.BOTH);
            label.setLabelType(member.labelType != null ? member.labelType : Waypoint.LabelType.INITIAL);
            if (member.iconLabelMode != null) label.setIconLabelMode(member.iconLabelMode);
            if (member.sourcePresetId != null) label.setSourcePresetId(member.sourcePresetId);
            if (member.labelComposition != null) label.setLabelComposition(LabelCompositions.deepCopy(member.labelComposition));
            if (member.labelGlobals != null) label.setLabelGlobals(LabelGlobals.copy(member.labelGlobals));
            if (member.sourcePresetId != null || member.labelComposition != null || member.labelGlobals != null) label.setLabelType(Waypoint.LabelType.STYLIST);
            if (member.iconScaleOverride != null) label.setIconScaleOverride(member.iconScaleOverride);
            double ax = member.dx + .5, ay = member.dy + 1.0, az = member.dz + .5;
            if (member.type == Waypoint.Type.CLUMP && member.clumpMembers != null && !member.clumpMembers.isEmpty()) {
                var single = new WaypointTemplates.Template();
                single.members = List.of(member);
                var boxes = TemplateStructureModel.build(single).boxes();
                if (!boxes.isEmpty()) {
                    ax = (boxes.stream().mapToDouble(TemplateStructureModel.Cuboid::x0).min().orElse(0)
                        + boxes.stream().mapToDouble(TemplateStructureModel.Cuboid::x1).max().orElse(1)) / 2;
                    ay = boxes.stream().mapToDouble(TemplateStructureModel.Cuboid::y1).max().orElse(1);
                    az = (boxes.stream().mapToDouble(TemplateStructureModel.Cuboid::z0).min().orElse(0)
                        + boxes.stream().mapToDouble(TemplateStructureModel.Cuboid::z1).max().orElse(1)) / 2;
                }
            }
            labels.add(new Label(label, ax, ay, az, false));
        }
        return List.copyOf(labels);
    }

    static void render(GuiGraphics graphics, List<Label> labels, TemplateStructureCamera.Frame frame, int x, int y, int size) {
        if (size < 32 || !com.wwaypoints.client.dev.TemplatePreviewDevState.labels()) return;
        var cfg = WaypointsClient.getConfig();
        if (cfg == null) return;
        graphics.enableScissor(x, y, x + size, y + size);
        int count = 0;
        for (Label label : labels) {
            if (!label.group && count++ >= 4) continue;
            var p = frame.project(label.x, label.y, label.z, size);
            float px = label.group ? x + size / 2f : (float)(x + p.x());
            float py = label.group ? y + 12 : (float)(y + p.y() - 5);
            px = Math.max(x + 12, Math.min(x + size - 12, px));
            py = Math.max(y + 9, Math.min(y + size - 9, py));
            var pose = GuiCompat.pose(graphics);
            pose.pushMatrix();
            pose.translate(px, py);
            pose.scale(label.group ? .6f : .42f, label.group ? .6f : .42f);
            WaypointOverlayLabelRenderer.renderPreview(graphics, cfg, label.waypoint, 0, 0, 50, 1, false);
            pose.popMatrix();
        }
        graphics.disableScissor();
    }
}
