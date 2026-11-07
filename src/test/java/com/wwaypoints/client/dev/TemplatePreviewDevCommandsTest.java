package com.wwaypoints.client.dev;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TemplatePreviewDevCommandsTest {
    private final String previous = System.getProperty(DeveloperPreviewState.ENABLE_PROPERTY);

    @AfterEach void restore() {
        DeveloperPreviewState.reset();
        if (previous == null) System.clearProperty(DeveloperPreviewState.ENABLE_PROPERTY);
        else System.setProperty(DeveloperPreviewState.ENABLE_PROPERTY, previous);
    }

    private CommandDispatcher<Object> dispatcher() {
        System.setProperty(DeveloperPreviewState.ENABLE_PROPERTY, "true");
        DeveloperPreviewState.reset();
        var dispatcher = new CommandDispatcher<Object>();
        DeveloperCommandRegistrar.register(dispatcher, () -> { });
        return dispatcher;
    }

    @Test void cameraPresetsAndCustomAnglesRemainProcessLocal() throws Exception {
        var dispatcher = dispatcher();
        for (String view : new String[] {"auto", "top", "front", "side", "isometric"}) {
            assertEquals(1, dispatcher.execute("dev templatepreview " + view, new Object()));
            assertEquals(TemplatePreviewDevState.Mode.valueOf(view.toUpperCase(java.util.Locale.ROOT)), TemplatePreviewDevState.camera().mode());
        }
        dispatcher.execute("dev templatepreview angle -45 60", new Object());
        assertEquals(new TemplatePreviewDevState.Camera(TemplatePreviewDevState.Mode.CUSTOM, 315, 60), TemplatePreviewDevState.camera());
        long revision = TemplatePreviewDevState.revision();
        dispatcher.execute("dev templatepreview angle -45 60", new Object());
        assertEquals(revision, TemplatePreviewDevState.revision());
        dispatcher.execute("dev templatepreview top", new Object());
        assertEquals(90, TemplatePreviewDevState.camera().pitchDegrees());
        assertTrue(TemplatePreviewDevState.revision() > revision);
    }

    @Test void labelsDefaultOffAndResetRestoresChosenView() throws Exception {
        var dispatcher = dispatcher();
        assertFalse(TemplatePreviewDevState.labels());
        dispatcher.execute("dev templatepreview labels on", new Object());
        assertTrue(TemplatePreviewDevState.labels());
        dispatcher.execute("dev templatepreview side", new Object());
        dispatcher.execute("dev templatepreview reset", new Object());
        assertFalse(TemplatePreviewDevState.labels());
        assertEquals(new TemplatePreviewDevState.Camera(TemplatePreviewDevState.Mode.CUSTOM, 130, 25), TemplatePreviewDevState.camera());
        dispatcher.execute("dev templatepreview labels on", new Object());
        DeveloperPreviewState.reset();
        assertFalse(TemplatePreviewDevState.labels());
    }

    @Test void invalidAnglesAreRejectedWithoutChangingState() throws Exception {
        var dispatcher = dispatcher();
        dispatcher.execute("dev templatepreview front", new Object());
        var camera = TemplatePreviewDevState.camera();
        for (String args : new String[] {"angle 361 30", "angle 45 -1", "angle 0 91", "angle NaN 30", "labels maybe"}) {
            assertThrows(CommandSyntaxException.class, () -> dispatcher.execute("dev templatepreview " + args, new Object()));
            assertEquals(camera, TemplatePreviewDevState.camera());
        }
        TemplatePreviewDevState.setAngle(Double.NaN, 30);
        TemplatePreviewDevState.setAngle(30, Double.POSITIVE_INFINITY);
        assertEquals(camera, TemplatePreviewDevState.camera());
    }

    @Test void normalLaunchHasNoCommandsOrActiveOverrides() throws Exception {
        var dispatcher = dispatcher();
        dispatcher.execute("dev templatepreview side", new Object());
        dispatcher.execute("dev templatepreview labels on", new Object());
        System.clearProperty(DeveloperPreviewState.ENABLE_PROPERTY);
        assertEquals(new TemplatePreviewDevState.Camera(TemplatePreviewDevState.Mode.CUSTOM, 130, 25), TemplatePreviewDevState.camera());
        assertFalse(TemplatePreviewDevState.labels());
        assertEquals(0, TemplatePreviewDevState.revision());
        assertThrows(CommandSyntaxException.class, () -> dispatcher.execute("dev templatepreview top", new Object()));
        var normalDispatcher = new CommandDispatcher<Object>();
        DeveloperCommandRegistrar.register(normalDispatcher, () -> fail("Developer menu opened"));
        assertNull(normalDispatcher.getRoot().getChild("dev"));
    }
}
