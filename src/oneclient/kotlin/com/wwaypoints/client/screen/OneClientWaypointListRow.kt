package com.wwaypoints.client.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wwaypoints.WaypointsClient
import com.wwaypoints.client.Waypoint
import com.wwaypoints.client.WaypointIcons
import com.wwaypoints.client.label.CustomIcons
import com.wwaypoints.client.label.compose.IconElement
import net.minecraft.resources.Identifier
import org.polyfrost.compose.minecraft.mc.McItemIcon
import org.polyfrost.compose.minecraft.mc.McSprite
import org.polyfrost.compose.minecraft.mc.McSpriteKind
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.ItemSelectionStyle
import org.polyfrost.design.ui.components.SectionChevron
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.itemSelection
import org.polyfrost.design.ui.theme.PolyTheme
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

// One row of the OneClient waypoint list, laid out in classic units so hit tests match the classic list.

/** Converts classic layout units to dp for the current list scale. */
@Composable
internal fun OneClientWaypointListBackend.dp(units: Number): Dp = with(LocalDensity.current) { px(units).toDp() }

/** Waypoint colour as an opaque Compose colour; waypoint colours are content, not theme. */
internal fun waypointColor(rgb: Int, alpha: Float = 1f): Color =
    Color(0xFF000000.toInt() or (rgb and 0xFFFFFF)).copy(alpha = alpha.coerceIn(0f, 1f))

internal fun listArgb(rgb: Int, alpha: Float = 1f): Int =
    ((255 * alpha.coerceIn(0f, 1f)).toInt() shl 24) or (rgb and 0xFFFFFF)

@Composable
internal fun WaypointListRowView(
    backend: OneClientWaypointListBackend,
    entry: ListEntry,
    state: WaypointListRowRenderState.State,
    feedback: WaypointListDropFeedbackModel.RenderState,
    entryAnim: Float,
    hoverDistance: String,
    now: Long,
    @Suppress("UNUSED_PARAMETER") revision: Int,
) {
    backend.observe()
    val screen = backend.screen
    val theme = PolyTheme.current
    val waypoint = entry.waypoint
    val rowHeight = backend.dp(screen.listRowHeight)
    val shape = theme.shapes.small
    val isDropTarget = state.dropTarget()
    val shakeX = backend.dp(state.rowLeft() - screen.listLeft)
    if (state.dragging()) {
        // The classic list leaves a faint placeholder where a dragged row was.
        Box(
            Modifier.fillMaxWidth().height(rowHeight).padding(horizontal = backend.dp(4), vertical = backend.dp(2))
                .alpha(entryAnim).background(theme.textColor.copy(alpha = 0.05f), shape),
        )
        return
    }
    val deleteState = WaypointListDeleteActions.rowAnimationState(screen.pendingDeleteCommitAtMs, screen.deleteAnimStartAtMs, waypoint, now)
    val background = rowBackground(state, feedback, isDropTarget)
    val border = rowBorder(state, feedback, isDropTarget)
    Box(
        Modifier.offset(x = shakeX).fillMaxWidth().height(rowHeight)
            .graphicsLayer {
                alpha = entryAnim
                if (deleteState.deleting()) {
                    scaleX = deleteState.scale()
                    scaleY = deleteState.scale()
                }
            }
            .itemSelection(state.selected(), ItemSelectionStyle.Tint, shape, hovered = state.hovered())
            .then(if (background != Color.Unspecified) Modifier.background(background, shape) else Modifier)
            .then(if (border != Color.Unspecified) Modifier.border(1.dp, border, shape) else Modifier),
    ) {
        RowFlashes(backend, state, now, shape)
        val stripe = if (state.multi() && !state.selected()) PolyTheme.accent else waypointColor(waypoint.color)
        Box(
            Modifier.offset(x = backend.dp(2 + entry.indent * 14), y = backend.dp(4))
                .size(backend.dp(2), backend.dp(screen.listRowHeight - 8)).background(stripe),
        )
        RowContent(backend, entry, entryAnim, hoverDistance, feedback, isDropTarget)
        if (deleteState.deleting() && deleteState.overlayArgb() != 0) {
            val overlayAlpha = ((deleteState.overlayArgb() ushr 24) and 0xFF) / 255f
            Box(Modifier.fillMaxSize().background(theme.pageSurface.copy(alpha = overlayAlpha), shape))
        }
    }
}

@Composable
private fun rowBackground(state: WaypointListRowRenderState.State, feedback: WaypointListDropFeedbackModel.RenderState, isDropTarget: Boolean): Color {
    val theme = PolyTheme.current
    return when {
        feedback.showPreciseInvalid() && isDropTarget -> theme.error.copy(alpha = 0.12f)
        feedback.showPreciseMoveInto() && isDropTarget -> theme.success.copy(alpha = 0.12f)
        state.invalidRow() && isDropTarget -> theme.error.copy(alpha = 0.35f)
        state.dropIntoRow() && isDropTarget -> theme.success.copy(alpha = if (feedback.showDropIntoIntentOnly()) 0.12f else 0.2f)
        state.selected() -> Color.Unspecified
        state.inMarquee() -> PolyTheme.accent.copy(alpha = 0.2f)
        state.hovered() -> theme.textColor.copy(alpha = theme.hoverOverlayAlpha)
        state.multi() -> PolyTheme.accent.copy(alpha = 0.16f)
        else -> Color.Unspecified
    }
}

@Composable
private fun rowBorder(state: WaypointListRowRenderState.State, feedback: WaypointListDropFeedbackModel.RenderState, isDropTarget: Boolean): Color {
    val theme = PolyTheme.current
    return when {
        state.multi() -> PolyTheme.accent
        feedback.showPreciseInvalid() && isDropTarget -> theme.error.copy(alpha = 0.6f)
        feedback.showPreciseMoveInto() && isDropTarget -> theme.success.copy(alpha = 0.6f)
        state.dropIntoRow() && isDropTarget && !feedback.showDropIntoIntentOnly() -> theme.success.copy(alpha = 0.55f)
        state.dropRejected() -> theme.borderColor
        else -> Color.Unspecified
    }
}

/** Short success, rejection and dimension-copy flashes the classic list draws after drops. */
@Composable
private fun RowFlashes(backend: OneClientWaypointListBackend, state: WaypointListRowRenderState.State, now: Long, shape: androidx.compose.ui.graphics.Shape) {
    backend.observe()
    val screen = backend.screen
    if (state.dropSuccess()) {
        val t = (now - screen.lastDropSuccessAtMs) / 260f
        Box(Modifier.fillMaxSize().background(PolyTheme.accent.copy(alpha = 0.3f * max(0f, 1f - t)), shape))
    }
    if (state.dimConvertHighlight()) {
        val t = (now - screen.lastDimConvertHighlightAtMs) / 2000f
        Box(Modifier.fillMaxSize().background(PolyTheme.current.success.copy(alpha = 0.32f * max(0f, 1f - t)), shape))
    }
}

@Composable
private fun RowContent(
    backend: OneClientWaypointListBackend,
    entry: ListEntry,
    entryAnim: Float,
    hoverDistance: String,
    feedback: WaypointListDropFeedbackModel.RenderState,
    isDropTarget: Boolean,
) {
    backend.observe()
    val screen = backend.screen
    val theme = PolyTheme.current
    val waypoint = entry.waypoint
    val hidden = WaypointListRules.isHiddenInList(waypoint)
    val textColor = if (hidden) theme.mutedText else theme.textColor
    Row(
        Modifier.fillMaxSize().padding(start = backend.dp(screen.listInnerPadding + entry.indent * 14), end = backend.dp(8)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ContainerPrefix(backend, entry, feedback.showDropInto() && isDropTarget)
        RowIcon(backend, waypoint, backend.dp(16), entryAnim)
        Text(
            WaypointListFormat.waypointLabel(waypoint, WaypointsClient.waypointManager),
            Modifier.weight(1f),
            color = textColor,
            style = PolyTheme.typography.body.copy(textDecoration = if (hidden) TextDecoration.LineThrough else null),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false,
            legacyFormatting = false,
        )
        if (hoverDistance.isNotEmpty()) {
            Text(hoverDistance, Modifier.padding(start = backend.dp(6)), color = textColor, style = PolyTheme.typography.body, maxLines = 1, legacyFormatting = false)
        }
        if (feedback.showDropInto() && isDropTarget && !feedback.showDropIntoIntentOnly()) {
            Icon("right-arrow", "Move into", Modifier.padding(start = backend.dp(4)).size(backend.dp(10)), tint = theme.success)
        }
        RowMarker(backend, waypoint)
    }
}

/**
 * Content of the single-row drag preview: container prefix, icon and name, as wide as they need
 * plus classic's 10-unit margin, with the name capped like classic's ellipsized preview label.
 */
@Composable
internal fun DragPreviewContent(backend: OneClientWaypointListBackend, entry: ListEntry) {
    backend.observe()
    val screen = backend.screen
    Row(
        Modifier.fillMaxHeight().padding(start = backend.dp(screen.listInnerPadding + entry.indent * 14), end = backend.dp(10)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ContainerPrefix(backend, entry, false, preview = true)
        RowIcon(backend, entry.waypoint, backend.dp(16), 1f)
        Text(
            WaypointListFormat.waypointLabel(entry.waypoint, WaypointsClient.waypointManager),
            Modifier.widthIn(max = backend.dp(max(0, min(screen.listWidth - 40, 240)))),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false,
            legacyFormatting = false,
        )
    }
}

/**
 * Folder icon or group chevron in front of container rows, at the classic fold-control position.
 * The drag [preview] draws the open folder slightly brightened, as classic does, even though
 * starting the drag folds the folder in the list.
 */
@Composable
private fun ContainerPrefix(backend: OneClientWaypointListBackend, entry: ListEntry, dropInto: Boolean, preview: Boolean = false) {
    backend.observe()
    val screen = backend.screen
    val waypoint = entry.waypoint
    val filterActive = screen.searchBox != null && screen.searchBox.value.isNotBlank()
    if (entry.folderHeader) {
        val id = waypoint.id
        val folded = (!filterActive && (screen.foldedFolderIds.contains(id) || screen.closingFolderIds.contains(id))) || WaypointListRules.isHiddenInList(waypoint)
        var tint = listArgb(waypoint.color)
        if (dropInto) tint = WaypointListRules.brightenColor(tint, 0.35f)
        if (preview) tint = WaypointListRules.brightenColor(tint, 0.2f)
        // OneClient-style folder in the folder's colour, closed or open as the classic texture would be.
        // Shared folders get the classic list's blue fade instead of a flat tint.
        val sharedGradient = SharedFolderVisuals.usesSharedGradient(waypoint)
        val texture = if (preview) WaypointListScreen.FOLDER_OPEN_ICON_TEX else screen.folderIconTexture(id, folded)
        Icon(
            OneClientIcons.folder(texture),
            null,
            Modifier.size(backend.dp(WaypointListScreen.FOLDER_FOLD_BUTTON_W))
                .then(if (sharedGradient) Modifier.sharedFolderGradient(tint) else Modifier),
            tint = if (sharedGradient) Color.White else Color(tint),
        )
        Spacer(Modifier.width(backend.dp(WaypointListScreen.FOLDER_ICON_TEXT_GAP)))
    } else if (entry.groupHeader) {
        val id = waypoint.id
        val folded = (!filterActive && (screen.foldedGroupIds.contains(id) || screen.closingGroupIds.contains(id))) || WaypointListRules.isHiddenInList(waypoint)
        Box(Modifier.width(backend.dp(WaypointListScreen.GROUP_FOLD_BUTTON_W)), contentAlignment = Alignment.CenterStart) {
            SectionChevron(!folded, Modifier.size(backend.dp(10)))
        }
    }
}

/**
 * Multiplies a white icon by the classic shared-folder strips from [SharedFolderVisuals], the
 * same way the classic list tints each texture column, so both lists fade from blue identically.
 */
private fun Modifier.sharedFolderGradient(baseArgb: Int): Modifier {
    val columns = SharedFolderVisuals.ICON_GRADIENT_COLUMNS
    val stops = (0 until columns).flatMap { column ->
        val color = Color(SharedFolderVisuals.iconColumnArgb(baseArgb, column, columns))
        listOf(column / columns.toFloat() to color, (column + 1) / columns.toFloat() to color)
    }.toTypedArray()
    val brush = Brush.horizontalGradient(*stops)
    return graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            drawRect(brush, blendMode = BlendMode.Modulate)
        }
}

/**
 * The icon the classic list draws before a waypoint's name: its initial in a colour box,
 * its block or item, or its custom image, chosen by the same label-style rules.
 */
@Composable
internal fun RowIcon(backend: OneClientWaypointListBackend, waypoint: Waypoint, size: Dp, entryAnim: Float) {
    backend.observe()
    val screen = backend.screen
    val source = WaypointListStyleEditingController.rowIconSource(screen, waypoint) ?: return
    val slot = backend.dp(18)
    Box(Modifier.width(slot), contentAlignment = Alignment.CenterStart) {
        when (source) {
            IconElement.Source.FIRST_LETTER -> InitialBox(waypoint, backend.dp(14))
            IconElement.Source.BLOCK -> {
                val eased = UiAnimations.easeOutCubic(entryAnim.coerceIn(0f, 1f))
                val scale = 0.88f + 0.12f * eased
                Box(Modifier.graphicsLayer { scaleX = scale; scaleY = scale }) {
                    ListBlockIcon(WaypointListStyleEditingController.rowBlockIconId(screen, waypoint), size)
                }
            }
            IconElement.Source.CUSTOM -> CustomIcon(WaypointListStyleEditingController.rowCustomIconFile(waypoint), size)
            else -> Unit
        }
    }
}

@Composable
private fun InitialBox(waypoint: Waypoint, size: Dp) {
    var letter = waypoint.firstLetterOrW ?: ""
    if (config().initialAlwaysCapitalize) letter = letter.uppercase(Locale.ROOT)
    Box(
        Modifier.size(size).background(PolyTheme.current.textColor.copy(alpha = 0.08f)).border(1.dp, waypointColor(waypoint.color)),
        contentAlignment = Alignment.Center,
    ) {
        Text(letter, style = PolyTheme.typography.small, maxLines = 1, legacyFormatting = false)
    }
}

/** A block or item icon, or one of wWaypoints' own icon textures, as the classic list renders it. */
@Composable
internal fun ListBlockIcon(iconId: String?, size: Dp) {
    val texture = WaypointIcons.texture(iconId)
    if (texture != null) {
        TextureIcon(texture, size, -1)
        return
    }
    McItemIcon(WaypointIcons.stack(iconId), Modifier.size(size), size = size)
}

@Composable
private fun CustomIcon(filename: String?, size: Dp) {
    val texture = filename?.takeIf { it.isNotBlank() }?.let { CustomIcons.resolve(it) }
    if (texture == null) {
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Text("?", color = PolyTheme.current.error, style = PolyTheme.typography.small, legacyFormatting = false)
        }
        return
    }
    TextureIcon(texture, size, -1)
}

@Composable
internal fun TextureIcon(texture: Identifier, size: Dp, tint: Int) {
    McSprite(texture.toString(), Modifier.size(size), kind = McSpriteKind.Texture, size = size, tint = tint)
}

/**
 * Lock or shared-folder access marker at the row's right edge, tinted with the waypoint colour.
 * Uses the design-ui icons the native Share and editor screens use for the same ideas: star for
 * the owner, paintbrush for an editor, eye for a viewer, and the editor's Locked lock.
 */
@Composable
private fun RowMarker(backend: OneClientWaypointListBackend, waypoint: Waypoint) {
    backend.observe()
    val (icon, label) = when (SharedFolderVisuals.access(waypoint)) {
        SharedFolderVisuals.Access.OWNER -> "star" to "Owner"
        SharedFolderVisuals.Access.EDITOR -> "paintbrush" to "Editor"
        SharedFolderVisuals.Access.VIEWER -> "eye" to "Viewer"
        null -> if (waypoint.isLocked) "lock" to "Locked" else return
    }
    Icon(icon, label, Modifier.padding(start = backend.dp(6)).size(backend.dp(16)), tint = waypointColor(waypoint.color))
}

/**
 * Subscribes the calling composable to [OneClientWaypointListBackend.revision]. Classic state is
 * plain Java fields, so every composable that reads it must observe the revision itself or it
 * could be skipped when only that state changed.
 */
@Composable
internal fun OneClientWaypointListBackend.observe(): Int = revision.intValue
