//? if >=1.21.11 {
/*package com.wwaypoints.client.mixin;

import com.mojang.blaze3d.textures.GpuSampler;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.function.Supplier;

@Mixin(targets = "net.minecraft.client.renderer.rendertype.RenderSetup$TextureBinding")
public interface RenderSetupTextureBindingAccessor {
	@Accessor("location")
	ResourceLocation wwaypoints$getLocation();

	@Accessor("sampler")
	Supplier<GpuSampler> wwaypoints$getSampler();
}
*///?}
