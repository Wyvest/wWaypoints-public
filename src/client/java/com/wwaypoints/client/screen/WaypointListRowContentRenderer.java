package com.wwaypoints.client.screen;

import com.wwaypoints.client.ModConfig;
import com.wwaypoints.client.Waypoint;
import com.wwaypoints.client.label.compose.IconElement;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.Identifier;

final class WaypointListRowContentRenderer {
	private WaypointListRowContentRenderer() {
	}

	static void render(
		GuiGraphics guiGraphics,
		Font font,
		ListEntry entry,
		int rowLeft,
		int rowRight,
		int drawY,
		int listRowHeight,
		int listInnerPadding,
		int bg,
		float entryAnim,
		boolean filterActive,
		Set<String> foldedFolderIds,
		Set<String> closingFolderIds,
		Set<String> foldedGroupIds,
		Set<String> closingGroupIds,
		boolean showDropIntoRow,
		boolean isDropTarget,
		boolean showDropIntoIntentOnly,
		int folderIconTextGap,
		BiFunction<String, Boolean, Identifier> folderIconTexture,
		Function<Waypoint, IconElement.Source> rowIconSource,
		Function<Waypoint, String> rowBlockIconId,
		Function<Waypoint, String> rowCustomIconFile,
		ModConfig cfg,
		Identifier lockIconTexture,
		String hoverDistance
	) {
		int indentPixels = entry.indent * 14;
		int textX = rowLeft + listInnerPadding + indentPixels;
		textX = WaypointListContainerPrefixRenderer.renderPrefix(
			guiGraphics,
			font,
			entry,
			textX,
			drawY,
			listRowHeight,
			filterActive,
			foldedFolderIds,
			closingFolderIds,
			foldedGroupIds,
			closingGroupIds,
			showDropIntoRow,
			isDropTarget,
			entryAnim,
			folderIconTextGap,
			folderIconTexture
		);

		Waypoint waypoint = entry.waypoint;
		IconElement.Source iconSource = rowIconSource.apply(waypoint);
		textX = WaypointListRowIconRenderer.renderPrefix(
			guiGraphics,
			font,
			waypoint,
			iconSource,
			() -> rowBlockIconId.apply(waypoint),
			() -> rowCustomIconFile.apply(waypoint),
			textX,
			drawY,
			listRowHeight,
			bg,
			entryAnim,
			cfg != null && cfg.initialAlwaysCapitalize
		);

		WaypointListRowTextRenderer.renderLabelAndMarkers(
			guiGraphics,
			font,
			waypoint,
			textX,
			rowRight,
			drawY,
			entryAnim,
			listRowHeight,
			showDropIntoRow,
			isDropTarget,
			showDropIntoIntentOnly,
			lockIconTexture,
			hoverDistance
		);
	}
}







