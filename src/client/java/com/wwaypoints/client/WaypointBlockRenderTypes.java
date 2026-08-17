package com.wwaypoints.client;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.wwaypoints.client.mixin.RenderTypeInvoker;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.renderer.rendertype.LayeringTransform;
import net.minecraft.client.renderer.rendertype.OutputTarget;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.concurrent.ConcurrentHashMap;

/** Owns custom block-highlight pipelines and their optional Iris registration. */
final class WaypointBlockRenderTypes {
	private static volatile RenderType xrayLines;
	private static volatile RenderType xrayFilled;
	private static volatile RenderType depthLines;
	private static volatile RenderType depthFilled;
	private static volatile RenderType transparentHostLines;
	private static volatile RenderType transparentHostFilled;

	// Iris patches known vanilla pipelines by identity. Register these custom pipelines reflectively so
	// shader packs see them too, while keeping Iris an optional runtime dependency.
	private static volatile boolean irisRegistrationFailed;
	private static volatile MethodHandle irisAssignPipeline;
	private static volatile Class<?> irisProgramEnum;
	private static final ConcurrentHashMap<String, Object> IRIS_PROGRAM_CONSTANTS = new ConcurrentHashMap<>();

	private WaypointBlockRenderTypes() {
	}

	static RenderType xrayLines() {
		RenderType cached = xrayLines;
		if (cached != null) return cached;
		synchronized (WaypointBlockRenderTypes.class) {
			if (xrayLines == null) xrayLines = createLines("xray_lines", DepthTestFunction.NO_DEPTH_TEST);
			return xrayLines;
		}
	}

	static RenderType xrayFilled() {
		RenderType cached = xrayFilled;
		if (cached != null) return cached;
		synchronized (WaypointBlockRenderTypes.class) {
			if (xrayFilled == null) xrayFilled = createFilled("xray_filled");
			return xrayFilled;
		}
	}

	static RenderType depthLines() {
		RenderType cached = depthLines;
		if (cached != null) return cached;
		synchronized (WaypointBlockRenderTypes.class) {
			if (depthLines == null) depthLines = createLines("depth_lines", DepthTestFunction.LEQUAL_DEPTH_TEST);
			return depthLines;
		}
	}

	static RenderType depthFilled() {
		RenderType cached = depthFilled;
		if (cached != null) return cached;
		synchronized (WaypointBlockRenderTypes.class) {
			if (depthFilled == null) depthFilled = createFilled("depth_filled");
			return depthFilled;
		}
	}

	static RenderType transparentHostLines() {
		RenderType cached = transparentHostLines;
		if (cached != null) return cached;
		synchronized (WaypointBlockRenderTypes.class) {
			if (transparentHostLines == null) {
				transparentHostLines = createLines("transparent_host_lines", DepthTestFunction.LEQUAL_DEPTH_TEST);
			}
			return transparentHostLines;
		}
	}

	static RenderType transparentHostFilled() {
		RenderType cached = transparentHostFilled;
		if (cached != null) return cached;
		synchronized (WaypointBlockRenderTypes.class) {
			if (transparentHostFilled == null) transparentHostFilled = createFilled("transparent_host_filled");
			return transparentHostFilled;
		}
	}

	private static RenderType createLines(String name, DepthTestFunction depthTest) {
		RenderPipeline pipeline = RenderPipeline.builder(new RenderPipeline.Snippet[0])
			.withLocation("wwaypoints/pipeline/" + name)
			.withVertexShader("core/rendertype_lines")
			.withFragmentShader("core/rendertype_lines")
			.withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
			.withUniform("Projection", UniformType.UNIFORM_BUFFER)
			.withUniform("Fog", UniformType.UNIFORM_BUFFER)
			.withUniform("Globals", UniformType.UNIFORM_BUFFER)
			.withBlend(BlendFunction.TRANSLUCENT)
			.withCull(false)
			.withVertexFormat(DefaultVertexFormat.POSITION_COLOR_NORMAL_LINE_WIDTH, VertexFormat.Mode.LINES)
			.withDepthTestFunction(depthTest)
			.withDepthWrite(false)
			.build();
		tryAssignIrisProgram(pipeline, "LINES");
		return createRenderType(name, pipeline);
	}

	private static RenderType createFilled(String name) {
		RenderPipeline pipeline = RenderPipeline.builder(new RenderPipeline.Snippet[0])
			.withLocation("wwaypoints/pipeline/" + name)
			.withVertexShader("core/position_color")
			.withFragmentShader("core/position_color")
			.withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
			.withUniform("Projection", UniformType.UNIFORM_BUFFER)
			.withUniform("Fog", UniformType.UNIFORM_BUFFER)
			.withUniform("Globals", UniformType.UNIFORM_BUFFER)
			.withBlend(BlendFunction.TRANSLUCENT)
			.withCull(false)
			.withVertexFormat(DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS)
			.withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
			.withDepthWrite(false)
			.build();
		tryAssignIrisProgram(pipeline, "BASIC");
		return createRenderType(name, pipeline);
	}

	private static RenderType createRenderType(String name, RenderPipeline pipeline) {
		RenderSetup setup = RenderSetup.builder(pipeline)
			.setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
			.setOutputTarget(OutputTarget.MAIN_TARGET)
			.createRenderSetup();
		return RenderTypeInvoker.wwaypoints$create("wwaypoints_" + name, setup);
	}

	private static void tryAssignIrisProgram(RenderPipeline pipeline, String programName) {
		if (pipeline == null || programName == null || irisRegistrationFailed) return;
		try {
			MethodHandle assign = irisAssignPipeline;
			Class<?> programEnum = irisProgramEnum;
			if (assign == null || programEnum == null) {
				if (!FabricLoader.getInstance().isModLoaded("iris")) {
					irisRegistrationFailed = true;
					return;
				}
				Class<?> apiClass = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
				programEnum = Class.forName("net.irisshaders.iris.api.v0.IrisProgram");
				MethodHandles.Lookup lookup = MethodHandles.publicLookup();
				MethodHandle getInstance = lookup.findStatic(apiClass, "getInstance", MethodType.methodType(apiClass));
				MethodHandle assignVirtual = lookup.findVirtual(apiClass, "assignPipeline",
					MethodType.methodType(void.class, RenderPipeline.class, programEnum));
				assign = assignVirtual.bindTo(getInstance.invoke());
				irisAssignPipeline = assign;
				irisProgramEnum = programEnum;
			}
			Object programValue = IRIS_PROGRAM_CONSTANTS.computeIfAbsent(programName, name -> enumConstant(name));
			if (programValue != null) assign.invoke(pipeline, programValue);
		} catch (Throwable ignored) {
			irisRegistrationFailed = true;
		}
	}

	private static Object enumConstant(String name) {
		try {
			@SuppressWarnings({"unchecked", "rawtypes"})
			Object value = Enum.valueOf((Class<? extends Enum>) irisProgramEnum, name);
			return value;
		} catch (Throwable ignored) {
			return null;
		}
	}
}
