package com.wwaypoints.client.screen;

import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.WaypointIcons;
import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.label.preset.LabelPreset;
import com.wwaypoints.WaypointsClient;
import net.minecraft.ChatFormatting;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

final class WaypointListRules {
	/**
	 * Character limit for the waypoint Name field. Vanilla EditBox defaults to 32, which silently
	 * truncated longer names and refused every typed character once a name reached 32 characters.
	 */
	static final int NAME_FIELD_MAX_LENGTH = 256;

	private WaypointListRules() {
	}

	/** Returns a Name field limit that can hold {@code value} without truncating it. */
	static int nameFieldMaxLength(String value) {
		return Math.max(NAME_FIELD_MAX_LENGTH, value != null ? value.length() : 0);
	}

	static String normalizeSearchText(String input) {
		if (input == null || input.isBlank()) {
			return "";
		}
		StringBuilder sb = new StringBuilder(input.length());
		for (int i = 0; i < input.length(); i++) {
			char c = input.charAt(i);
			if (Character.isLetterOrDigit(c)) {
				sb.append(Character.toLowerCase(c));
			}
		}
		return sb.toString();
	}

	static String currentSearchQuery(String value) {
		return value == null ? "" : value.trim();
	}

	static boolean searchActive(String value) {
		return !currentSearchQuery(value).isEmpty();
	}

	static boolean isCustomSortOrder(ModConfig cfg) {
		ModConfig.WaypointMenuSortOrder order = cfg != null ? cfg.waypointMenuSortOrder : null;
		return order == null || order == ModConfig.WaypointMenuSortOrder.CUSTOM;
	}

	static ModConfig.WaypointMenuSortOrder currentSortOrder(ModConfig cfg) {
		return cfg != null && cfg.waypointMenuSortOrder != null
			? cfg.waypointMenuSortOrder
			: ModConfig.WaypointMenuSortOrder.PROXIMITY;
	}

	static boolean shouldRefreshAfterNameEdit(ModConfig.WaypointMenuSortOrder sortOrder, String searchValue) {
		return sortOrder == ModConfig.WaypointMenuSortOrder.ALPHABETICAL || (searchValue != null && !searchValue.isBlank());
	}

	static boolean textMatchesSearchQuery(String text, String queryLower, String queryNormalized) {
		if (text == null || text.isBlank()) {
			return false;
		}
		String lower = text.toLowerCase(Locale.ROOT);
		if (lower.contains(queryLower)) {
			return true;
		}
		if (!queryNormalized.isEmpty()) {
			String normalized = normalizeSearchText(lower);
			return !normalized.isEmpty() && normalized.contains(queryNormalized);
		}
		return false;
	}

	static boolean waypointMatchesSearchQuery(Waypoint waypoint, String queryLower, String queryNormalized, String formattedLabel) {
		if (waypoint == null) {
			return false;
		}
		if (textMatchesSearchQuery(waypoint.getName(), queryLower, queryNormalized)) {
			return true;
		}
		if (textMatchesSearchQuery(formattedLabel, queryLower, queryNormalized)) {
			return true;
		}
		// Provide a stable coordinate search key even when labels differ by punctuation/spacing.
		if (waypoint.getType() == Waypoint.Type.NORMAL || waypoint.getType() == Waypoint.Type.CLUMP) {
			String coordText = waypoint.getX() + "," + (waypoint.isDynamicY() ? waypoint.getDynamicYLabel() : Integer.toString(waypoint.getY())) + "," + waypoint.getZ();
			return textMatchesSearchQuery(coordText, queryLower, queryNormalized);
		}
		return false;
	}

	static int compareNaturalText(String a, String b) {
		if (a == null) {
			a = "";
		}
		if (b == null) {
			b = "";
		}
		int aLen = a.length();
		int bLen = b.length();
		int i = 0;
		int j = 0;
		while (i < aLen && j < bLen) {
			char ca = a.charAt(i);
			char cb = b.charAt(j);
			boolean da = Character.isDigit(ca);
			boolean db = Character.isDigit(cb);
			if (da && db) {
				int startA = i;
				int startB = j;
				while (i < aLen && Character.isDigit(a.charAt(i))) {
					i++;
				}
				while (j < bLen && Character.isDigit(b.charAt(j))) {
					j++;
				}
				int zeroA = startA;
				while (zeroA < i && a.charAt(zeroA) == '0') {
					zeroA++;
				}
				int zeroB = startB;
				while (zeroB < j && b.charAt(zeroB) == '0') {
					zeroB++;
				}
				int lenA = i - zeroA;
				int lenB = j - zeroB;
				if (lenA != lenB) {
					return lenA - lenB;
				}
				if (lenA == 0) {
					int zeroCmp = (i - startA) - (j - startB);
					if (zeroCmp != 0) {
						return zeroCmp;
					}
				} else {
					for (int k = 0; k < lenA; k++) {
						char na = a.charAt(zeroA + k);
						char nb = b.charAt(zeroB + k);
						if (na != nb) {
							return na - nb;
						}
					}
					int zeroCmp = (i - startA) - (j - startB);
					if (zeroCmp != 0) {
						return zeroCmp;
					}
				}
				continue;
			}
			int la = Character.toLowerCase(ca);
			int lb = Character.toLowerCase(cb);
			if (la != lb) {
				return la - lb;
			}
			i++;
			j++;
		}
		return (aLen - i) - (bLen - j);
	}

	static Comparator<Waypoint> alphabeticalComparator() {
		return (a, b) -> {
			String nameA = a != null ? a.getName() : "";
			String nameB = b != null ? b.getName() : "";
			nameA = nameA != null ? nameA.trim() : "";
			nameB = nameB != null ? nameB.trim() : "";
			boolean emptyA = nameA.isEmpty();
			boolean emptyB = nameB.isEmpty();
			if (emptyA != emptyB) {
				return emptyA ? -1 : 1;
			}
			int cmp = compareNaturalText(nameA, nameB);
			if (cmp != 0) {
				return cmp;
			}
			String idA = a != null ? a.getId() : "";
			String idB = b != null ? b.getId() : "";
			return idA.compareTo(idB);
		};
	}

	static List<Waypoint> sortAlphabeticalItems(List<Waypoint> items) {
		if (items == null || items.size() < 2) {
			return items;
		}
		List<Waypoint> sorted = new ArrayList<>(items);
		sorted.sort(alphabeticalComparator());
		return sorted;
	}

	static String presetName(LabelPreset preset) {
		return preset != null && preset.name != null && !preset.name.isBlank() ? preset.name : "Preset";
	}

	static String rememberedBlockIconId(Waypoint waypoint) {
		if (waypoint == null) {
			return null;
		}
		String iconId = waypoint.getIconId();
		return !WaypointIcons.isDefaultBlockIcon(iconId) ? iconId : null;
	}

	static String initialFor(Waypoint waypoint) {
		String name = waypoint != null ? waypoint.getName() : null;
		if (name == null || name.isBlank()) {
			return "W";
		}
		String trimmed = name.trim();
		return trimmed.isEmpty() ? "W" : trimmed.substring(0, 1).toUpperCase(Locale.ROOT);
	}

	static Waypoint.DisplayMode normalizeDisplayMode(Waypoint.DisplayMode mode) {
		return mode != null ? mode : Waypoint.DisplayMode.BOTH;
	}

	static Waypoint.LabelType normalizeLabelType(Waypoint.LabelType type) {
		return (type != null && type != Waypoint.LabelType.NONE) ? type : Waypoint.LabelType.INITIAL;
	}

	static Waypoint.DisplayMode displayModeFromBooleans(boolean labelEnabled, boolean blockEnabled) {
		if (labelEnabled && blockEnabled) {
			return Waypoint.DisplayMode.BOTH;
		}
		if (labelEnabled) {
			return Waypoint.DisplayMode.LABEL_ONLY;
		}
		if (blockEnabled) {
			return Waypoint.DisplayMode.BLOCK_ONLY;
		}
		return Waypoint.DisplayMode.HIDDEN;
	}

	static boolean isHiddenInList(Waypoint waypoint) {
		return WaypointsClient.waypointManager.isHiddenIncludingGroup(
			waypoint,
			WaypointsClient.getWaypointMenuNavigationForCurrentContext()
		);
	}

	static int brightenColor(int argb, float amount) {
		amount = Mth.clamp(amount, 0.0f, 1.0f);
		int r = (argb >> 16) & 0xFF;
		int g = (argb >> 8) & 0xFF;
		int b = argb & 0xFF;
		r = Math.min(255, Math.round(r + (255 - r) * amount));
		g = Math.min(255, Math.round(g + (255 - g) * amount));
		b = Math.min(255, Math.round(b + (255 - b) * amount));
		return (argb & 0xFF000000) | (r << 16) | (g << 8) | b;
	}

	static boolean isDefaultIconId(String iconId) {
		return WaypointIcons.isDefaultBlockIcon(iconId);
	}

	static Component onOffLabel(String label, boolean enabled) {
		return Component.literal(label + ": ")
			.append(Component.literal(enabled ? "ON" : "OFF").withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.RED));
	}

	static boolean isMouseOverRect(double mouseX, double mouseY, int x, int y, int w, int h) {
		return w > 0 && h > 0 && mouseX >= x && mouseX <= (x + w) && mouseY >= y && mouseY <= (y + h);
	}

	static boolean isDragStartAllowed(double mouseX, int listLeft, int listWidth) {
		int rightLimit = listLeft + listWidth - 28;
		return mouseX <= rightLimit;
	}

	static boolean shouldArmListDrag(boolean selectionStartsDrag, boolean doubleClick,
		boolean overFoldControl, boolean dragStartAllowed) {
		return selectionStartsDrag && !doubleClick && !overFoldControl && dragStartAllowed;
	}

	static boolean shouldStartBlankListMarquee(boolean pending, int startX, int startY, double mouseX, double mouseY) {
		if (!pending) {
			return false;
		}
		int distance = Math.abs((int)mouseX - startX) + Math.abs((int)mouseY - startY);
		return distance > 3;
	}

	static boolean isBlankListClickRelease(boolean pending, int mouseButton) {
		return pending && mouseButton == 0;
	}

	static boolean shouldMoveUntargetedDropToRoot(boolean containerScope, boolean emptyListSpace, boolean mouseOverList) {
		return containerScope && (emptyListSpace || !mouseOverList);
	}

	static boolean isDragOutOfContainer(double mouseX, int listLeft, int listInnerPadding, int indent, boolean inContainer) {
		if (!inContainer) {
			return false;
		}
		if (indent <= 0) {
			return false;
		}
		int boundaryIndent = Math.max(0, indent - 1);
		int boundaryX = listLeft + listInnerPadding + boundaryIndent * 14 + 4;
		return mouseX < boundaryX;
	}

	static boolean canTeleportWithCurrentPlayer(LocalPlayer player) {
		if (player == null) {
			return false;
		}
		//? if >=1.21.11 {
		net.minecraft.server.permissions.PermissionSet perms = player.permissions();
		boolean hasOp = player.canUseGameMasterBlocks()
			|| (perms != null && perms.hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER));
		//?} else {
		/*boolean hasOp = player.canUseGameMasterBlocks() || player.hasPermissions(2);
		*///?}
		return hasOp && (player.isCreative() || player.isSpectator());
	}

	static Waypoint getTeleportContextTarget(List<Waypoint> selection) {
		if (selection == null || selection.isEmpty()) {
			return null;
		}
		if (selection.size() > 1) {
			return null;
		}
		Waypoint only = selection.get(0);
		return isTeleportableInList(only) ? only : null;
	}

	static boolean isTeleportableInList(Waypoint waypoint) {
		if (waypoint == null) {
			return false;
		}
		return waypoint.getType() == Waypoint.Type.NORMAL || waypoint.getType() == Waypoint.Type.CLUMP;
	}

	static boolean isHideableInList(Waypoint waypoint) {
		if (waypoint == null) {
			return false;
		}
		return waypoint.getType() == Waypoint.Type.NORMAL
			|| waypoint.getType() == Waypoint.Type.CLUMP
			|| waypoint.getType() == Waypoint.Type.GROUP
			|| waypoint.getType() == Waypoint.Type.FOLDER;
	}

	static String stripTrailingCountSuffix(String name) {
		if (name == null) {
			return "";
		}
		String n = name.trim();
		if (!n.endsWith(")")) {
			return n;
		}
		int open = n.lastIndexOf('(');
		if (open < 0) {
			return n;
		}
		String inner = n.substring(open + 1, n.length() - 1).trim();
		if (inner.isEmpty()) {
			return n;
		}
		for (int i = 0; i < inner.length(); i++) {
			if (!Character.isDigit(inner.charAt(i))) {
				return n;
			}
		}
		String before = n.substring(0, open).trim();
		return before.isEmpty() ? n : before;
	}
}
