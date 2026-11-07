package com.wwaypoints.client.screen;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.RenderingHints;
import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Antialiased geometric drawing, independent of Minecraft's small item/icon atlas. */
final class TemplateStructureDrawing {
    private record FaceKey(int rgb, int axis, double plane) {}
    private record Face(Area area, int rgb, double depth) {}
    private TemplateStructureDrawing() {}

    static BufferedImage draw(List<TemplateStructureModel.Cuboid> boxes, int pixels) {
        BufferedImage image = new BufferedImage(pixels, pixels, BufferedImage.TYPE_INT_ARGB);
        if (boxes.isEmpty()) return image;
        boxes = boxes.stream().sorted(Comparator.comparingDouble(TemplateStructureModel.Cuboid::x0)
            .thenComparingDouble(TemplateStructureModel.Cuboid::y0).thenComparingDouble(TemplateStructureModel.Cuboid::z0)
            .thenComparingDouble(TemplateStructureModel.Cuboid::x1).thenComparingDouble(TemplateStructureModel.Cuboid::y1)
            .thenComparingDouble(TemplateStructureModel.Cuboid::z1).thenComparingInt(TemplateStructureModel.Cuboid::rgb)).toList();
        var view = TemplateStructureCamera.chooseView(boxes);
        double[] bounds = TemplateStructureCamera.bounds(boxes, view);
        double scale = pixels * 0.80 / Math.max(bounds[2] - bounds[0], bounds[3] - bounds[1]);
        double cx = (bounds[0] + bounds[2]) / 2, cy = (bounds[1] + bounds[3]) / 2;
        Map<FaceKey, Area> areas = new LinkedHashMap<>();
        Map<FaceKey, Double> depths = new LinkedHashMap<>();
        for (var box : boxes) {
            var points = TemplateStructureCamera.corners(box, view);
            int xBit = Math.sin(view.yaw()) >= 0 ? 1 : 0;
            int zBit = Math.cos(view.yaw()) >= 0 ? 4 : 0;
            int[][] faces = view.topDown() ? new int[][] {{2, 3, 7, 6}} : new int[][] {
                {2, 3, 7, 6}, {xBit, xBit | 2, xBit | 6, xBit | 4},
                {zBit, zBit | 1, zBit | 3, zBit | 2}
            };
            for (int f = 0; f < faces.length; f++) {
                int axis = f == 0 ? 1 : f == 1 ? 0 : 2;
                double plane = f == 0 ? box.y1() : f == 1 ? (xBit == 1 ? box.x1() : box.x0()) : (zBit == 4 ? box.z1() : box.z0());
                if (!view.topDown() && covered(box, boxes, axis, plane)) continue;
                // All top-down footprints share one plane so adjoining blocks have no internal grid.
                FaceKey key = new FaceKey(box.rgb(), axis, view.topDown() ? 0 : plane);
                Path2D path = new Path2D.Double();
                double depth = 0;
                for (int i = 0; i < 4; i++) {
                    var p = points[faces[f][i]];
                    double x = pixels / 2.0 + (p.x() - cx) * scale;
                    double y = pixels / 2.0 + (p.y() - cy) * scale;
                    if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                    depth += p.depth() / 4;
                }
                path.closePath();
                areas.computeIfAbsent(key, unused -> new Area()).add(new Area(path));
                depths.merge(key, depth, Math::max);
            }
        }
        List<Face> faces = new ArrayList<>();
        areas.forEach((key, area) -> faces.add(new Face(area, key.rgb, depths.get(key))));
        faces.sort(Comparator.comparingDouble(Face::depth));
        var g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setStroke(new BasicStroke(Math.max(1, pixels / 110f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (Face face : faces) {
                g.setColor(new Color(face.rgb | 0x30000000, true));
                g.fill(face.area);
                g.setColor(new Color(face.rgb | 0xEB000000, true));
                g.draw(face.area);
            }
            // Preserve the existing distant-piece guarantee when an entire box is subpixel.
            for (var box : boxes) {
                double[] extent = TemplateStructureCamera.bounds(List.of(box), view);
                if ((extent[2] - extent[0]) * scale >= 1.2 || (extent[3] - extent[1]) * scale >= 1.2) continue;
                double x = pixels / 2.0 + ((extent[0] + extent[2]) / 2 - cx) * scale;
                double y = pixels / 2.0 + ((extent[1] + extent[3]) / 2 - cy) * scale;
                g.setColor(new Color(box.rgb() | 0xEB000000, true));
                g.fill(new java.awt.geom.Rectangle2D.Double(Math.floor(x), Math.floor(y), 1, 1));
            }
        } finally { g.dispose(); }
        return image;
    }

    private static boolean covered(TemplateStructureModel.Cuboid a, List<TemplateStructureModel.Cuboid> boxes, int axis, double plane) {
        for (var b : boxes) {
            if (a == b) continue;
            boolean covers = switch (axis) {
                case 0 -> (plane == a.x1() ? b.x0() == plane : b.x1() == plane)
                    && b.y0() <= a.y0() && b.y1() >= a.y1() && b.z0() <= a.z0() && b.z1() >= a.z1();
                case 1 -> b.y0() == plane && b.x0() <= a.x0() && b.x1() >= a.x1() && b.z0() <= a.z0() && b.z1() >= a.z1();
                default -> (plane == a.z1() ? b.z0() == plane : b.z1() == plane)
                    && b.x0() <= a.x0() && b.x1() >= a.x1() && b.y0() <= a.y0() && b.y1() >= a.y1();
            };
            if (covers) return true;
        }
        return false;
    }
}
