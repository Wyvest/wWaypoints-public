package com.wwaypoints.bundleprototype;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import net.neoforged.fml.loading.moddiscovery.AbstractJarFileModProvider;
import net.neoforged.neoforgespi.locating.IModFile;

/** Loaded only by SPI8/SPI9 generations which retain AbstractModProvider. */
public final class LegacyNeoLocator extends AbstractJarFileModProvider {
    public String name() { return "wwaypoints-universal-prototype-legacy"; }
    public void initArguments(Map<String, ?> arguments) { }
    public List<IModFile> discover() throws Exception {
        var candidate = createMod(BundleSupport.select("neoforge"));
        if (candidate.ex() != null) throw candidate.ex();
        if (candidate.file() == null) throw new IllegalStateException("No NeoForge bundle payload");
        return List.of(candidate.file());
    }
}
