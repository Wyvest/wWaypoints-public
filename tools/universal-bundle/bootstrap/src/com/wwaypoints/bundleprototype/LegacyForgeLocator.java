package com.wwaypoints.bundleprototype;
import java.util.*;
import net.minecraftforge.fml.loading.moddiscovery.AbstractJarFileModProvider;
import net.minecraftforge.forgespi.locating.*;
public final class LegacyForgeLocator extends AbstractJarFileModProvider {
    public String name() { return "wwaypoints-universal-prototype-legacy"; }
    public void initArguments(Map<String, ?> arguments) { }
    public List<IModFile> discover() throws Exception {
        var candidate = createMod(BundleSupport.select("forge"));
        if (candidate.ex() != null) throw candidate.ex();
        if (candidate.file() == null) throw new IllegalStateException("No Forge payload");
        return List.of(candidate.file());
    }
}
