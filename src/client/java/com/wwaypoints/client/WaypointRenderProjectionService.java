package com.wwaypoints.client;

import java.util.function.BiFunction;
import java.util.function.UnaryOperator;

/** Holds the temporary cross-dimension projection used after closing the waypoint menu. */
public final class WaypointRenderProjectionService {
	private WaypointManager projectedManager;
	private String projectedWorldId;
	private String sourceDimensionId;
	private String targetDimensionId;

	public WaypointManager renderManager(
		WaypointManager defaultManager,
		String currentWorldId,
		String currentDimensionId,
		UnaryOperator<String> canonicalize
	) {
		if (projectedManager == null) {
			return defaultManager;
		}
		if (!valid(currentWorldId, currentDimensionId, canonicalize)) {
			clear();
			return defaultManager;
		}
		return projectedManager;
	}

	public boolean valid(String currentWorldId, String currentDimensionId, UnaryOperator<String> canonicalize) {
		if (projectedManager == null) {
			return false;
		}
		String current = canonicalize.apply(currentDimensionId);
		return current.equals(targetDimensionId)
			&& currentWorldId != null
			&& currentWorldId.equals(projectedWorldId)
			&& WaypointDimensionProjectionService.canProject(sourceDimensionId, targetDimensionId);
	}

	public void clear() {
		projectedManager = null;
		projectedWorldId = null;
		sourceDimensionId = null;
		targetDimensionId = null;
	}

	public WaypointManager create(
		WaypointManager sourceManager,
		String sourceDimensionId,
		String targetDimensionId,
		UnaryOperator<String> canonicalize
	) {
		String source = canonicalize.apply(sourceDimensionId);
		String target = canonicalize.apply(targetDimensionId);
		if (!WaypointDimensionProjectionService.canProject(source, target)) {
			return null;
		}
		return WaypointDimensionProjectionService.projectManager(sourceManager, source, target);
	}

	public void activate(
		String currentWorldId,
		String sourceDimensionId,
		String targetDimensionId,
		WaypointManager projected,
		UnaryOperator<String> canonicalize
	) {
		if (projected == null || currentWorldId == null) {
			clear();
			return;
		}
		projectedManager = projected;
		projectedWorldId = currentWorldId;
		this.sourceDimensionId = canonicalize.apply(sourceDimensionId);
		this.targetDimensionId = canonicalize.apply(targetDimensionId);
	}

	public String sourceDimensionId() {
		return sourceDimensionId;
	}

	public String foldedContextKeyForRendering(
		String currentWorldId,
		String currentDimensionId,
		UnaryOperator<String> canonicalize,
		BiFunction<String, String, String> contextKey,
		String defaultContextKey
	) {
		if (valid(currentWorldId, currentDimensionId, canonicalize)) {
			return contextKey.apply(projectedWorldId, sourceDimensionId);
		}
		return defaultContextKey;
	}
}
