package com.wwaypoints.bundleprototype;

import java.nio.file.Path;
import java.util.*;
import java.util.function.Consumer;
import net.minecraftforge.forgespi.locating.*;

public final class ForgeLocator implements IDependencyLocator {
    private Object helper;
    public String name() { return "wwaypoints-universal-prototype"; }
    public void initArguments(Map<String, ?> arguments) { }
    public void scanFile(IModFile file, Consumer<Path> consumer) {
        call("scanFile", new Class<?>[]{IModFile.class,Consumer.class},file,consumer);
    }
    public boolean isValid(IModFile file) { return (Boolean)call("isValid",new Class<?>[]{IModFile.class},file); }
    @SuppressWarnings("unchecked")
    public List<IModFile> scanMods(Iterable<IModFile> loaded) { return (List<IModFile>)call("discover",new Class<?>[0]); }
    private Object call(String method,Class<?>[] types,Object... arguments) {
        try {
            if (helper==null) {
                boolean legacy;
                try { Class.forName("net.minecraftforge.fml.loading.moddiscovery.AbstractJarFileModProvider"); legacy=true; }
                catch(ClassNotFoundException modern) { legacy=false; }
                helper=Class.forName("com.wwaypoints.bundleprototype."+(legacy?"LegacyForgeLocator":"ModernForgeLocator")).getConstructor().newInstance();
            }
            return helper.getClass().getMethod(method,types).invoke(helper,arguments);
        } catch(ReflectiveOperationException failure) {
            Throwable cause=failure instanceof java.lang.reflect.InvocationTargetException?((java.lang.reflect.InvocationTargetException)failure).getCause():failure;
            throw new IllegalStateException("Forge bundle discovery failed",cause);
        }
    }
}
