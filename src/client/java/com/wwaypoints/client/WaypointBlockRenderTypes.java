package com.wwaypoints.client;

//? if >=1.21.5 {
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
//? if >=26.2
//import com.mojang.blaze3d.vertex.VertexFormat.Mode;
//?}
//? if >=1.21.11 {
import com.wwaypoints.client.mixin.RenderTypeInvoker;
//?}
//? if >=1.21.5
import com.wwaypoints.client.compat.LoaderPlatform;
//? if >=1.21.11 {
import net.minecraft.client.renderer.rendertype.LayeringTransform;
//? if <26.3
import net.minecraft.client.renderer.rendertype.OutputTarget;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
//?} else {
/*import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.rendertype.RenderType;
*///?}

//? if >=1.21.5 {
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
//?}
import java.util.OptionalDouble;
import java.util.concurrent.ConcurrentHashMap;

/** Owns custom block-highlight pipelines and their optional Iris registration. */
final class WaypointBlockRenderTypes {
	private static volatile RenderType xrayLines;
	private static volatile RenderType xrayFilled;
	private static volatile RenderType depthLines;
	private static volatile RenderType depthFilled;
	private static volatile RenderType transparentHostLines;
	private static volatile RenderType transparentHostFilled;
	//? if <1.21.11 {
	/*private static final ConcurrentHashMap<LegacyLineKey, RenderType> LEGACY_LINE_TYPES = new ConcurrentHashMap<>();
	*///?}

	// Iris patches known vanilla pipelines by identity. Register these custom pipelines reflectively so
	// shader packs see them too, while keeping Iris an optional runtime dependency.
	//? if >=1.21.5 {
	private static volatile boolean irisRegistrationFailed;
	private static volatile MethodHandle irisAssignPipeline;
	private static volatile Class<?> irisProgramEnum;
	private static final ConcurrentHashMap<String, Object> IRIS_PROGRAM_CONSTANTS = new ConcurrentHashMap<>();
	//?}

	private WaypointBlockRenderTypes() {
	}

	static RenderType xrayLines(float lineWidth) {
		//? if <1.21.11 {
		/*return LEGACY_LINE_TYPES.computeIfAbsent(
			new LegacyLineKey("xray_lines", Float.floatToIntBits(lineWidth)),
			key -> {
				String name = key.renderTypeName();
				//? if >=1.21.5 {
				return createLines(name, DepthTestFunction.NO_DEPTH_TEST, lineWidth);
				//?} else {
				//return LegacyRenderTypes.lines(name, true, lineWidth);
				//?}
			}
		);
		*///?} else {
		RenderType cached = xrayLines;
		if (cached != null) return cached;
		synchronized (WaypointBlockRenderTypes.class) {
			if (xrayLines == null) xrayLines = createLines("xray_lines", DepthTestFunction.NO_DEPTH_TEST);
			return xrayLines;
		}
		//?}
	}

	static RenderType xrayFilled() {
		RenderType cached = xrayFilled;
		if (cached != null) return cached;
		synchronized (WaypointBlockRenderTypes.class) {
			//? if >=1.21.5 {
			if (xrayFilled == null) xrayFilled = createFilled("xray_filled");
			//?} else {
			/*if (xrayFilled == null) xrayFilled = LegacyRenderTypes.filled("xray_filled", true);
			*///?}
			return xrayFilled;
		}
	}

	static RenderType depthLines(float lineWidth) {
		//? if <1.21.11 {
		/*return LEGACY_LINE_TYPES.computeIfAbsent(
			new LegacyLineKey("depth_lines", Float.floatToIntBits(lineWidth)),
			key -> {
				String name = key.renderTypeName();
				//? if >=1.21.5 {
				return createLines(name, RenderPipelineBuilderCompat.visibleDepthTestFunction(), lineWidth);
				//?} else {
				//return LegacyRenderTypes.lines(name, false, lineWidth);
				//?}
			}
		);
		*///?} else {
		RenderType cached = depthLines;
		if (cached != null) return cached;
		synchronized (WaypointBlockRenderTypes.class) {
			if (depthLines == null) depthLines = createLines("depth_lines", RenderPipelineBuilderCompat.visibleDepthTestFunction());
			return depthLines;
		}
		//?}
	}

	static RenderType depthFilled() {
		RenderType cached = depthFilled;
		if (cached != null) return cached;
		synchronized (WaypointBlockRenderTypes.class) {
			//? if >=1.21.5 {
			if (depthFilled == null) depthFilled = createFilled("depth_filled");
			//?} else {
			/*if (depthFilled == null) depthFilled = LegacyRenderTypes.filled("depth_filled", false);
			*///?}
			return depthFilled;
		}
	}

	static RenderType transparentHostLines(float lineWidth) {
		//? if <1.21.11 {
		/*return LEGACY_LINE_TYPES.computeIfAbsent(
			new LegacyLineKey("transparent_host_lines", Float.floatToIntBits(lineWidth)),
			key -> {
				String name = key.renderTypeName();
				//? if >=1.21.5 {
				return createLines(name, RenderPipelineBuilderCompat.visibleDepthTestFunction(), lineWidth);
				//?} else {
				//return LegacyRenderTypes.lines(name, false, lineWidth);
				//?}
			}
		);
		*///?} else {
		RenderType cached = transparentHostLines;
		if (cached != null) return cached;
		synchronized (WaypointBlockRenderTypes.class) {
			if (transparentHostLines == null) {
				transparentHostLines = createLines("transparent_host_lines", RenderPipelineBuilderCompat.visibleDepthTestFunction());
			}
			return transparentHostLines;
		}
		//?}
	}

	static RenderType transparentHostFilled() {
		RenderType cached = transparentHostFilled;
		if (cached != null) return cached;
		synchronized (WaypointBlockRenderTypes.class) {
			//? if >=1.21.5 {
			if (transparentHostFilled == null) transparentHostFilled = createFilled("transparent_host_filled");
			//?} else {
			/*if (transparentHostFilled == null) transparentHostFilled = LegacyRenderTypes.filled("transparent_host_filled", false);
			*///?}
			return transparentHostFilled;
		}
	}

	//? if >=1.21.5 {
	//? if >=1.21.11 {
	private static RenderType createLines(String name, DepthTestFunction depthTest) {
		RenderPipeline pipeline = createLinePipeline(name, depthTest);
		tryAssignIrisProgram(pipeline, "LINES");
		return createRenderType(name, pipeline);
	}
	//?} else {
	/*private static RenderType createLines(String name, DepthTestFunction depthTest, float lineWidth) {
		RenderPipeline pipeline = createLinePipeline(name, depthTest);
		tryAssignIrisProgram(pipeline, "LINES");
		return createRenderType(name, pipeline, OptionalDouble.of(lineWidth));
	}
	*///?}

	private static RenderPipeline createLinePipeline(String name, DepthTestFunction depthTest) {
		RenderPipeline pipeline = RenderPipelineBuilderCompat.builder(new RenderPipeline.Snippet[0])
			.withLocation("wwaypoints/pipeline/" + name)
			.withVertexShader("core/rendertype_lines")
			.withFragmentShader("core/rendertype_lines")
			//? if >=1.21.6 {
			.withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
			.withUniform("Projection", UniformType.UNIFORM_BUFFER)
			.withUniform("Fog", UniformType.UNIFORM_BUFFER)
			.withUniform("Globals", UniformType.UNIFORM_BUFFER)
			//?}
			.withBlend(BlendFunction.TRANSLUCENT)
			.withCull(false)
			.withVertexFormat(
				/*? if >=1.21.11 {*/ DefaultVertexFormat.POSITION_COLOR_NORMAL_LINE_WIDTH,
				/*?} else *///DefaultVertexFormat.POSITION_COLOR_NORMAL,
				VertexFormat.Mode.LINES
			)
			.withDepthTestFunction(depthTest)
			.withDepthWrite(false)
			.build();
		return pipeline;
	}

	private static RenderType createFilled(String name) {
		RenderPipeline pipeline = RenderPipelineBuilderCompat.builder(new RenderPipeline.Snippet[0])
			.withLocation("wwaypoints/pipeline/" + name)
			.withVertexShader("core/position_color")
			.withFragmentShader("core/position_color")
			//? if >=1.21.6 {
			.withUniform("DynamicTransforms", UniformType.UNIFORM_BUFFER)
			.withUniform("Projection", UniformType.UNIFORM_BUFFER)
			.withUniform("Fog", UniformType.UNIFORM_BUFFER)
			.withUniform("Globals", UniformType.UNIFORM_BUFFER)
			//?}
			.withBlend(BlendFunction.TRANSLUCENT)
			.withCull(false)
			.withVertexFormat(DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS)
			.withDepthTestFunction(RenderPipelineBuilderCompat.visibleDepthTestFunction())
			.withDepthWrite(false)
			.build();
		tryAssignIrisProgram(pipeline, "BASIC");
		//? if >=1.21.11
		return createRenderType(name, pipeline);
		//? if <1.21.11
		//return createRenderType(name, pipeline, OptionalDouble.empty());
	}

		//? if >=1.21.11 {
	// 26.3 groups a render type with a translucent blend into the
	// order-independent transparency pass, and that pass demands three further
	// pipelines per type. We never registered them, so the first frame that drew
	// a highlight died in PreparedRenderType with "Render type
	// wwaypoints_depth_filled does not have OIT pipelines set up" -- an instant
	// crash on joining a world (WWP-BR122).
	//
	// These are overlay highlights drawn in a late pass, already blended and
	// writing no depth; they never needed order-independent compositing and did
	// not get it before 26.3. Keeping them in the solid model phase is what they
	// were written for, and it restores the behaviour every earlier version
	// gives them.
	private static RenderType createRenderType(String name, RenderPipeline pipeline) {
		RenderSetup setup = RenderSetup.builder(pipeline)
			.setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
			//? if <26.3
			.setOutputTarget(OutputTarget.MAIN_TARGET)
			//? if >=26.3
			//.withForcedSolidModelPhase()
			.createRenderSetup();
		return RenderTypeInvoker.wwaypoints$create("wwaypoints_" + name, setup);
		//?} else {
	/*private static RenderType createRenderType(String name, RenderPipeline pipeline, OptionalDouble lineWidth) {
		return RenderPipelineStateFactory.create("wwaypoints_" + name, pipeline, lineWidth);
	*///?}
	}

	private static void tryAssignIrisProgram(RenderPipeline pipeline, String programName) {
		if (pipeline == null || programName == null || irisRegistrationFailed) return;
		try {
			MethodHandle assign = irisAssignPipeline;
			Class<?> programEnum = irisProgramEnum;
			if (assign == null || programEnum == null) {
				if (!LoaderPlatform.isModLoaded("iris")) {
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
	//?}

	//? if <1.21.11 {
	/*private record LegacyLineKey(String baseName, int widthBits) {
		String renderTypeName() {
			return baseName + "_" + Integer.toHexString(widthBits);
		}
	}
	*///?}
}
