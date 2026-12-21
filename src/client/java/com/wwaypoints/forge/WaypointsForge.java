//? if forge {
/*package com.wwaypoints.forge;

import com.wwaypoints.WaypointsClient;
import com.wwaypoints.WaypointsMod;
//? if <1.21.6
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod("wwaypoints")
public final class WaypointsForge {
	//? if <1.20.5 || =1.21 {
	/^public WaypointsForge() {
		initialize(FMLJavaModLoadingContext.get().getModEventBus());
	}
	^///?} else if <1.21.6 {
	/^public WaypointsForge(FMLJavaModLoadingContext context) {
		initialize(context.getModEventBus());
	}
	^///?} else {
	public WaypointsForge(FMLJavaModLoadingContext context) {
		initialize(context);
	}
	//?}

	//? if <1.21.6 {
	/^private static void initialize(IEventBus modBus) {
		WaypointsMod.init();
		WaypointsForgeClientEvents.register(modBus);
		WaypointsClient.initClient();
		WaypointsForgeConfigScreen.register();
		//? if <1.21.3 || =1.21.4 || >=1.21.8
		WaypointsForgeRenderEvents.register();
	}
	^///?} else {
	private static void initialize(FMLJavaModLoadingContext context) {
		WaypointsMod.init();
		WaypointsForgeClientEvents.register(context);
		WaypointsClient.initClient();
		//? if >=26.4 {
		/^WaypointsForgeConfigScreen.register(context);
		^///?} else {
		WaypointsForgeConfigScreen.register();
		//?}
		//? if <1.21.3 || =1.21.4 || >=1.21.8
		WaypointsForgeRenderEvents.register();
	}
	//?}
}
*///?}
