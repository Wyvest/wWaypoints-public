package com.wwaypoints.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;

public final class WaypointTemplateService {
	private final WaypointManager manager;
	private final String defaultIconId;

	public WaypointTemplateService(WaypointManager manager, String defaultIconId) {
		this.manager = manager;
		this.defaultIconId = defaultIconId;
	}
	public String capture(Waypoint group, String desiredNameRaw, BlockPos anchorPos, WaypointTemplates.Facing facing) {
		if (group == null || group.getType() != Waypoint.Type.GROUP || anchorPos == null || facing == null) {
			return null;
		}		GroupData data = manager.getGroupData(group.getId());
		if (data == null || data.size() <= 0) {
			return null;
		}


		WaypointTemplates.Template t = new WaypointTemplates.Template();
		String desired = desiredNameRaw != null ? desiredNameRaw.trim() : "";
		if (!desired.isEmpty()) {
			t.name = desired;
		} else {
			String baseName = group.getName() != null ? group.getName().trim() : "";
			baseName = stripTrailingCountSuffix(baseName);
			t.name = baseName.isEmpty() ? "Group" : baseName;
		}

		WaypointTemplates.Anchor anchor = new WaypointTemplates.Anchor();
		anchor.x = anchorPos.getX();
		anchor.y = anchorPos.getY();
		anchor.z = anchorPos.getZ();
		anchor.facing = facing;
		t.anchor = anchor;

		WaypointTemplates.Group g = new WaypointTemplates.Group();
		g.colorRgb = group.getColor() & 0xFFFFFF;
		g.hueDeg = group.getHueDeg();
		g.saturation = group.getSaturation();
		g.value = group.getValue();
		g.iconId = group.getIconId();
		g.collapsedIconId = group.getIconId();
		g.collapsed = true;
		g.displayMode = group.getDisplayMode();
		g.labelType = group.getLabelType();
		g.iconLabelMode = group.getIconLabelMode();
		g.locked = group.isLocked();
		if (group.hasRenderThroughWallsOverride()) g.renderThroughWallsOverride = group.getRenderThroughWallsOverride();
		if (group.hasOutlineOpacityPercentOverride()) g.outlineOpacityPercentOverride = group.getOutlineOpacityPercentOverride();
		if (group.hasFillOpacityPercentOverride()) g.fillOpacityPercentOverride = group.getFillOpacityPercentOverride();
		if (group.hasOutlineThicknessOverride()) g.outlineThicknessOverride = group.getOutlineThicknessOverride();
		if (group.hasIconScaleOverride()) g.iconScaleOverride = group.getIconScaleOverride();
		if (group.hasShowDistanceOverride()) g.showDistanceOverride = group.getShowDistanceOverride();
		if (group.hasLabelFadeRangeOverride()) {
			g.labelFadeStartBlocksOverride = group.getLabelFadeStartBlocksOverride();
			g.labelFadeEndBlocksOverride = group.getLabelFadeEndBlocksOverride();
		}
		g.sourcePresetId = group.getSourcePresetId();
		g.labelComposition = com.wwaypoints.client.label.compose.LabelCompositions.deepCopy(group.getLabelComposition());
		g.labelGlobals = com.wwaypoints.client.label.preset.LabelGlobals.copy(group.getLabelGlobals());
		g.pendingBlockIconResolution = group.hasPendingBlockIconResolution();
		t.group = g;

		List<WaypointTemplates.Member> members = new ArrayList<>();
		for (String memberId : data.getMemberIds()) {
			Waypoint wp = manager.getById(memberId);
			if (wp == null || wp.getType() == Waypoint.Type.GROUP) {
				continue;
			}
			BlockPos p = wp.getPosition();
			WaypointTemplates.Member m = new WaypointTemplates.Member();
			m.dx = p.getX() - anchorPos.getX();
			m.dy = p.getY() - anchorPos.getY();
			m.dz = p.getZ() - anchorPos.getZ();
			m.type = wp.getType();
			m.name = wp.getName();
			m.colorRgb = wp.getColor() & 0xFFFFFF;
			m.hueDeg = wp.getHueDeg();
			m.saturation = wp.getSaturation();
			m.value = wp.getValue();
			m.iconId = wp.getIconId();
			m.displayMode = wp.getDisplayMode();
			m.labelType = wp.getLabelType();
			m.iconLabelMode = wp.getIconLabelMode();
			m.locked = wp.isLocked();
			if (wp.hasRenderThroughWallsOverride()) m.renderThroughWallsOverride = wp.getRenderThroughWallsOverride();
			if (wp.hasOutlineOpacityPercentOverride()) m.outlineOpacityPercentOverride = wp.getOutlineOpacityPercentOverride();
			if (wp.hasFillOpacityPercentOverride()) m.fillOpacityPercentOverride = wp.getFillOpacityPercentOverride();
			if (wp.hasOutlineThicknessOverride()) m.outlineThicknessOverride = wp.getOutlineThicknessOverride();
			if (wp.hasIconScaleOverride()) m.iconScaleOverride = wp.getIconScaleOverride();
			if (wp.hasShowDistanceOverride()) m.showDistanceOverride = wp.getShowDistanceOverride();
			if (wp.hasLabelFadeRangeOverride()) {
				m.labelFadeStartBlocksOverride = wp.getLabelFadeStartBlocksOverride();
				m.labelFadeEndBlocksOverride = wp.getLabelFadeEndBlocksOverride();
			}
			m.sourcePresetId = wp.getSourcePresetId();
			m.labelComposition = com.wwaypoints.client.label.compose.LabelCompositions.deepCopy(wp.getLabelComposition());
			m.labelGlobals = com.wwaypoints.client.label.preset.LabelGlobals.copy(wp.getLabelGlobals());
			m.pendingBlockIconResolution = wp.hasPendingBlockIconResolution();
			m.blockModelShape = BlockModelHighlightGeometry.captureCurrentOrStoredShapeData(p, wp.getBlockModelShape());

			if (wp.getType() == Waypoint.Type.CLUMP) {
				ClumpData cd = manager.getClumpData(wp.getId());
				if (cd != null) {
					m.clumpOpen = cd.isOpen();
					m.clumpMembers = new ArrayList<>();
					for (ClumpData.Member cm : cd.getMembersByPos().values()) {
						if (cm == null || cm.pos() == null) continue;
						WaypointTemplates.ClumpMember ctm = new WaypointTemplates.ClumpMember();
						ctm.dx = cm.pos().getX() - anchorPos.getX();
						ctm.dy = cm.pos().getY() - anchorPos.getY();
						ctm.dz = cm.pos().getZ() - anchorPos.getZ();
						ctm.name = cm.name();
						ctm.colorRgb = cm.color() & 0xFFFFFF;
						ctm.iconId = cm.iconId();
						ctm.blockModelShape = BlockModelHighlightGeometry.captureCurrentOrStoredShapeData(cm.pos(), cm.blockModelShape());
						m.clumpMembers.add(ctm);
					}
				}
			}
			members.add(m);
		}
		t.members = members;
		if (t.members.isEmpty()) {
			return null;
		}

		String finalName = WaypointTemplates.addTemplate(t);
		return finalName;
	}

	public boolean apply(WaypointTemplates.Template template, BlockPos applyAnchorPos, WaypointTemplates.Facing applyFacing) {
		if (template == null || template.anchor == null || template.group == null || template.members == null || applyAnchorPos == null || applyFacing == null) {
			return false;
		}
		int turns = WaypointTemplates.rotationDeltaQuarterTurns(template.anchor.facing, applyFacing);

		// Strict apply: if anything would overlap an existing waypoint/clump member, abort entirely.
		if (hasTemplatePlacementCollision(template, applyAnchorPos, turns)) {
			return false;
		}

		boolean applyAsFolder = false;
		Waypoint container = createTemplateContainer(template, applyAnchorPos, applyAsFolder);
		for (WaypointTemplates.Member member : template.members) {
			applyTemplateMember(container, applyAsFolder, member, applyAnchorPos, turns);
		}

		return true;
	}

	private Waypoint createTemplateContainer(WaypointTemplates.Template template, BlockPos applyAnchorPos, boolean applyAsFolder) {
		String groupName = WaypointTemplates.uniqueGroupNameForApply(manager, template.name);
		WaypointTemplates.Group group = template.group;
		Waypoint container = applyAsFolder
			? manager.createEmptyFolder(groupName, group.colorRgb)
			: manager.createEmptyGroup(groupName, applyAnchorPos, group.colorRgb);
		applyTemplateGroupStyle(container, group);
		return container;
	}

	private void applyTemplateGroupStyle(Waypoint container, WaypointTemplates.Group group) {
		container.setColorHsv(group.hueDeg, group.saturation, group.value);
		container.setLocked(group.locked);
		Waypoint.DisplayMode displayMode = group.displayMode != null
			? group.displayMode
			: ((group.labelType != null && group.labelType == Waypoint.LabelType.NONE) ? Waypoint.DisplayMode.BLOCK_ONLY : Waypoint.DisplayMode.BOTH);
		container.setDisplayMode(displayMode);
		container.setLabelType(safeTemplateLabelType(group.labelType, group.iconLabelMode, container.getDisplayMode()));
		container.setIconLabelMode(Waypoint.IconLabelMode.BLOCK);
		String groupIcon = (group.iconId != null && !group.iconId.isBlank()) ? group.iconId : defaultIconId;
		if (groupIcon != null && !groupIcon.isBlank()) {
			container.setIconId(groupIcon);
		}
		if (group.renderThroughWallsOverride != null) container.setRenderThroughWallsOverride(group.renderThroughWallsOverride);
		if (group.outlineOpacityPercentOverride != null) container.setOutlineOpacityPercentOverride(group.outlineOpacityPercentOverride);
		if (group.fillOpacityPercentOverride != null) container.setFillOpacityPercentOverride(group.fillOpacityPercentOverride);
		if (group.outlineThicknessOverride != null) container.setOutlineThicknessOverride(group.outlineThicknessOverride);
		if (group.iconScaleOverride != null) container.setIconScaleOverride(group.iconScaleOverride);
		if (group.showDistanceOverride != null) container.setShowDistanceOverride(group.showDistanceOverride);
		if (group.labelFadeStartBlocksOverride != null && group.labelFadeEndBlocksOverride != null) {
			container.setLabelFadeRangeOverride(group.labelFadeStartBlocksOverride, group.labelFadeEndBlocksOverride);
		}
		applyTemplateLabelStyle(container, group.sourcePresetId, group.labelComposition, group.labelGlobals, group.pendingBlockIconResolution);
	}

	private void applyTemplateMember(Waypoint container, boolean applyAsFolder, WaypointTemplates.Member member, BlockPos anchorPos, int turns) {
		if (member == null) return;
		BlockPos pos = templateMemberPosition(member, anchorPos, turns);
		Waypoint.Type type = templateMemberType(member);
		if (type == Waypoint.Type.CLUMP) {
			applyTemplateClumpMember(container, applyAsFolder, member, pos, anchorPos, turns);
			return;
		}
		Waypoint waypoint = manager.createWaypoint(pos, member.name != null ? member.name : "", member.colorRgb, member.iconId, member.locked, type);
		BlockModelShape shape = rotateTemplateShape(member.blockModelShape, turns);
		waypoint.setBlockModelShape(shape);
		BlockModelHighlightGeometry.refreshShapeCache(pos, shape);
		applyTemplateMemberStyle(waypoint, member);
		addTemplateWaypointToContainer(container, waypoint, applyAsFolder);
	}

	private BlockPos templateMemberPosition(WaypointTemplates.Member member, BlockPos anchorPos, int turns) {
		BlockPos offset = new BlockPos(member.dx, member.dy, member.dz);
		BlockPos rotated = WaypointTemplates.rotateOffset(offset, turns);
		return anchorPos.offset(rotated.getX(), rotated.getY(), rotated.getZ());
	}

	private static Waypoint.Type templateMemberType(WaypointTemplates.Member member) {
		Waypoint.Type type = member.type != null ? member.type : Waypoint.Type.NORMAL;
		return type == Waypoint.Type.GROUP ? Waypoint.Type.NORMAL : type;
	}

	private void applyTemplateClumpMember(Waypoint container, boolean applyAsFolder, WaypointTemplates.Member member, BlockPos pos, BlockPos anchorPos, int turns) {
		Waypoint waypoint = manager.createWaypoint(pos, member.name != null ? member.name : "", member.colorRgb, member.iconId, member.locked, Waypoint.Type.CLUMP);
		BlockModelShape shape = rotateTemplateShape(member.blockModelShape, turns);
		waypoint.setBlockModelShape(shape);
		applyTemplateMemberStyle(waypoint, member);
		ClumpData clumpData = manager.getClumpData(waypoint.getId());
		if (clumpData != null) {
			applyTemplateClumpMembers(clumpData, member, pos, anchorPos, turns);
		}
		BlockModelHighlightGeometry.refreshShapeCache(pos, shape);
		addTemplateWaypointToContainer(container, waypoint, applyAsFolder);
	}

	/** Materializes the saved style without registering a waypoint or updating the live shape cache. */
	public static Waypoint previewMember(WaypointTemplates.Member member, String id, BlockPos position) {
		Waypoint waypoint = new Waypoint(id, position, member.name != null ? member.name : "",
			member.colorRgb, member.iconId, member.locked, templateMemberType(member));
		applyTemplateMemberStyle(waypoint, member);
		return waypoint;
	}

	private static void applyTemplateMemberStyle(Waypoint waypoint, WaypointTemplates.Member member) {
		waypoint.setColorHsv(member.hueDeg, member.saturation, member.value);
		Waypoint.DisplayMode displayMode = member.displayMode != null
			? member.displayMode
			: ((member.labelType != null && member.labelType == Waypoint.LabelType.NONE) ? Waypoint.DisplayMode.BLOCK_ONLY : Waypoint.DisplayMode.BOTH);
		waypoint.setDisplayMode(displayMode);
		waypoint.setLabelType(safeTemplateLabelType(member.labelType, member.iconLabelMode, waypoint.getDisplayMode()));
		waypoint.setIconLabelMode(Waypoint.IconLabelMode.BLOCK);
		if (member.outlineOpacityPercentOverride != null) waypoint.setOutlineOpacityPercentOverride(member.outlineOpacityPercentOverride);
		if (member.fillOpacityPercentOverride != null) waypoint.setFillOpacityPercentOverride(member.fillOpacityPercentOverride);
		if (member.outlineThicknessOverride != null) waypoint.setOutlineThicknessOverride(member.outlineThicknessOverride);
		if (member.iconScaleOverride != null) waypoint.setIconScaleOverride(member.iconScaleOverride);
		if (member.showDistanceOverride != null) waypoint.setShowDistanceOverride(member.showDistanceOverride);
		if (member.renderThroughWallsOverride != null) waypoint.setRenderThroughWallsOverride(member.renderThroughWallsOverride);
		if (member.labelFadeStartBlocksOverride != null && member.labelFadeEndBlocksOverride != null) {
			waypoint.setLabelFadeRangeOverride(member.labelFadeStartBlocksOverride, member.labelFadeEndBlocksOverride);
		}
		applyTemplateLabelStyle(waypoint, member.sourcePresetId, member.labelComposition, member.labelGlobals, member.pendingBlockIconResolution);
	}

	private static Waypoint.LabelType safeTemplateLabelType(Waypoint.LabelType labelType, Waypoint.IconLabelMode iconLabelMode, Waypoint.DisplayMode displayMode) {
		Waypoint.LabelType result = labelType != null ? labelType : Waypoint.LabelType.INITIAL;
		if (result == Waypoint.LabelType.ICON && iconLabelMode == Waypoint.IconLabelMode.FIRST_LETTER) {
			result = Waypoint.LabelType.INITIAL;
		}
		if (displayMode.includesLabel() && result == Waypoint.LabelType.NONE) {
			result = Waypoint.LabelType.INITIAL;
		}
		return result;
	}

	private void applyTemplateClumpMembers(ClumpData clumpData, WaypointTemplates.Member member, BlockPos rootPos, BlockPos anchorPos, int turns) {
		clumpData.setOpen(member.clumpOpen == null ? true : Boolean.TRUE.equals(member.clumpOpen));
		clumpData.clear();
		java.util.ArrayList<ClumpData.Member> membersToAdd = new java.util.ArrayList<>();
		boolean hasRoot = false;
		if (member.clumpMembers != null) {
			for (WaypointTemplates.ClumpMember clumpMember : member.clumpMembers) {
				if (clumpMember == null) continue;
				BlockPos memberPos = templateClumpMemberPosition(clumpMember, anchorPos, turns);
				if (rootPos.equals(memberPos)) {
					hasRoot = true;
				}
				BlockModelShape shape = rotateTemplateShape(clumpMember.blockModelShape, turns);
				membersToAdd.add(new ClumpData.Member(
					memberPos,
					clumpMember.name != null ? clumpMember.name : "",
					clumpMember.colorRgb,
					(clumpMember.iconId != null && !clumpMember.iconId.isBlank()) ? clumpMember.iconId : defaultIconId,
					shape
				));
			}
		}
		if (!hasRoot) {
			BlockModelShape shape = rotateTemplateShape(member.blockModelShape, turns);
			membersToAdd.add(new ClumpData.Member(rootPos, "", member.colorRgb, (member.iconId != null && !member.iconId.isBlank()) ? member.iconId : defaultIconId, shape));
		}
		for (ClumpData.Member clumpMember : membersToAdd) {
			clumpData.putMember(clumpMember);
		}
		for (ClumpData.Member clumpMember : membersToAdd) {
			BlockModelHighlightGeometry.refreshShapeCache(clumpMember.pos(), clumpMember.blockModelShape());
		}
	}

	private BlockModelShape rotateTemplateShape(BlockModelShape shape, int turns) {
		return shape != null ? shape.rotatedY(turns) : null;
	}

	private BlockPos templateClumpMemberPosition(WaypointTemplates.ClumpMember member, BlockPos anchorPos, int turns) {
		BlockPos offset = new BlockPos(member.dx, member.dy, member.dz);
		BlockPos rotated = WaypointTemplates.rotateOffset(offset, turns);
		return anchorPos.offset(rotated.getX(), rotated.getY(), rotated.getZ());
	}

	private void addTemplateWaypointToContainer(Waypoint container, Waypoint waypoint, boolean applyAsFolder) {
		if (applyAsFolder) {
			manager.addMemberToFolder(container, waypoint);
		} else {
			manager.addMemberToGroup(container, waypoint);
		}
	}
	private static void applyTemplateLabelStyle(
		Waypoint waypoint,
		String sourcePresetId,
		com.wwaypoints.client.label.compose.LabelComposition labelComposition,
		com.wwaypoints.client.label.preset.LabelGlobals labelGlobals,
		boolean pendingBlockIconResolution
	) {
		if (waypoint == null) return;
		if (sourcePresetId != null && !sourcePresetId.isBlank()) {
			waypoint.setSourcePresetId(sourcePresetId);
			waypoint.setLabelType(Waypoint.LabelType.STYLIST);
		}
		if (labelComposition != null) {
			waypoint.setLabelComposition(com.wwaypoints.client.label.compose.LabelCompositions.deepCopy(labelComposition));
			waypoint.setLabelType(Waypoint.LabelType.STYLIST);
		}
		if (labelGlobals != null) {
			waypoint.setLabelGlobals(com.wwaypoints.client.label.preset.LabelGlobals.copy(labelGlobals));
			waypoint.setLabelType(Waypoint.LabelType.STYLIST);
		}
		waypoint.setPendingBlockIconResolution(pendingBlockIconResolution);
	}

	private boolean hasTemplatePlacementCollision(WaypointTemplates.Template template, BlockPos applyAnchorPos, int turns) {
		if (template == null || applyAnchorPos == null || template.members == null) {
			return true;
		}
		java.util.HashSet<BlockPos> plannedBlocks = new java.util.HashSet<>();

		for (WaypointTemplates.Member m : template.members) {
			if (m == null) continue;
			BlockPos off = new BlockPos(m.dx, m.dy, m.dz);
			BlockPos rotated = WaypointTemplates.rotateOffset(off, turns);
			BlockPos pos = applyAnchorPos.offset(rotated.getX(), rotated.getY(), rotated.getZ());

			Waypoint.Type type = m.type != null ? m.type : Waypoint.Type.NORMAL;
			if (type == Waypoint.Type.GROUP) type = Waypoint.Type.NORMAL;

			if (type != Waypoint.Type.CLUMP) {
				if (!plannedBlocks.add(pos) || manager.isOccupied(pos)) {
					return true;
				}
				continue;
			}

			// Clumps occupy all of their member blocks (including the root block). The CLUMP waypoint's own position
			// may match a member, so we only track collisions per occupied block.
			java.util.ArrayList<BlockPos> memberBlocks = new java.util.ArrayList<>();
			boolean hasRoot = false;
			if (m.clumpMembers != null) {
				for (WaypointTemplates.ClumpMember cm : m.clumpMembers) {
					if (cm == null) continue;
					BlockPos cmOff = new BlockPos(cm.dx, cm.dy, cm.dz);
					BlockPos cmRot = WaypointTemplates.rotateOffset(cmOff, turns);
					BlockPos cmPos = applyAnchorPos.offset(cmRot.getX(), cmRot.getY(), cmRot.getZ());
					memberBlocks.add(cmPos);
					if (pos.equals(cmPos)) {
						hasRoot = true;
					}
				}
			}
			if (!hasRoot) {
				memberBlocks.add(pos);
			}

			for (BlockPos block : memberBlocks) {
				if (!plannedBlocks.add(block) || manager.isOccupied(block)) {
					return true;
				}
			}
		}
		return false;
	}

	private String stripTrailingCountSuffix(String name) {
		if (name == null) return "";
		String n = name.trim();
		if (!n.endsWith(")")) return n;
		int open = n.lastIndexOf('(');
		if (open < 0) return n;
		String inner = n.substring(open + 1, n.length() - 1).trim();
		if (inner.isEmpty()) return n;
		for (int i = 0; i < inner.length(); i++) {
			if (!Character.isDigit(inner.charAt(i))) return n;
		}
		String before = n.substring(0, open).trim();
		return before.isEmpty() ? n : before;
	}

}
