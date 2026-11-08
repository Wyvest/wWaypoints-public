package com.wwaypoints.client.screen;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;

/** Rasterizes preview geometry in display pixels, without enlarged logical-pixel scanlines. */
final class PresetLibraryBlockPreviewRaster {
    // Preview stroke weights are defined at this display size and scale with the cube.
    private static final float REFERENCE_SIZE = 100F;
    private static final int[][] FACES = {
        {0, 1, 2, 3}, {0, 3, 7, 4}, {0, 1, 5, 4},
        {3, 2, 6, 7}, {1, 2, 6, 5}, {4, 5, 6, 7}
    };
    private static final int[][] EDGES = {
        {0, 1}, {1, 5}, {5, 4}, {4, 0}, {3, 2}, {2, 6},
        {6, 7}, {7, 3}, {0, 3}, {1, 2}, {5, 6}, {4, 7}
    };

    private PresetLibraryBlockPreviewRaster() { }

    static BufferedImage draw(int width, int height, PresetLibraryBlockPreviewRenderer.PreviewStyle style) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        var g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            double[][] points = points(width, height);
            g.setColor(new Color(style.fill(), true));
            // Match the world highlight's unculled translucent front and back faces.
            for (int[] face : FACES) {
                Path2D path = new Path2D.Double();
                path.moveTo(points[face[0]][0], points[face[0]][1]);
                for (int i = 1; i < face.length; i++) path.lineTo(points[face[i]][0], points[face[i]][1]);
                path.closePath();
                g.fill(path);
            }
            if (style.thickness() > 0 && (style.outline() >>> 24) != 0) {
                Path2D path = new Path2D.Double();
                for (int[] edge : EDGES) {
                    path.moveTo(points[edge[0]][0], points[edge[0]][1]);
                    path.lineTo(points[edge[1]][0], points[edge[1]][1]);
                }
                g.setColor(new Color(style.outline(), true));
                g.setStroke(new BasicStroke(style.thickness() * Math.min(width, height) / REFERENCE_SIZE,
                    BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.draw(path);
            }
        } finally {
            g.dispose();
        }
        return image;
    }

    static double[][] points(int width, int height) {
        double[][] vertices = {
            {-.5, -.5, -.5}, {.5, -.5, -.5}, {.5, .5, -.5}, {-.5, .5, -.5},
            {-.5, -.5, .5}, {.5, -.5, .5}, {.5, .5, .5}, {-.5, .5, .5}
        };
        // Reserve the maximum stroke's radius so changing thickness does not resize the cube.
        double inset = Math.min(width, height) * 5.0 / REFERENCE_SIZE;
        double scale = Math.min((width - inset * 2) / 1.3, (height - inset * 2) / 1.32) * .92;
        double[][] points = new double[vertices.length][2];
        for (int i = 0; i < vertices.length; i++) {
            double[] v = vertices[i];
            points[i][0] = width / 2.0 + (v[0] - v[2]) * .65 * scale;
            points[i][1] = height / 2.0 + (-v[1] * .84 + (v[0] + v[2]) * .24 + .03) * scale;
        }
        return points;
    }
}
