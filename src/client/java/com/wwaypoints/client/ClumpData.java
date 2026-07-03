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

	public ClumpData(String id) {
		this.id = id;
	}

	public String getId() {
		return id;
	}

	public boolean isOpen() {
		return open;
	}

	public void setOpen(boolean open) {
		this.open = open;
	}

	public Map<BlockPos, Member> getMembersByPos() {
		return Collections.unmodifiableMap(membersByPos);
	}

	public boolean contains(BlockPos pos) {
		return membersByPos.containsKey(pos);
	}

	public int size() {
		return membersByPos.size();
	}

	public void putMember(Member member) {
		membersByPos.put(member.pos(), member);
	}

	public Member removeMember(BlockPos pos) {
		return membersByPos.remove(pos);
	}

	public void clear() {
		membersByPos.clear();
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
