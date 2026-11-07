package com.wwaypoints.client.screen;

import com.wwaypoints.client.BlockModelShape;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointTemplates;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** World-independent geometry from the stored template, never from a loaded level. */
final class TemplateStructureModel {
    static final int MAX_DETAIL_BOXES = 4096;
    record Cuboid(double x0, double y0, double z0, double x1, double y1, double z1, int rgb) { }
    record Stats(int blocks, long width, long height, long depth) { }
    record Model(List<Cuboid> boxes, int sourceBoxes, boolean aggregated, Stats stats) {
        Model(List<Cuboid> boxes, int sourceBoxes, boolean aggregated) {
            this(boxes, sourceBoxes, aggregated, statistics(boxes, sourceBoxes));
        }
    }

    private TemplateStructureModel() { }

    static Model build(WaypointTemplates.Template template) {
        Bounds bounds = new Bounds();
        int blocks = visit(template, bounds::add);
        if (bounds.count == 0) return new Model(List.of(), 0, false);
        if (bounds.count <= MAX_DETAIL_BOXES) {
            List<Cuboid> boxes = new ArrayList<>(bounds.count);
            visit(template, boxes::add);
            return new Model(List.copyOf(boxes), bounds.count, false, bounds.stats(blocks));
        }
        // Every source contributes to a spatial cell: never truncate a distant portion of a structure.
        Map<Integer, Cell> cells = new LinkedHashMap<>();
        visit(template, box -> {
            int x = bucket((box.x0 + box.x1) * .5, bounds.x0, bounds.x1);
            int y = bucket((box.y0 + box.y1) * .5, bounds.y0, bounds.y1);
            int z = bucket((box.z0 + box.z1) * .5, bounds.z0, bounds.z1);
            cells.computeIfAbsent(x | y << 4 | z << 8, ignored -> new Cell()).add(box);
        });
        return new Model(cells.values().stream().map(Cell::box).toList(), bounds.count, true, bounds.stats(blocks));
    }

    private static int bucket(double value, double min, double max) {
        return Math.max(0, Math.min(15, (int)((value - min) / Math.max(.000001, max - min) * 16)));
    }

    private static int visit(WaypointTemplates.Template template, Consumer<Cuboid> output) {
        if (template == null || template.members == null) return 0;
        int blocks = 0;
        for (WaypointTemplates.Member member : template.members) {
            if (member == null) continue;
            if (member.type == Waypoint.Type.CLUMP && member.clumpMembers != null && !member.clumpMembers.isEmpty()) {
                for (WaypointTemplates.ClumpMember child : member.clumpMembers) {
                    if (child != null) {
                        emit(child.dx, child.dy, child.dz, child.colorRgb, child.blockModelShape, output);
                        blocks++;
                    }
                }
            } else if (member.type != Waypoint.Type.FOLDER && member.type != Waypoint.Type.GROUP) {
                emit(member.dx, member.dy, member.dz, member.colorRgb, member.blockModelShape, output);
                blocks++;
            }
        }
        return blocks;
    }

    private static void emit(double x, double y, double z, int color, BlockModelShape shape, Consumer<Cuboid> output) {
        boolean emitted = false;
        if (shape != null && shape.boxes != null) {
            for (BlockModelShape.Box box : shape.boxes) {
                if (box == null) continue;
                double x0 = coordinate(box.minX), y0 = coordinate(box.minY), z0 = coordinate(box.minZ);
                double x1 = coordinate(box.maxX), y1 = coordinate(box.maxY), z1 = coordinate(box.maxZ);
                if (!Double.isFinite(x0 + y0 + z0 + x1 + y1 + z1)) continue;
                double minX = Math.min(x0, x1), minY = Math.min(y0, y1), minZ = Math.min(z0, z1);
                double maxX = Math.max(x0, x1), maxY = Math.max(y0, y1), maxZ = Math.max(z0, z1);
                if (maxX - minX <= .000001 || maxY - minY <= .000001 || maxZ - minZ <= .000001) continue;
                output.accept(new Cuboid(x + minX, y + minY, z + minZ, x + maxX, y + maxY, z + maxZ, color & 0xFFFFFF));
                emitted = true;
            }
        }
        if (!emitted) output.accept(new Cuboid(x, y, z, x + 1, y + 1, z + 1, color & 0xFFFFFF));
    }

    private static double coordinate(double value) {
        return Double.isFinite(value) ? Math.max(0, Math.min(1, value)) : Double.NaN;
    }

    private static Stats statistics(List<Cuboid> boxes, int blocks) {
        Bounds bounds = new Bounds();
        boxes.forEach(bounds::add);
        return bounds.stats(blocks);
    }

    private static class Bounds {
        double x0 = Double.POSITIVE_INFINITY, y0 = Double.POSITIVE_INFINITY, z0 = Double.POSITIVE_INFINITY;
        double x1 = Double.NEGATIVE_INFINITY, y1 = Double.NEGATIVE_INFINITY, z1 = Double.NEGATIVE_INFINITY;
        int count;
        Stats stats(int blocks) {
            if (count == 0) return new Stats(0, 0, 0, 0);
            return new Stats(blocks, (long)Math.ceil(x1) - (long)Math.floor(x0),
                (long)Math.ceil(y1) - (long)Math.floor(y0), (long)Math.ceil(z1) - (long)Math.floor(z0));
        }
        void add(Cuboid box) {
            x0 = Math.min(x0, box.x0); y0 = Math.min(y0, box.y0); z0 = Math.min(z0, box.z0);
            x1 = Math.max(x1, box.x1); y1 = Math.max(y1, box.y1); z1 = Math.max(z1, box.z1);
            count++;
        }
    }

    private static final class Cell extends Bounds {
        long red, green, blue;
        @Override void add(Cuboid box) {
            super.add(box);
            red += box.rgb >> 16 & 255; green += box.rgb >> 8 & 255; blue += box.rgb & 255;
        }
        Cuboid box() {
            return new Cuboid(x0, y0, z0, x1, y1, z1,
                (int)(red / count) << 16 | (int)(green / count) << 8 | (int)(blue / count));
        }
    }
}
