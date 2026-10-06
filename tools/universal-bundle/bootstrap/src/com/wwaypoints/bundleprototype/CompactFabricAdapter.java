package com.wwaypoints.bundleprototype;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Path;

import net.fabricmc.loader.api.LanguageAdapter;
import net.fabricmc.loader.api.LanguageAdapterException;
import net.fabricmc.loader.api.ModContainer;

/** Experimental eager adapter hook; does not load Minecraft or mod classes. */
public final class CompactFabricAdapter implements LanguageAdapter {
    private static boolean installed;

    public CompactFabricAdapter() throws Exception {
        install();
    }

    private static synchronized void install() throws Exception {
        if (installed) return;
        boolean quilt = isQuilt();
        String loader = quilt ? "quilt" : "fabric";
        Path payload = BundleSupport.select(loader);
        String base = quilt
                ? "org.quiltmc.loader.impl.launch.common.QuiltLauncherBase"
                : "net.fabricmc.loader.impl.launch.FabricLauncherBase";
        String api = quilt
                ? "org.quiltmc.loader.impl.launch.common.QuiltLauncher"
                : "net.fabricmc.loader.impl.launch.FabricLauncher";
        ClassLoader classLoader = CompactFabricAdapter.class.getClassLoader();
        Object launcher = Class.forName(base, true, classLoader)
                .getMethod("getLauncher").invoke(null);
        Method add = Class.forName(api, false, classLoader)
                .getMethod("addToClassPath", Path.class, String[].class);
        try {
            add.invoke(launcher, payload, new String[0]);
        } catch (InvocationTargetException error) {
            Throwable cause = error.getCause();
            if (cause instanceof Exception exception) throw exception;
            if (cause instanceof Error fatal) throw fatal;
            throw error;
        }
        installed = true;
        System.setProperty("wwaypoints.bundlePrototype.compactClassPath", payload.toString());
        System.setProperty("wwaypoints.bundlePrototype.compactEarlyAdapter", loader);
        System.out.println("[wWaypoints Compact Bundle] early " + loader
                + " classpath installation: " + payload);
    }

    private static boolean isQuilt() {
        try {
            Class.forName("org.quiltmc.loader.api.QuiltLoader", false,
                    CompactFabricAdapter.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException fabric) {
            return false;
        }
    }

    @Override
    public <T> T create(ModContainer mod, String value, Class<T> type)
            throws LanguageAdapterException {
        throw new LanguageAdapterException("Compact bootstrap adapter has no entrypoints");
    }
}
