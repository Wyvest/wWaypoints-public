//? if forge {
/*package com.wwaypoints.forge;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.WaypointsMod;
//? if <1.21.11
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod("wwaypoints")
public final class WaypointsForge {
	//? if <1.20.5 {
	/^public WaypointsForge() {
		initialize(FMLJavaModLoadingContext.get().getModEventBus());
	}
	^///?} else if <1.21.11 {
	/^public WaypointsForge(FMLJavaModLoadingContext context) {
		initialize(context.getModEventBus());
	}
	^///?} else {
	public WaypointsForge(FMLJavaModLoadingContext context) {
		initialize();
	}
	//?}

	//? if <1.21.11 {
	/^private static void initialize(IEventBus modBus) {
		WaypointsMod.init();
		WaypointsForgeClientEvents.register(modBus);
		WaypointsClient.initClient();
		WaypointsForgeRenderEvents.register();
	}
	^///?} else {
	private static void initialize() {
		WaypointsMod.init();
		WaypointsForgeClientEvents.register();
		WaypointsClient.initClient();
		WaypointsForgeRenderEvents.register();
	}
	//?}
}
*///?}
