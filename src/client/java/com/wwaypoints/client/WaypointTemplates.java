package com.wwaypoints.client;

import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.preset.LabelGlobals;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Client-local waypoint-group templates. Not tied to any world/server/dimension.
 */
public final class WaypointTemplates {
	public enum Facing {
		NORTH,
		EAST,
		SOUTH,
		WEST;

		public static Facing fromPlayer(Minecraft mc) {
			if (mc == null || mc.player == null) return NORTH;
			Direction d = mc.player.getDirection();
			if (d == null) return NORTH;
			return switch (d) {
				case NORTH -> NORTH;
				case EAST -> EAST;
				case SOUTH -> SOUTH;
				case WEST -> WEST;
				default -> NORTH;
			};
		}
	}

	public static final class Template {
		public String name;
		public Anchor anchor;
		public Group group;
		public List<Member> members;
	}

	public static final class Anchor {
		public int x;
		public int y;
		public int z;
		public Facing facing;
	}

	public static final class Group {
		public int colorRgb;
		public float hueDeg;
		public float saturation;
		public float value;
		public String iconId;
		public String collapsedIconId;
		public boolean collapsed;

		public Waypoint.DisplayMode displayMode;
		public Waypoint.LabelType labelType;
		public Waypoint.IconLabelMode iconLabelMode;
		public boolean locked;

		public Boolean renderThroughWallsOverride;
		public Integer outlineOpacityPercentOverride;
		public Integer fillOpacityPercentOverride;
		public Float outlineThicknessOverride;
		public Float iconScaleOverride;
		public Boolean showDistanceOverride;
		public Float labelFadeStartBlocksOverride;
		public Float labelFadeEndBlocksOverride;
		public String sourcePresetId;
		public LabelComposition labelComposition;
		public LabelGlobals labelGlobals;
		public boolean pendingBlockIconResolution;
	}

	public static final class Member {
		public int dx;
		public int dy;
		public int dz;

		public Waypoint.Type type;
		public String name;

		// For CLUMP waypoints, this stores the clump's internal member blocks (still relative to the template anchor).
		public Boolean clumpOpen;
		public List<ClumpMember> clumpMembers;

		public int colorRgb;
		public float hueDeg;
		public float saturation;
		public float value;

		public String iconId;
		public Waypoint.DisplayMode displayMode;
		public Waypoint.LabelType labelType;
		public Waypoint.IconLabelMode iconLabelMode;
		public boolean locked;

		public Boolean renderThroughWallsOverride;
		public Integer outlineOpacityPercentOverride;
		public Integer fillOpacityPercentOverride;
		public Float outlineThicknessOverride;
		public Float iconScaleOverride;
		public Boolean showDistanceOverride;
		public Float labelFadeStartBlocksOverride;
		public Float labelFadeEndBlocksOverride;
		public String sourcePresetId;
		public LabelComposition labelComposition;
		public LabelGlobals labelGlobals;
		public boolean pendingBlockIconResolution;
		public BlockModelShape blockModelShape;
	}

	public static final class ClumpMember {
		public int dx;
		public int dy;
		public int dz;
		public String name;
		public int colorRgb;
		public String iconId;
		public BlockModelShape blockModelShape;
	}

	private static final List<Template> TEMPLATES = new ArrayList<>();

	private WaypointTemplates() {
	}

	public static void load() {
		synchronized (TEMPLATES) {
			TEMPLATES.clear();
			TEMPLATES.addAll(WaypointTemplatesStorage.load());
		}
	}

	public static void clearNoSave() {
		synchronized (TEMPLATES) {
			TEMPLATES.clear();
		}
	}

	public static void save() {
		synchronized (TEMPLATES) {
			WaypointTemplatesStorage.save(TEMPLATES);
		}
	}

	public static List<Template> all() {
		synchronized (TEMPLATES) {
			return Collections.unmodifiableList(new ArrayList<>(TEMPLATES));
		}
	}

	public static boolean normalizeLoadedTemplate(Template t) {
		if (t == null || t.name == null || t.name.isBlank()) {
			return false;
		}
		if (t.anchor == null) {
			t.anchor = new Anchor();
			t.anchor.facing = Facing.NORTH;
		}
		if (t.anchor.facing == null) {
			t.anchor.facing = Facing.NORTH;
		}
		if (t.group == null) {
			t.group = new Group();
			t.group.colorRgb = 0xAAAAAA;
		}
		if (t.members == null) {
			t.members = List.of();
		}
		if (t.group.displayMode == null) {
			Waypoint.LabelType lt = t.group.labelType != null ? t.group.labelType : Waypoint.LabelType.INITIAL;
			t.group.displayMode = lt == Waypoint.LabelType.NONE ? Waypoint.DisplayMode.BLOCK_ONLY : Waypoint.DisplayMode.BOTH;
		}
		for (Member m : t.members) {
			if (m == null) continue;
			if (m.displayMode == null) {
				Waypoint.LabelType lt = m.labelType != null ? m.labelType : Waypoint.LabelType.INITIAL;
				m.displayMode = lt == Waypoint.LabelType.NONE ? Waypoint.DisplayMode.BLOCK_ONLY : Waypoint.DisplayMode.BOTH;
			}
		}
		return true;
	}

	public static String addTemplate(Template template) {
		if (template == null) {
			return null;
		}
		String unique = append(template);
		save();
		return unique;
	}

	/** Adds a template from a file. Returns null and takes it out again when the library cannot be saved. */
	public static String importTemplate(Template template) {
		if (template == null) {
			return null;
		}
		synchronized (TEMPLATES) {
			String unique = append(template);
			boolean saved = false;
			try {
				saved = WaypointTemplatesStorage.save(TEMPLATES);
			} finally {
				if (!saved) TEMPLATES.removeIf(added -> added == template);
			}
			return saved ? unique : null;
		}
	}

	private static String append(Template template) {
		String base = template.name != null ? template.name.trim() : "";
		if (base.isEmpty()) {
			base = "Template";
		}
		String unique = uniqueTemplateName(base);
		template.name = unique;
		synchronized (TEMPLATES) {
			TEMPLATES.add(template);
		}
		return unique;
	}

	public static boolean deleteTemplate(String templateName) {
		if (templateName == null) return false;
		synchronized (TEMPLATES) {
			boolean removed = TEMPLATES.removeIf(t -> t != null && templateName.equalsIgnoreCase(t.name));
			if (removed) {
				save();
			}
			return removed;
		}
	}

	public static String renameTemplate(String oldName, String newNameRaw) {
		if (oldName == null || newNameRaw == null) return null;
		String nextBase = newNameRaw.trim();
		if (nextBase.isEmpty()) return null;
		synchronized (TEMPLATES) {
			Template t = null;
			for (Template cur : TEMPLATES) {
				if (cur != null && oldName.equalsIgnoreCase(cur.name)) {
					t = cur;
					break;
				}
			}
			if (t == null) return null;
			String unique = uniqueTemplateName(nextBase, oldName);
			t.name = unique;
			save();
			return unique;
		}
	}

	public static boolean updateGroupSettings(String templateName, Group group) {
		if (templateName == null || group == null) return false;
		synchronized (TEMPLATES) {
			for (Template t : TEMPLATES) {
				if (t != null && templateName.equalsIgnoreCase(t.name)) {
					t.group = group;
					save();
					return true;
				}
			}
		}
		return false;
	}

	public static boolean moveTemplateToIndex(String templateName, int toIdx) {
		if (templateName == null || templateName.isBlank()) {
			return false;
		}
		synchronized (TEMPLATES) {
			int fromIdx = -1;
			for (int i = 0; i < TEMPLATES.size(); i++) {
				Template t = TEMPLATES.get(i);
				if (t != null && t.name != null && templateName.equalsIgnoreCase(t.name)) {
					fromIdx = i;
					break;
				}
			}
			if (fromIdx < 0) {
				return false;
			}
			int clamped = Mth.clamp(toIdx, 0, Math.max(0, TEMPLATES.size() - 1));
			if (fromIdx == clamped) {
				return true;
			}
			Template moved = TEMPLATES.remove(fromIdx);
			TEMPLATES.add(clamped, moved);
			save();
			return true;
		}
	}

	public static BlockPos rotateOffset(BlockPos offset, int quarterTurnsClockwise) {
		if (offset == null) return BlockPos.ZERO;
		int turns = ((quarterTurnsClockwise % 4) + 4) % 4;
		int x = offset.getX();
		int y = offset.getY();
		int z = offset.getZ();
		return switch (turns) {
			case 0 -> new BlockPos(x, y, z);
			case 1 -> new BlockPos(-z, y, x);
			case 2 -> new BlockPos(-x, y, -z);
			case 3 -> new BlockPos(z, y, -x);
			default -> new BlockPos(x, y, z);
		};
	}

	public static int rotationDeltaQuarterTurns(Facing from, Facing to) {
		int a = from != null ? from.ordinal() : Facing.NORTH.ordinal();
		int b = to != null ? to.ordinal() : Facing.NORTH.ordinal();
		return Mth.positiveModulo(b - a, 4);
	}

	private static String uniqueTemplateName(String base) {
		return uniqueTemplateName(base, null);
	}

	private static String uniqueTemplateName(String base, String ignoreExistingName) {
		String baseName = base != null ? base.trim() : "";
		if (baseName.isEmpty()) baseName = "Template";
		synchronized (TEMPLATES) {
			if (!templateNameExistsIgnore(baseName, ignoreExistingName)) {
				return baseName;
			}
			for (int i = 2; i < 10_000; i++) {
				String candidate = baseName + " (" + i + ")";
				if (!templateNameExistsIgnore(candidate, ignoreExistingName)) {
					return candidate;
				}
			}
		}
		return baseName + " (" + System.currentTimeMillis() + ")";
	}

	public static String uniqueGroupNameForApply(WaypointManager manager, String templateName) {
		String baseName = templateName != null ? templateName.trim() : "";
		if (baseName.isEmpty()) baseName = "Template";
		if (manager == null) return baseName;
		if (!groupNameExists(manager, baseName)) return baseName;

		String first = baseName + " (Copy)";
		if (!groupNameExists(manager, first)) return first;

		for (int i = 2; i < 10_000; i++) {
			String candidate = baseName + " (Copy " + i + ")";
			if (!groupNameExists(manager, candidate)) {
				return candidate;
			}
		}
		return baseName + " (Copy " + System.currentTimeMillis() + ")";
	}

	private static boolean templateNameExistsIgnore(String candidate, String ignoreExistingName) {
		if (candidate == null) return false;
		for (Template t : TEMPLATES) {
			if (t == null || t.name == null) continue;
			if (ignoreExistingName != null && t.name.equalsIgnoreCase(ignoreExistingName)) continue;
			if (t.name.equalsIgnoreCase(candidate)) return true;
		}
		return false;
	}

	private static boolean groupNameExists(WaypointManager manager, String candidate) {
		if (manager == null || candidate == null) return false;
		for (Waypoint wp : manager.getInternal()) {
			if (wp == null || wp.getType() != Waypoint.Type.GROUP) continue;
			if (sameName(wp.getName(), candidate)) return true;
		}
		return false;
	}

	private static boolean sameName(String a, String b) {
		String x = a != null ? a.trim() : "";
		String y = b != null ? b.trim() : "";
		return x.equalsIgnoreCase(y);
	}
}
