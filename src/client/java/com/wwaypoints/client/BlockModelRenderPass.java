package com.wwaypoints.client;

import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Reuses model data and resolves block owners while a render pass reads a stable waypoint list.
 * Positions and list order are editable directly, so the index never survives the pass.
 */
public final class BlockModelRenderPass implements AutoCloseable {
	private static final ThreadLocal<BlockModelRenderPass> LOCAL = ThreadLocal.withInitial(BlockModelRenderPass::new);
	private static final int MIN_LIST_SIZE = 64;
	private static final int RETAINED_POSITIONS = 16_384;
	// A mix of stair orientations alone can use 24 distinct shapes. Bound per-pass retention
	// for worlds with many position-dependent models.
	private static final int SHAPE_LIMIT = 128;

	private final Object2ObjectOpenHashMap<BlockPos, Waypoint> owners = new Object2ObjectOpenHashMap<>();
	private WaypointManager indexed;
	private boolean includesClumps;
	private int lookups;
	private int depth;
	private final Model[] models = new Model[SHAPE_LIMIT];
	private final SavedModel[] saved = new SavedModel[SHAPE_LIMIT];
	private int nextModel;
	private int nextSaved;
	private Model current;

	private static final class Model {
		final VoxelShape shape;
		BlockModelShape captured;
		List<AABB> boxes;
		AABB bounds;
		BlockModelSurface surface;

		Model(VoxelShape shape) {
			this.shape = shape;
		}
	}

	private record SavedModel(BlockModelShape snapshot, VoxelShape shape, int hash) {
		// Cheap rejection only. Mutable models must still match the entire snapshot.
		static int coordinatesHash(BlockModelShape model) {
			if (model.boxes == null) return 0;
			int hash = model.boxes.size();
			for (int i = 0; i < model.boxes.size(); i++) {
				var box = model.boxes.get(i);
				if (box == null) continue;
				hash = 31 * hash + Double.hashCode(box.minX);
				hash = 31 * hash + Double.hashCode(box.minY);
				hash = 31 * hash + Double.hashCode(box.minZ);
				hash = 31 * hash + Double.hashCode(box.maxX);
				hash = 31 * hash + Double.hashCode(box.maxY);
				hash = 31 * hash + Double.hashCode(box.maxZ);
			}
			return hash;
		}
	}

	private BlockModelRenderPass() {}

	public static BlockModelRenderPass begin() {
		BlockModelRenderPass pass = LOCAL.get();
		pass.depth++;
		return pass;
	}

	static Waypoint ownerAt(WaypointManager manager, BlockPos pos) {
		// A world pass often highlights only one or two blocks. Avoid indexing a world for them.
		if (manager.getInternal().size() < MIN_LIST_SIZE) return manager.getWaypointAt(pos);
		BlockModelRenderPass pass = LOCAL.get();
		if (pass.depth == 0 || pass.lookups++ < 4) return manager.getWaypointAt(pos);
		return pass.indexedOwner(manager, pos);
	}

	private Waypoint indexedOwner(WaypointManager manager, BlockPos pos) {
		// Match getWaypointAt exactly. The first normal waypoint wins even over an earlier clump.
		if (indexed != manager) {
			owners.clear();
			indexed = manager;
			includesClumps = false;
			for (Waypoint waypoint : manager.getInternal()) {
				if (waypoint.getType() == Waypoint.Type.NORMAL) owners.putIfAbsent(waypoint.getPosition(), waypoint);
			}
		}
		Waypoint match = owners.get(pos);
		if (match != null || includesClumps) return match;
		// Only expand selections if this pass actually needs a non-normal position.
		for (Waypoint waypoint : manager.getInternal()) {
			if (waypoint.getType() != Waypoint.Type.CLUMP) continue;
			ClumpData data = manager.getClumpData(waypoint.getId());
			if (data == null) continue;
			for (BlockPos member : data.getMembersByPos().keySet()) owners.putIfAbsent(member, waypoint);
		}
		includesClumps = true;
		return owners.get(pos);
	}

	// Keep the first half when the palette overflows. Cycling through one more model
	// than fits would evict each just before reuse. The remaining slots track new arrivals.
	private static int nextSlot(int slot) {
		return slot + 1 == SHAPE_LIMIT ? SHAPE_LIMIT / 2 : slot + 1;
	}

	private Model model(VoxelShape shape) {
		if (current != null && current.shape == shape) return current;
		for (Model cached : models) {
			if (cached == null) break;
			if (cached.shape == shape) {
				current = cached;
				return cached;
			}
		}
		current = new Model(shape);
		models[nextModel] = current;
		nextModel = nextSlot(nextModel);
		return current;
	}

	// Setters copy the captured model before storing it on a waypoint or clump member.
	static BlockModelShape capture(VoxelShape shape) {
		BlockModelRenderPass pass = LOCAL.get();
		if (pass.depth == 0) return BlockModelShape.fromVoxelShape(shape);
		Model model = pass.model(shape);
		if (model.captured == null) model.captured = BlockModelShape.fromVoxelShape(shape);
		return model.captured;
	}

	// Saved boxes are mutable and clipped to their block. Compare against independent snapshots,
	// never against a live model, which may extend above or outside the block.
	static VoxelShape restore(BlockModelShape stored) {
		BlockModelRenderPass pass = LOCAL.get();
		if (pass.depth == 0) return stored.toVoxelShape();
		int hash = SavedModel.coordinatesHash(stored);
		for (SavedModel cached : pass.saved) {
			if (cached == null) break;
			if (hash == cached.hash() && stored.sameCoordinates(cached.snapshot())) return cached.shape();
		}
		VoxelShape shape = stored.toVoxelShape();
		pass.saved[pass.nextSaved] = new SavedModel(stored.copy(), shape, hash);
		pass.nextSaved = nextSlot(pass.nextSaved);
		return shape;
	}

	static List<AABB> boxes(VoxelShape shape) {
		BlockModelRenderPass pass = LOCAL.get();
		if (pass.depth == 0) return shape.toAabbs();
		Model model = pass.model(shape);
		if (model.boxes == null) model.boxes = shape.toAabbs();
		return model.boxes;
	}

	static AABB bounds(VoxelShape shape) {
		BlockModelRenderPass pass = LOCAL.get();
		if (pass.depth == 0) return shape.bounds();
		Model model = pass.model(shape);
		if (model.bounds == null) model.bounds = shape.bounds();
		return model.bounds;
	}

	// Only lists produced by boxes() in this pass are eligible for reuse.
	static BlockModelSurface standaloneSurface(List<AABB> boxes) {
		Model model = LOCAL.get().current;
		if (model == null || model.boxes != boxes) return new BlockModelSurface(BlockPos.ZERO, boxes, null);
		if (model.surface == null) model.surface = new BlockModelSurface(BlockPos.ZERO, boxes, null);
		return model.surface;
	}

	@Override
	public void close() {
		if (--depth != 0) return;
		indexed = null;
		current = null;
		Arrays.fill(models, null);
		Arrays.fill(saved, null);
		nextModel = nextSaved = 0;
		lookups = 0;
		if (owners.size() > RETAINED_POSITIONS) LOCAL.remove();
		else owners.clear();
	}
}
