package com.wwaypoints.client.mixin;

import net.minecraft.client.renderer.GameRenderer;
//? if >=1.21.6 {
/*import net.minecraft.client.renderer.fog.FogRenderer;
*///?}
import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(GameRenderer.class)
public interface GameRendererAccessor {
	//? if >=1.21.6 {
	/*@Accessor("fogRenderer")
	FogRenderer wwaypoints$getFogRenderer();
	*///?}

	//? if <1.21.2 {
	@Invoker("getFov")
	double wwaypoints$invokeGetFov(Camera camera, float tickDelta, boolean changingFov);
	//?} else if <26 {
	/*@Invoker("getFov")
	float wwaypoints$invokeGetFov(Camera camera, float tickDelta, boolean changingFov);
	*///?}
}
