package com.wwaypoints.client.compat;

import java.nio.file.Path;

//? if fabric
import net.fabricmc.loader.api.FabricLoader;
//? if neoforge {
/*import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
*///?}
//? if forge && =1.20.1
//import net.minecraftforge.versions.forge.ForgeVersion;
//? if forge {
/*import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLPaths;
*///?}

/** Loader-neutral access to the small amount of platform state used by client code. */
public final class LoaderPlatform {
	private LoaderPlatform() {
	}

	/** Runtime loader identity; the combined Fabric artifact also runs under Quilt. */
	public static String loaderName() {
		//? if fabric
		return FabricLoader.getInstance().isModLoaded("quilt_loader") ? "quilt" : "fabric";
		//? if neoforge
		//return "neoforge";
		//? if forge && =1.20.1
		//return "net.neoforged".equals(ForgeVersion.getGroup()) ? "neoforge" : "forge";
		//? if forge && !=1.20.1
		//return "forge";
	}

	public static Path gameFolder() {
		//? if fabric
		return FabricLoader.getInstance().getGameDir();
		//? if neoforge
		//return FMLPaths.GAMEDIR.get();
		//? if forge
		//return FMLPaths.GAMEDIR.get();
	}

	public static Path configFolder() {
		//? if fabric
		return FabricLoader.getInstance().getConfigDir();
		//? if neoforge
		//return FMLPaths.CONFIGDIR.get();
		//? if forge
		//return FMLPaths.CONFIGDIR.get();
	}

	public static boolean isModLoaded(String modId) {
		//? if fabric
		return FabricLoader.getInstance().isModLoaded(modId);
		//? if neoforge
		//return ModList.get().isLoaded(modId);
		//? if forge && <26.1
		//return ModList.get().isLoaded(modId);
		//? if forge && >=26.1
		//return ModList.isLoaded(modId);
	}
}
