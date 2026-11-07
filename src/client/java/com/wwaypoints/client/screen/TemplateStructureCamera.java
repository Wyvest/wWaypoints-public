package com.wwaypoints.client.screen;

import com.wwaypoints.client.screen.TemplateStructureModel.Cuboid;
import java.util.List;

/** Deterministic shape-aware camera selection for stored structure geometry. */
final class TemplateStructureCamera {
    record Point(double x, double y, double depth) {}
    record View(double yaw, double elevation, boolean topDown) {
        Point project(double x, double y, double z) {
            if (topDown) return new Point(x * Math.cos(yaw) - z * Math.sin(yaw),
                x * Math.sin(yaw) + z * Math.cos(yaw), y);
            double across = x * Math.cos(yaw) - z * Math.sin(yaw);
            double along = x * Math.sin(yaw) + z * Math.cos(yaw);
            return new Point(across, along * Math.sin(elevation) - y * Math.cos(elevation),
                along * Math.cos(elevation) + y * Math.sin(elevation));
        }
    }

    record Frame(View view, double centerX, double centerY, double scale) {
        Point project(double x, double y, double z, int size) {
            Point p = view.project(x, y, z);
            return new Point(size * .5 + (p.x - centerX) * scale * size,
                size * .5 + (p.y - centerY) * scale * size, p.depth);
        }
    }

    static Frame frame(List<Cuboid> boxes) {
        View view = chooseView(boxes);
        double[] bounds = bounds(boxes, view);
        return new Frame(view, (bounds[0] + bounds[2]) / 2, (bounds[1] + bounds[3]) / 2,
            .8 / Math.max(1e-6, Math.max(bounds[2] - bounds[0], bounds[3] - bounds[1])));
    }

    private TemplateStructureCamera() {}

    static View chooseView(List<Cuboid> boxes) {
        var override = com.wwaypoints.client.dev.TemplatePreviewDevState.camera();
        if (override.mode() != com.wwaypoints.client.dev.TemplatePreviewDevState.Mode.AUTO) {
            return new View(Math.toRadians(override.yawDegrees()), Math.toRadians(override.pitchDegrees()),
                override.pitchDegrees() == 90);
        }
        if (boxes.isEmpty()) return new View(0, Math.PI / 2, true);
        double bottom = boxes.stream().mapToDouble(Cuboid::y0).min().orElse(0);
        double top = boxes.stream().mapToDouble(Cuboid::y1).max().orElse(1);
        if (Math.floor(bottom + 1e-6) == Math.floor(top - 1e-6)) return new View(0, Math.PI / 2, true);
        View best = null;
        double bestScore = -Double.MAX_VALUE;
        for (int angle = 0; angle < 16; angle++) {
            for (int pitch : new int[] {25, 40, 55, 70}) {
                View view = new View(Math.toRadians(22.5 * angle + 11.25), Math.toRadians(pitch), false);
                double score = score(boxes, view);
                if (score > bestScore) { best = view; bestScore = score; }
            }
        }
        return best;
    }

    private static double score(List<Cuboid> boxes, View view) {
        double[] bounds = bounds(boxes, view);
        double span = Math.max(bounds[2] - bounds[0], bounds[3] - bounds[1]);
        double spread = 0;
        int count = Math.min(boxes.size(), 64);
        // Bounded deterministic sampling keeps camera selection cheap for large templates.
        for (int i = 0; i < count; i++) {
            Cuboid a = boxes.get(i * boxes.size() / count);
            Point p = view.project((a.x0() + a.x1()) / 2, (a.y0() + a.y1()) / 2, (a.z0() + a.z1()) / 2);
            double nearest = span * span;
            for (int j = 0; j < count; j++) {
                if (i == j) continue;
                Cuboid b = boxes.get(j * boxes.size() / count);
                Point q = view.project((b.x0() + b.x1()) / 2, (b.y0() + b.y1()) / 2, (b.z0() + b.z1()) / 2);
                nearest = Math.min(nearest, Math.pow(p.x - q.x, 2) + Math.pow(p.y - q.y, 2));
            }
            spread += Math.sqrt(nearest) / Math.max(span, 1e-6);
        }
        double occupancy = (bounds[2] - bounds[0]) * (bounds[3] - bounds[1]) / (span * span);
        return spread / count + occupancy * 0.25 + Math.cos(view.elevation) * 0.03;
    }

    static Point[] corners(Cuboid b, View view) {
        Point[] points = new Point[8];
        for (int i = 0; i < 8; i++) points[i] = view.project(
            (i & 1) == 0 ? b.x0() : b.x1(), (i & 2) == 0 ? b.y0() : b.y1(), (i & 4) == 0 ? b.z0() : b.z1());
        return points;
    }

    static double[] bounds(List<Cuboid> boxes, View view) {
        double[] bounds = {Double.POSITIVE_INFINITY, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, Double.NEGATIVE_INFINITY};
        for (Cuboid box : boxes) for (Point p : corners(box, view)) {
            bounds[0] = Math.min(bounds[0], p.x); bounds[1] = Math.min(bounds[1], p.y);
            bounds[2] = Math.max(bounds[2], p.x); bounds[3] = Math.max(bounds[3], p.y);
        }
        return bounds;
    }
}
