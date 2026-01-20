package com.wwaypoints.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class GroupData {
	private final String id;
	private final List<String> memberIds = new ArrayList<>();
	private final List<String> memberIdsView = Collections.unmodifiableList(memberIds);
	/**
	 * When true (default), group members collapse into a single group marker beyond the configured distance.
	 * When false, members render as if they are not in a group (no collapse behavior).
	 */
	private boolean collapseEnabled = true;

	public GroupData(String id) {
		this.id = id;
	}

	public String getId() {
		return id;
	}

	public List<String> getMemberIds() {
		return memberIdsView;
	}

	public boolean setMemberOrder(List<String> orderedIds) {
		if (orderedIds == null || orderedIds.size() != memberIds.size() || memberIds.isEmpty()) {
			return false;
		}
		boolean changed = false;
		for (int i = 0; i < memberIds.size(); i++) {
			if (!memberIds.get(i).equals(orderedIds.get(i))) {
				changed = true;
				break;
			}
		}
		if (!changed) {
			return false;
		}
		memberIds.clear();
		for (String id : orderedIds) {
			if (id != null) {
				memberIds.add(id);
			}
		}
		return true;
	}

	public boolean isCollapseEnabled() {
		return collapseEnabled;
	}

	public void setCollapseEnabled(boolean collapseEnabled) {
		this.collapseEnabled = collapseEnabled;
	}

	public boolean addMember(String waypointId) {
		if (waypointId == null || memberIds.contains(waypointId)) {
			return false;
		}
		return memberIds.add(waypointId);
	}

	public boolean removeMember(String waypointId) {
		if (waypointId == null) {
			return false;
		}
		return memberIds.remove(waypointId);
	}

	public boolean moveMemberBefore(String movingId, String beforeId) {
		if (movingId == null || beforeId == null || movingId.equals(beforeId)) {
			return false;
		}
		int from = memberIds.indexOf(movingId);
		int to = memberIds.indexOf(beforeId);
		if (from < 0 || to < 0) {
			return false;
		}
		memberIds.remove(from);
		if (from < to) {
			to -= 1;
		}
		memberIds.add(to, movingId);
		return true;
	}

	public boolean moveMemberAfter(String movingId, String afterId) {
		if (movingId == null || afterId == null || movingId.equals(afterId)) {
			return false;
		}
		int from = memberIds.indexOf(movingId);
		int to = memberIds.indexOf(afterId);
		if (from < 0 || to < 0) {
			return false;
		}
		memberIds.remove(from);
		if (from < to) {
			to -= 1;
		}
		memberIds.add(to + 1, movingId);
		return true;
	}

	public int size() {
		return memberIds.size();
	}

	public int indexOfMember(String waypointId) {
		if (waypointId == null) {
			return -1;
		}
		return memberIds.indexOf(waypointId);
	}

	public void insertMembersAt(int index, List<String> waypointIds) {
		if (waypointIds == null || waypointIds.isEmpty()) {
			return;
		}
		int at = Math.max(0, Math.min(memberIds.size(), index));
		for (String id : waypointIds) {
			if (id == null || memberIds.contains(id)) {
				continue;
			}
			memberIds.add(at, id);
			at++;
		}
	}
}
