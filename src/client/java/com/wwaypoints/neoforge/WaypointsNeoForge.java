//? if neoforge {
/*package com.wwaypoints.neoforge;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.WaypointsMod;
import net.neoforged.bus.api.IEventBus;
//? if <1.20.5
//import net.neoforged.fml.javafmlmod.FMLJavaModLoadingContext;
import net.neoforged.fml.common.Mod;

@Mod("wwaypoints")
public final class WaypointsNeoForge {
	//? if >=1.20.5
	public WaypointsNeoForge(IEventBus modBus) { initialize(modBus); }
	//? if <1.20.5
	//public WaypointsNeoForge() { initialize(FMLJavaModLoadingContext.get().getModEventBus()); }

	private static void initialize(IEventBus modBus) {
		WaypointsMod.init();
		WaypointsNeoForgeClientEvents.register(modBus);
		WaypointsClient.initClient();
		WaypointsNeoForgeConfigScreen.register();
		WaypointsNeoForgeRenderEvents.register();
	}
}
*///?}
