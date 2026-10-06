package com.wwaypoints.bundleprototype;
import java.nio.file.Path;
import java.util.Properties;
public final class BundleSupport {
    public static Path select(String loader) throws Exception {
        String minecraft;
        if(loader.equals("fabric")||loader.equals("quilt")) {
            Class<?> api=Class.forName("net.fabricmc.loader.api.FabricLoader");
            Object instance=api.getMethod("getInstance").invoke(null);
            Object mod=((java.util.Optional<?>)api.getMethod("getModContainer",String.class).invoke(instance,"minecraft")).orElseThrow();
            Class<?> container=Class.forName("net.fabricmc.loader.api.ModContainer");
            Object metadata=container.getMethod("getMetadata").invoke(mod);
            Class<?> metadataApi=Class.forName("net.fabricmc.loader.api.metadata.ModMetadata");
            Object version=metadataApi.getMethod("getVersion").invoke(metadata);
            minecraft=(String)Class.forName("net.fabricmc.loader.api.Version").getMethod("getFriendlyString").invoke(version);
        } else {
            String prefix=loader.equals("forge")?"net.minecraftforge":"net.neoforged";
            Class<?> fml=Class.forName(prefix+".fml.loading.FMLLoader");Object version;
            try{version=fml.getMethod("versionInfo").invoke(null);}
            catch(NoSuchMethodException modern){version=fml.getMethod("getVersionInfo").invoke(fml.getMethod("getCurrent").invoke(null));}
            minecraft=(String)version.getClass().getMethod("mcVersion").invoke(version);
            // NeoForge 1.20.1 still exposes Forge packages and the Forge discovery SPI.
            // Read the named FML module's own manifest before game classes are loaded.
            if(loader.equals("forge")&&minecraft.equals("1.20.1")) {
                try(var manifest=fml.getModule().getResourceAsStream("META-INF/MANIFEST.MF")) {
                    if(manifest!=null&&"NeoForged".equals(new java.util.jar.Manifest(manifest)
                            .getMainAttributes().getValue("Implementation-Vendor")))loader="neoforge";
                }
            }
        }
        Properties mapping=new Properties();
        try(var input=CompactPayloads.resource("META-INF/wwaypoints-bundle.properties")){mapping.load(input);}
        String key=loader+"."+minecraft,entry=mapping.getProperty(key+".path"),expected=mapping.getProperty(key+".sha256");
        if(entry==null||expected==null)throw new IllegalStateException("Unsupported compact target: "+key);
        Path selected=CompactPayloads.restore(entry,expected);
        System.setProperty("wwaypoints.bundlePrototype.selectedEntry",entry);
        System.setProperty("wwaypoints.bundlePrototype.selectedSha256",expected);
        System.setProperty("wwaypoints.compact.selectedPath",selected.toString());
        System.out.println("[wWaypoints Compact] selected "+key+" => "+entry+" sha256="+expected);
        return selected;
    }
}
