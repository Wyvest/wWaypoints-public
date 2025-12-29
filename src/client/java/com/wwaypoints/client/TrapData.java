package com.wwaypoints.client;

import net.minecraft.core.BlockPos;

import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class TrapData {
	public static final int HARD_CAP_BLOCKS = 50;

	private final String trapId;
	private final Map<BlockPos, TrapPart> assignmentByPos = new HashMap<>();
	private final EnumMap<TrapPart, Set<BlockPos>> positionsByPart = new EnumMap<>(TrapPart.class);

	public TrapData(String trapId) {
		this.trapId = trapId;
		for (TrapPart part : TrapPart.values()) {
			positionsByPart.put(part, new HashSet<>());
		}
	}

	public String getTrapId() {
		return trapId;
	}

	public int size() {
		return assignmentByPos.size();
	}

	public Map<TrapPart, Set<BlockPos>> getPositionsByPartView() {
		EnumMap<TrapPart, Set<BlockPos>> view = new EnumMap<>(TrapPart.class);
		for (Map.Entry<TrapPart, Set<BlockPos>> entry : positionsByPart.entrySet()) {
			view.put(entry.getKey(), Collections.unmodifiableSet(entry.getValue()));
		}
		return view;
	}

	public TrapPart getAssignedPart(BlockPos pos) {
		return assignmentByPos.get(pos);
	}

	public boolean toggle(BlockPos pos, TrapPart selectedPart) {
		if (pos == null || selectedPart == null) {
			return false;
		}

		TrapPart existing = assignmentByPos.get(pos);
		if (existing != null) {
			positionsByPart.get(existing).remove(pos);
			assignmentByPos.remove(pos);
			if (existing != selectedPart) {
				return assign(pos, selectedPart);
			}
			return true;
		}

		return assign(pos, selectedPart);
	}

	public boolean assign(BlockPos pos, TrapPart selectedPart) {
		if (assignmentByPos.size() >= HARD_CAP_BLOCKS) {
			return false;
		}
		assignmentByPos.put(pos, selectedPart);
		positionsByPart.get(selectedPart).add(pos);
		return true;
	}

	public void clear() {
		assignmentByPos.clear();
		for (TrapPart part : TrapPart.values()) {
			positionsByPart.get(part).clear();
		}
	}
}

