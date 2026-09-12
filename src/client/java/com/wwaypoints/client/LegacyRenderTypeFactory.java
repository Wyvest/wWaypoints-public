//? if <1.21.5 && (neoforge || forge) {
/*package com.wwaypoints.client;

import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.rendertype.RenderType;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

// Calls the legacy RenderType factory without referring to its package-private
// Mojang-mapped return class. Fabric's mappings expose that class and use the
// mixin invoker instead; this is the NeoForge-specific boundary adapter.
final class LegacyRenderTypeFactory {
	private static final Method CREATE = findCreateMethod();

	private LegacyRenderTypeFactory() {
	}

	static RenderType create(
		String name,
		VertexFormat format,
		VertexFormat.Mode mode,
		int bufferSize,
		RenderType.CompositeState state
	) {
		try {
			return (RenderType) CREATE.invoke(null, name, format, mode, bufferSize, state);
		} catch (ReflectiveOperationException exception) {
			throw new IllegalStateException("Unable to create legacy waypoint render type", exception);
		}
	}

	private static Method findCreateMethod() {
		for (Method method : RenderType.class.getDeclaredMethods()) {
			Class<?>[] parameters = method.getParameterTypes();
			if (Modifier.isStatic(method.getModifiers())
				&& parameters.length == 5
				&& parameters[0] == String.class
				&& parameters[1] == VertexFormat.class
				&& parameters[2] == VertexFormat.Mode.class
				&& parameters[3] == int.class
				&& parameters[4] == RenderType.CompositeState.class) {
				method.setAccessible(true);
				return method;
			}
		}
		throw new IllegalStateException("Minecraft's legacy RenderType factory was not found");
	}
}
*///?}
