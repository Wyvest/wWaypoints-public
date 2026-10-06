package com.wwaypoints.bundleprototype;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.neoforged.neoforgespi.locating.IDependencyLocator;
import net.neoforged.neoforgespi.locating.IDiscoveryPipeline;
import net.neoforged.neoforgespi.locating.IModFile;
import net.neoforged.neoforgespi.locating.ModFileDiscoveryAttributes;
import net.neoforged.neoforgespi.locating.IncompatibleFileReporting;

/** Prototype bridge between the legacy and current NeoForge discovery SPIs. */
public final class NeoLocator implements IDependencyLocator {
    private Object legacy;

    public String name() { return "wwaypoints-universal-prototype"; }
    public void initArguments(Map<String, ?> arguments) { }

    public void scanMods(List<IModFile> loaded, IDiscoveryPipeline pipeline) {
        try {
            Path selected = BundleSupport.select("neoforge");
            if (pipeline.addPath(List.of(selected), ModFileDiscoveryAttributes.DEFAULT,
                    IncompatibleFileReporting.ERROR).isEmpty()) {
                throw new IllegalStateException("NeoForge rejected selected bundle payload: " + selected);
            }
        } catch (Exception failure) {
            throw new IllegalStateException("Cannot discover universal NeoForge payload", failure);
        }
    }

    @SuppressWarnings("unchecked")
    public List<IModFile> scanMods(Iterable<IModFile> loaded) {
        return (List<IModFile>) legacyCall("discover", new Class<?>[0]);
    }

    public void scanFile(IModFile file, Consumer<Path> consumer) {
        legacyCall("scanFile", new Class<?>[] {IModFile.class, Consumer.class}, file, consumer);
    }

    public boolean isValid(IModFile file) {
        return (Boolean) legacyCall("isValid", new Class<?>[] {IModFile.class}, file);
    }

    private Object legacyCall(String method, Class<?>[] parameterTypes, Object... arguments) {
        try {
            if (legacy == null) {
                legacy = Class.forName("com.wwaypoints.bundleprototype.LegacyNeoLocator")
                        .getConstructor().newInstance();
            }
            return legacy.getClass().getMethod(method, parameterTypes).invoke(legacy, arguments);
        } catch (ReflectiveOperationException failure) {
            Throwable cause = failure instanceof java.lang.reflect.InvocationTargetException
                    ? ((java.lang.reflect.InvocationTargetException) failure).getCause() : failure;
            throw new IllegalStateException("Legacy NeoForge bundle discovery failed", cause);
        }
    }
}
