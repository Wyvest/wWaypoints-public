//? if >=1.21.11 {
package com.wwaypoints.client.mixin;

import net.minecraft.client.renderer.rendertype.LayeringTransform;
//? if <26.3
import net.minecraft.client.renderer.rendertype.OutputTarget;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.TextureTransform;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(RenderSetup.class)
public interface RenderSetupAccessor {
	@Accessor("textures")
	Map<String, Object> wwaypoints$getTextureBindings();

	@Accessor("textureTransform")
	TextureTransform wwaypoints$getTextureTransform();

	//? if <26.3 {
	@Accessor("outputTarget")
	OutputTarget wwaypoints$getOutputTarget();
	//?}

	@Accessor("outlineProperty")
	RenderSetup.OutlineProperty wwaypoints$getOutlineProperty();

	@Accessor("useLightmap")
	boolean wwaypoints$isUseLightmap();

	@Accessor("useOverlay")
	boolean wwaypoints$isUseOverlay();

	@Accessor("affectsCrumbling")
	boolean wwaypoints$isAffectsCrumbling();

	@Accessor("sortOnUpload")
	boolean wwaypoints$isSortOnUpload();

	//? if <26.2 {
	@Accessor("bufferSize")
	int wwaypoints$getBufferSize();
	//?}

	@Accessor("layeringTransform")
	LayeringTransform wwaypoints$getLayeringTransform();
}
//?}
