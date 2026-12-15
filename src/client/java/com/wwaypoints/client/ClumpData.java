package com.wwaypoints.client;

import net.minecraft.core.BlockPos;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ClumpData {
	public record Member(BlockPos pos, String name, int color, String iconId, BlockModelShape blockModelShape) {
		public Member(BlockPos pos, String name, int color, String iconId) {
			this(pos, name, color, iconId, null);
		}

		public Member {
			blockModelShape = BlockModelShape.copy(blockModelShape);
		}

		public Member withBlockModelShape(BlockModelShape shape) {
			return new Member(pos, name, color, iconId, shape);
		}
	}

	private final String id;
	private boolean open;
	private final Map<BlockPos, Member> membersByPos = new LinkedHashMap<>();
	private final transient Map<BlockPos, Member> membersView = Collections.unmodifiableMap(membersByPos);
	private transient long positionRevision;
	private transient boolean boundsValid;
	private transient int minX, minZ, maxX, maxZ, highestY;
	// Loaded representation and normalized comparison snapshot belong to this clump, not a world-global cache.
	transient com.google.gson.JsonObject savedItem;
	transient com.google.gson.JsonObject savedComparison;
	transient boolean savedCompact;

	public ClumpData(String id) {
		this.id = id;
	}

	public String getId() {
		return id;
	}

	/** Undo copies preserve which loaded clumps have not yet migrated. */
	public void copyStorageBaselineFrom(ClumpData source) {
		savedItem = source.savedItem != null ? source.savedItem.deepCopy() : null;
		savedComparison = source.savedComparison != null ? source.savedComparison.deepCopy() : null;
		savedCompact = source.savedCompact;
	}

	public boolean isOpen() {
		return open;
	}

	public void setOpen(boolean open) {
		this.open = open;
	}

	public Map<BlockPos, Member> getMembersByPos() {
		return membersView;
	}

	public boolean contains(BlockPos pos) {
		return membersByPos.containsKey(pos);
	}

	public int size() {
		return membersByPos.size();
	}

	public void putMember(Member member) {
		if (membersByPos.put(member.pos(), member) == null) {
			positionRevision++;
			if (boundsValid) include(member.pos());
		}
	}

	public Member removeMember(BlockPos pos) {
		Member removed = membersByPos.remove(pos);
		if (removed != null) {
			positionRevision++;
			if (boundsValid && (pos.getX() == minX || pos.getX() == maxX || pos.getY() == highestY
				|| pos.getZ() == minZ || pos.getZ() == maxZ)) boundsValid = false;
		}
		return removed;
	}

	public void clear() {
		if (membersByPos.isEmpty()) return;
		membersByPos.clear();
		positionRevision++;
		boundsValid = false;
	}

	/** Local to this clump instance. Replacing a member's appearance keeps its position. */
	public long positionRevision() {
		return positionRevision;
	}

	// Lazy so importing and copying clumps pay no geometry cost until the center is needed.
	boolean centerInto(double[] out) {
		if (membersByPos.isEmpty()) return false;
		if (!boundsValid) {
			minX = minZ = Integer.MAX_VALUE;
			maxX = maxZ = highestY = Integer.MIN_VALUE;
			for (BlockPos pos : membersByPos.keySet()) include(pos);
			boundsValid = true;
		}
		out[0] = (minX + maxX) / 2.0;
		out[1] = highestY;
		out[2] = (minZ + maxZ) / 2.0;
		return true;
	}

	private void include(BlockPos pos) {
		minX = Math.min(minX, pos.getX());
		minZ = Math.min(minZ, pos.getZ());
		maxX = Math.max(maxX, pos.getX());
		highestY = Math.max(highestY, pos.getY());
		maxZ = Math.max(maxZ, pos.getZ());
	}

	public void setAllColor(int rgb) {
		for (Member member : membersByPos.values()) {
			membersByPos.put(member.pos(), new Member(member.pos(), member.name(), rgb, member.iconId(), member.blockModelShape()));
		}
	}

	public void setAllIcon(String iconId) {
		for (Member member : membersByPos.values()) {
			membersByPos.put(member.pos(), new Member(member.pos(), member.name(), member.color(), iconId, member.blockModelShape()));
		}
	}
}
