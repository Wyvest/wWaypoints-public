package com.wwaypoints.client.dev;

/** Launch-only template-thumbnail experiments. This state is never serialized to player settings. */
public final class TemplatePreviewDevState {
    public enum Mode { AUTO, TOP, FRONT, SIDE, ISOMETRIC, CUSTOM }
    public record Camera(Mode mode, double yawDegrees, double pitchDegrees) { }
    private static final Camera AUTO = new Camera(Mode.AUTO, 0, 0);
    private static final Camera DEFAULT = new Camera(Mode.CUSTOM, 130, 25);
    private static Camera camera = DEFAULT;
    private static boolean labels;
    private static long revision;

    private TemplatePreviewDevState() { }

    public static Camera camera() { return DeveloperPreviewState.enabled() ? camera : DEFAULT; }
    public static boolean labels() { return DeveloperPreviewState.enabled() && labels; }
    public static long revision() { return DeveloperPreviewState.enabled() ? revision : 0; }

    public static void setCamera(Mode mode) {
        if (!DeveloperPreviewState.enabled() || mode == null || mode == Mode.CUSTOM) return;
        Camera next = switch (mode) {
            case TOP -> new Camera(mode, 0, 90);
            case FRONT -> new Camera(mode, 0, 0);
            case SIDE -> new Camera(mode, 90, 0);
            case ISOMETRIC -> new Camera(mode, 45, Math.toDegrees(Math.atan(1 / Math.sqrt(2))));
            default -> AUTO;
        };
        updateCamera(next);
    }

    public static void setAngle(double yawDegrees, double pitchDegrees) {
        if (!DeveloperPreviewState.enabled() || !Double.isFinite(yawDegrees) || !Double.isFinite(pitchDegrees)) return;
        double yaw = ((yawDegrees % 360) + 360) % 360;
        double pitch = Math.max(0, Math.min(90, pitchDegrees));
        updateCamera(new Camera(Mode.CUSTOM, yaw, pitch));
    }

    private static void updateCamera(Camera next) {
        if (!camera.equals(next)) { camera = next; revision++; }
    }

    public static void setLabels(boolean value) {
        if (DeveloperPreviewState.enabled() && labels != value) { labels = value; revision++; }
    }

    public static void reset() {
        if (!camera.equals(DEFAULT) || labels) revision++;
        camera = DEFAULT;
        labels = false;
    }
}
