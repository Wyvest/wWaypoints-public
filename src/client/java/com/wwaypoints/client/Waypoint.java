package com.wwaypoints.client;

import com.wwaypoints.client.label.compose.LabelComposition;
import com.wwaypoints.client.label.compose.LabelCompositions;
import com.wwaypoints.client.label.preset.LabelGlobals;
import net.minecraft.core.BlockPos;

/**
 * Represents a single waypoint (normal or trap anchor placeholder for now).
 */
public class Waypoint {
	private static final String[] DIST_0_TO_999 = new String[1000];
	// 1.0K .. 9.9K (tenths 10..99)
	private static final String[] DIST_K_TENTHS = new String[90];
	// 10K .. 999K
	private static final String[] DIST_K_WHOLE = new String[990];
	// 1.0M .. 9.9M (tenths 10..99)
	private static final String[] DIST_M_TENTHS = new String[90];
	private static final String DIST_10K = "[10K]";
	private static final String DIST_1_0M = "[1.0M]";
	private static final String DIST_10M = "[10M]";

	static {
		for (int i = 0; i < DIST_0_TO_999.length; i++) {
			DIST_0_TO_999[i] = "[" + i + "m]";
		}
		for (int tenths = 10; tenths <= 99; tenths++) {
			int whole = tenths / 10;
			int frac = tenths % 10;
			DIST_K_TENTHS[tenths - 10] = "[" + whole + "." + frac + "K]";
			DIST_M_TENTHS[tenths - 10] = "[" + whole + "." + frac + "M]";
		}
		for (int k = 10; k <= 999; k++) {
			DIST_K_WHOLE[k - 10] = "[" + k + "K]";
		}
	}

	public enum Type {
		NORMAL,
		CLUMP,
		GROUP,
		FOLDER
	}

	public enum DisplayMode {
		BOTH(true, true),
		LABEL_ONLY(true, false),
		BLOCK_ONLY(false, true),
		HIDDEN(false, false);

		private final boolean includesLabel;
		private final boolean includesBlock;

		DisplayMode(boolean includesLabel, boolean includesBlock) {
			this.includesLabel = includesLabel;
			this.includesBlock = includesBlock;
		}

		public boolean includesLabel() {
			return includesLabel;
		}

		public boolean includesBlock() {
			return includesBlock;
		}
	}

	public enum LabelType {
		NONE,
		// TEXT/ICON/INITIAL are legacy serialized values. Do not remove them until a
		// dedicated migration converts old waypoint/config/template data to presets.
		TEXT,
		ICON,
		INITIAL,
		STYLIST
	}

	public enum IconLabelMode {
		BLOCK,
		FIRST_LETTER
	}

	private final String id;
	private BlockPos position;
	private String name;
	/** Cached RGB color (0xRRGGBB). Persisted as HSV. */
	private int color;
	/** 0..360 */
	private float hueDeg;
	/** 0..1 */
	private float saturation;
	/** 0..1 */
	private float value;
	private String iconId;
	private DisplayMode displayMode = DisplayMode.BOTH;
	private LabelType labelType = LabelType.NONE;
	private IconLabelMode iconLabelMode = IconLabelMode.BLOCK;
	private boolean hidden;
	private boolean locked;
	private final Type type;
	/** -1 means "use global default". */
	private int outlineOpacityPercentOverride = -1;
	/** -1 means "use global default". */
	private int fillOpacityPercentOverride = -1;
	/** NaN means "use global default". */
	private float outlineThicknessOverride = Float.NaN;
	/** NaN means "use global default". */
	private float iconScaleOverride = Float.NaN;
	/** Null means "use global default". */
	private Boolean showDistanceOverride;
	/** Null means "use global default". */
	private Boolean renderThroughWallsOverride;
	/** NaN means "use global default". */
	private float labelFadeStartBlocksOverride = Float.NaN;
	/** NaN means "use global default". */
	private float labelFadeEndBlocksOverride = Float.NaN;
	/** NaN means "use global default". Group-only. */
	private float groupCollapseDistanceOverride = Float.NaN;
	/** Hoplite: auto supply drop waypoint (client-only behavior). */
	private boolean autoSupplyDrop;
	/** Hoplite: auto pick waypoint (client-only behavior). */
	private boolean autoPickWaypoint;
	/** Client: death waypoint (auto-removed when you get close). */
	private boolean deathWaypoint;
	/** Client: death waypoint property (defaults to ON when missing). */
	private Boolean deleteOnArrival;
	/** Label preset this waypoint was applied from; null means no preset link. */
	private String sourcePresetId;
	/** Customized per-waypoint label composition snapshot; null means use source preset/default. */
	private LabelComposition labelComposition;
	/** Customized per-waypoint label globals snapshot; null means use source preset/default. */
	private LabelGlobals labelGlobals;
	/** Import-time marker: resolve this waypoint's stylist icon from the world block when its dimension is loaded. */
	private boolean pendingBlockIconResolution;
	/** When true, the stored Y is an anchor only; labels follow the player's eye Y and block display is suppressed. */
	private boolean dynamicY;
	private double dynamicYOffset;
	/** Last non-air block model used for this waypoint's block highlight. */
	private BlockModelShape blockModelShape;
	/** Folder-only local navigation shortcut. Stored as an InputConstants key name. */
	private String folderNavigationKeybind;

	// Render caches (not persisted)
	private transient String cachedName;
	private transient String cachedTrimmedName;
	private transient String cachedBoxText;
	private transient String cachedFirstLetter;
	private transient int cachedPosX = Integer.MIN_VALUE;
	private transient int cachedPosY = Integer.MIN_VALUE;
	private transient int cachedPosZ = Integer.MIN_VALUE;
	private transient boolean cachedDynamicY;
	private transient double cachedDynamicYOffset = Double.NaN;
	private transient String cachedPosLabel;
	private transient int cachedDistanceBlocks = Integer.MIN_VALUE;
	private transient String cachedDistanceLabel;

	public Waypoint(String id, BlockPos position, String name, int color, String iconId, boolean locked, Type type) {
		this.id = id;
		this.position = position;
		this.name = name;
		this.color = color & 0xFFFFFF;
		float[] hsv = ColorUtil.rgbToHsv(this.color);
		this.hueDeg = hsv[0];
		this.saturation = hsv[1];
		this.value = hsv[2];
		this.iconId = iconId;
		this.locked = locked;
		this.type = type;
	}

	/** Independent editable state, preserving the exact HSV and RGB values and leaving render caches empty. */
	public Waypoint(String id, Waypoint source) {
		this.id = id;
		position = source.position.immutable();
		name = source.name;
		color = source.color;
		hueDeg = source.hueDeg;
		saturation = source.saturation;
		value = source.value;
		iconId = source.iconId;
		displayMode = source.displayMode;
		labelType = source.labelType;
		iconLabelMode = source.iconLabelMode;
		hidden = source.hidden;
		locked = source.locked;
		type = source.type;
		outlineOpacityPercentOverride = source.outlineOpacityPercentOverride;
		fillOpacityPercentOverride = source.fillOpacityPercentOverride;
		outlineThicknessOverride = source.outlineThicknessOverride;
		iconScaleOverride = source.iconScaleOverride;
		showDistanceOverride = source.showDistanceOverride;
		renderThroughWallsOverride = source.renderThroughWallsOverride;
		labelFadeStartBlocksOverride = source.labelFadeStartBlocksOverride;
		labelFadeEndBlocksOverride = source.labelFadeEndBlocksOverride;
		groupCollapseDistanceOverride = source.groupCollapseDistanceOverride;
		autoSupplyDrop = source.autoSupplyDrop;
		autoPickWaypoint = source.autoPickWaypoint;
		deathWaypoint = source.deathWaypoint;
		deleteOnArrival = source.deleteOnArrival;
		sourcePresetId = source.sourcePresetId;
		labelComposition = LabelCompositions.deepCopy(source.labelComposition);
		labelGlobals = LabelGlobals.copy(source.labelGlobals);
		pendingBlockIconResolution = source.pendingBlockIconResolution;
		dynamicY = source.dynamicY;
		dynamicYOffset = source.dynamicYOffset;
		blockModelShape = BlockModelShape.copy(source.blockModelShape);
		folderNavigationKeybind = source.folderNavigationKeybind;
	}

	public String getId() {
		return id;
	}

	public BlockPos getPosition() {
		return position;
	}

	public String getName() {
		return name;
	}

	public int getColor() {
		return color;
	}

	public float getHueDeg() {
		return hueDeg;
	}

	public float getSaturation() {
		return saturation;
	}

	public float getValue() {
		return value;
	}

	public String getIconId() {
		return iconId;
	}

	public DisplayMode getDisplayMode() {
		return displayMode != null ? displayMode : DisplayMode.BOTH;
	}

	public LabelType getLabelType() {
		return labelType != null ? labelType : LabelType.NONE;
	}

	public IconLabelMode getIconLabelMode() {
		return iconLabelMode != null ? iconLabelMode : IconLabelMode.BLOCK;
	}

	public boolean isHidden() {
		return hidden;
	}

	public boolean isLocked() {
		return locked;
	}

	public Type getType() {
		return type;
	}

	public void setName(String name) {
		this.name = name;
		invalidateNameCaches();
	}

	public void setPosition(BlockPos position) {
		this.position = position;
		invalidatePositionCaches();
	}

	public void setColor(int color) {
		this.color = color & 0xFFFFFF;
		float[] hsv = ColorUtil.rgbToHsv(this.color);
		this.hueDeg = hsv[0];
		this.saturation = hsv[1];
		this.value = hsv[2];
	}

	public void setColorHsv(float hueDeg, float saturation, float value) {
		this.hueDeg = hueDeg;
		this.saturation = saturation;
		this.value = value;
		this.color = ColorUtil.hsvToRgb(hueDeg, saturation, value) & 0xFFFFFF;
	}

	public void setIconId(String iconId) {
		this.iconId = iconId;
	}

	public void setDisplayMode(DisplayMode displayMode) {
		this.displayMode = displayMode != null ? displayMode : DisplayMode.BOTH;
	}

	public void setLabelType(LabelType labelType) {
		this.labelType = labelType != null ? labelType : LabelType.NONE;
	}

	public void setIconLabelMode(IconLabelMode iconLabelMode) {
		this.iconLabelMode = iconLabelMode != null ? iconLabelMode : IconLabelMode.BLOCK;
	}

	public void setHidden(boolean hidden) {
		this.hidden = hidden;
	}

	public void setLocked(boolean locked) {
		this.locked = locked;
	}

	public boolean hasOutlineOpacityPercentOverride() {
		return outlineOpacityPercentOverride >= 0;
	}

	public int getOutlineOpacityPercentOverride() {
		return outlineOpacityPercentOverride;
	}

	public void setOutlineOpacityPercentOverride(int outlineOpacityPercentOverride) {
		this.outlineOpacityPercentOverride = outlineOpacityPercentOverride;
	}

	public void clearOutlineOpacityPercentOverride() {
		this.outlineOpacityPercentOverride = -1;
	}

	public boolean hasFillOpacityPercentOverride() {
		return fillOpacityPercentOverride >= 0;
	}

	public int getFillOpacityPercentOverride() {
		return fillOpacityPercentOverride;
	}

	public void setFillOpacityPercentOverride(int fillOpacityPercentOverride) {
		this.fillOpacityPercentOverride = fillOpacityPercentOverride;
	}

	public void clearFillOpacityPercentOverride() {
		this.fillOpacityPercentOverride = -1;
	}

	public boolean hasOutlineThicknessOverride() {
		return !Float.isNaN(outlineThicknessOverride);
	}

	public float getOutlineThicknessOverride() {
		return outlineThicknessOverride;
	}

	public void setOutlineThicknessOverride(float outlineThicknessOverride) {
		this.outlineThicknessOverride = outlineThicknessOverride;
	}

	public void clearOutlineThicknessOverride() {
		this.outlineThicknessOverride = Float.NaN;
	}

	public boolean hasIconScaleOverride() {
		return !Float.isNaN(iconScaleOverride);
	}

	public float getIconScaleOverride() {
		return iconScaleOverride;
	}

	public void setIconScaleOverride(float iconScaleOverride) {
		this.iconScaleOverride = iconScaleOverride;
	}

	public void clearIconScaleOverride() {
		this.iconScaleOverride = Float.NaN;
	}

	public boolean hasShowDistanceOverride() {
		return showDistanceOverride != null;
	}

	public Boolean getShowDistanceOverride() {
		return showDistanceOverride;
	}

	public void setShowDistanceOverride(Boolean showDistanceOverride) {
		this.showDistanceOverride = showDistanceOverride;
	}

	public void clearShowDistanceOverride() {
		this.showDistanceOverride = null;
	}

	public boolean hasRenderThroughWallsOverride() {
		return renderThroughWallsOverride != null;
	}

	public Boolean getRenderThroughWallsOverride() {
		return renderThroughWallsOverride;
	}

	public void setRenderThroughWallsOverride(Boolean renderThroughWallsOverride) {
		this.renderThroughWallsOverride = renderThroughWallsOverride;
	}

	public void clearRenderThroughWallsOverride() {
		this.renderThroughWallsOverride = null;
	}

	public boolean hasLabelFadeRangeOverride() {
		return !Float.isNaN(labelFadeStartBlocksOverride) && !Float.isNaN(labelFadeEndBlocksOverride);
	}

	public float getLabelFadeStartBlocksOverride() {
		return labelFadeStartBlocksOverride;
	}

	public float getLabelFadeEndBlocksOverride() {
		return labelFadeEndBlocksOverride;
	}

	public void setLabelFadeRangeOverride(float startBlocks, float endBlocks) {
		this.labelFadeStartBlocksOverride = startBlocks;
		this.labelFadeEndBlocksOverride = endBlocks;
	}

	public void clearLabelFadeRangeOverride() {
		this.labelFadeStartBlocksOverride = Float.NaN;
		this.labelFadeEndBlocksOverride = Float.NaN;
	}

	public boolean hasGroupCollapseDistanceOverride() {
		return !Float.isNaN(groupCollapseDistanceOverride);
	}

	public float getGroupCollapseDistanceOverride() {
		return groupCollapseDistanceOverride;
	}

	public void setGroupCollapseDistanceOverride(float groupCollapseDistanceOverride) {
		this.groupCollapseDistanceOverride = groupCollapseDistanceOverride;
	}

	public void clearGroupCollapseDistanceOverride() {
		this.groupCollapseDistanceOverride = Float.NaN;
	}

	public boolean isAutoSupplyDrop() {
		return autoSupplyDrop;
	}

	public void setAutoSupplyDrop(boolean autoSupplyDrop) {
		this.autoSupplyDrop = autoSupplyDrop;
	}

	public boolean isAutoPickWaypoint() {
		return autoPickWaypoint;
	}

	public void setAutoPickWaypoint(boolean autoPickWaypoint) {
		this.autoPickWaypoint = autoPickWaypoint;
	}

	public boolean isDeathWaypoint() {
		return deathWaypoint;
	}

	public void setDeathWaypoint(boolean deathWaypoint) {
		this.deathWaypoint = deathWaypoint;
	}

	public boolean hasDeleteOnArrivalOverride() {
		return deleteOnArrival != null;
	}

	public Boolean getDeleteOnArrivalOverride() {
		return deleteOnArrival;
	}

	public void setDeleteOnArrivalOverride(Boolean deleteOnArrival) {
		this.deleteOnArrival = deleteOnArrival;
	}

	public void clearDeleteOnArrivalOverride() {
		this.deleteOnArrival = null;
	}

	public boolean isDeleteOnArrival() {
		if (!deathWaypoint) {
			return Boolean.TRUE.equals(deleteOnArrival);
		}
		return deleteOnArrival == null || deleteOnArrival;
	}

	public String getSourcePresetId() {
		return sourcePresetId;
	}

	public void setSourcePresetId(String sourcePresetId) {
		this.sourcePresetId = (sourcePresetId == null || sourcePresetId.isBlank()) ? null : sourcePresetId;
	}

	public boolean hasSourcePresetId() {
		return sourcePresetId != null && !sourcePresetId.isBlank();
	}

	public void clearSourcePresetId() {
		this.sourcePresetId = null;
	}

	public LabelComposition getLabelComposition() {
		return labelComposition;
	}

	public void setLabelComposition(LabelComposition labelComposition) {
		this.labelComposition = labelComposition;
	}

	public boolean hasLabelComposition() {
		return labelComposition != null;
	}

	public void clearLabelComposition() {
		this.labelComposition = null;
	}

	public LabelGlobals getLabelGlobals() {
		return labelGlobals;
	}

	public void setLabelGlobals(LabelGlobals labelGlobals) {
		this.labelGlobals = labelGlobals;
	}

	public boolean hasLabelGlobals() {
		return labelGlobals != null;
	}

	public void clearLabelGlobals() {
		this.labelGlobals = null;
	}

	public boolean hasPendingBlockIconResolution() {
		return pendingBlockIconResolution;
	}

	public void setPendingBlockIconResolution(boolean pendingBlockIconResolution) {
		this.pendingBlockIconResolution = pendingBlockIconResolution;
	}

	public void clearPendingBlockIconResolution() {
		this.pendingBlockIconResolution = false;
	}

	public boolean isDynamicY() {
		return dynamicY;
	}

	public void setDynamicY(boolean dynamicY) {
		if (this.dynamicY != dynamicY) {
			this.dynamicY = dynamicY;
			invalidatePositionCaches();
		}
	}

	public double getDynamicYOffset() {
		return dynamicYOffset;
	}

	public void setDynamicYOffset(double dynamicYOffset) {
		double normalized = Double.isFinite(dynamicYOffset) ? dynamicYOffset : 0.0;
		if (Double.compare(this.dynamicYOffset, normalized) != 0) {
			this.dynamicYOffset = normalized;
			invalidatePositionCaches();
		}
	}

	public BlockModelShape getBlockModelShape() {
		return blockModelShape;
	}

	public void setBlockModelShape(BlockModelShape blockModelShape) {
		this.blockModelShape = BlockModelShape.copy(blockModelShape);
	}

	public void clearBlockModelShape() {
		this.blockModelShape = null;
	}

	public String getFolderNavigationKeybind() {
		return folderNavigationKeybind;
	}

	public boolean hasFolderNavigationKeybind() {
		return folderNavigationKeybind != null && !folderNavigationKeybind.isBlank();
	}

	public void setFolderNavigationKeybind(String folderNavigationKeybind) {
		this.folderNavigationKeybind = (folderNavigationKeybind == null || folderNavigationKeybind.isBlank())
			? null
			: folderNavigationKeybind.trim();
	}

	public void clearFolderNavigationKeybind() {
		this.folderNavigationKeybind = null;
	}

	public String getDynamicYLabel() {
		return formatDynamicYLabel(dynamicYOffset);
	}

	public int getX() {
		return position.getX();
	}

	public int getY() {
		return position.getY();
	}

	public int getZ() {
		return position.getZ();
	}

	public String getBoxTextOrPositionLabel() {
		ensureNameCaches();
		String box = cachedBoxText;
		if (box != null && !box.isEmpty()) {
			return box;
		}
		return getPositionLabel();
	}

	public String getFirstLetterOrW() {
		ensureNameCaches();
		String letter = cachedFirstLetter;
		return (letter == null || letter.isEmpty()) ? "W" : letter;
	}

	public String getPositionLabel() {
		ensurePositionCache();
		return cachedPosLabel != null ? cachedPosLabel : "0 0 0";
	}

	public String getDistanceLabel(int distanceBlocks) {
		int d = Math.max(0, distanceBlocks);
		if (cachedDistanceLabel != null && cachedDistanceBlocks == d) {
			return cachedDistanceLabel;
		}
		cachedDistanceBlocks = d;
		cachedDistanceLabel = formatDistanceCompact(d);
		return cachedDistanceLabel;
	}

	private void ensureNameCaches() {
		String n = this.name;
		if (n == null) {
			n = "";
		}
		if (n.equals(cachedName) && cachedTrimmedName != null && cachedBoxText != null && cachedFirstLetter != null) {
			return;
		}
		cachedName = n;

		String trimmed = n.trim();
		cachedTrimmedName = trimmed;
		cachedFirstLetter = firstLetterOrW(trimmed);
		cachedBoxText = trimmed;
	}

	private void ensurePositionCache() {
		BlockPos p = this.position;
		int x = p != null ? p.getX() : 0;
		int y = p != null ? p.getY() : 0;
		int z = p != null ? p.getZ() : 0;
		boolean dynY = this.dynamicY;
		double dynYOffset = this.dynamicYOffset;
		if (x == cachedPosX && y == cachedPosY && z == cachedPosZ && dynY == cachedDynamicY && Double.compare(dynYOffset, cachedDynamicYOffset) == 0 && cachedPosLabel != null) {
			return;
		}
		cachedPosX = x;
		cachedPosY = y;
		cachedPosZ = z;
		cachedDynamicY = dynY;
		cachedDynamicYOffset = dynYOffset;
		cachedPosLabel = x + " " + (dynY ? formatDynamicYLabel(dynYOffset) : Integer.toString(y)) + " " + z;
	}

	private void invalidateNameCaches() {
		cachedName = null;
		cachedTrimmedName = null;
		cachedBoxText = null;
		cachedFirstLetter = null;
	}

	private void invalidatePositionCaches() {
		cachedPosX = Integer.MIN_VALUE;
		cachedPosY = Integer.MIN_VALUE;
		cachedPosZ = Integer.MIN_VALUE;
		cachedDynamicYOffset = Double.NaN;
		cachedPosLabel = null;
	}

	private static String formatDynamicYLabel(double offset) {
		if (!Double.isFinite(offset) || Math.abs(offset) < 0.0000001) {
			return "~";
		}
		if (Math.rint(offset) == offset && offset >= Integer.MIN_VALUE && offset <= Integer.MAX_VALUE) {
			return "~" + Long.toString(Math.round(offset));
		}
		String text = Double.toString(offset);
		if (text.endsWith(".0")) {
			text = text.substring(0, text.length() - 2);
		}
		return "~" + text;
	}

	private static String firstLetterOrW(String trimmed) {
		if (trimmed == null || trimmed.isEmpty()) {
			return "W";
		}
		int cp = trimmed.codePointAt(0);
		return new String(Character.toChars(cp));
	}

	private static String formatDistanceCompact(int blocks) {
		int m = Math.max(0, blocks);
		if (m < 1000) {
			return DIST_0_TO_999[m];
		}
		if (m < 10_000) {
			int tenths = (m + 50) / 100;
			if (tenths >= 100) {
				return DIST_10K;
			}
			return DIST_K_TENTHS[Math.max(0, tenths - 10)];
		}
		if (m < 1_000_000) {
			int k = (m + 500) / 1000;
			if (k >= 1000) {
				return DIST_1_0M;
			}
			return DIST_K_WHOLE[Math.max(0, k - 10)];
		}
		if (m < 10_000_000) {
			int tenths = (m + 50_000) / 100_000;
			if (tenths >= 100) {
				return DIST_10M;
			}
			return DIST_M_TENTHS[Math.max(0, tenths - 10)];
		}
		int mm = (m + 500_000) / 1_000_000;
		return "[" + mm + "M]";
	}
}
