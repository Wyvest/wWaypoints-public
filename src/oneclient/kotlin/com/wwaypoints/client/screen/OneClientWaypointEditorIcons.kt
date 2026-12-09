package com.wwaypoints.client.screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wwaypoints.client.ModPaths
import com.wwaypoints.client.WaypointIcons
import net.minecraft.client.Minecraft
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.rememberImageBitmap
import org.polyfrost.design.ui.internal.themes.MinecraftTypography
import org.polyfrost.design.ui.theme.PolyTheme
import kotlin.math.min

// The icon preview at the bottom of the Label card: the block, the custom image or the initial.

private val PREVIEW_SIZE = 32.dp

@Composable
internal fun EditorIconPreview(e: OneClientEditorEngine, block: Boolean, custom: Boolean) {
    // Engine state is plain Java; re-read it whenever the editor reports a change.
    live { }
    val shape = RoundedCornerShape(6.dp)
    Box(
        Modifier.size(PREVIEW_SIZE + 8.dp).border(1.dp, PolyTheme.current.borderColor, shape),
        contentAlignment = Alignment.Center,
    ) {
        when {
            // Drawn by the game's item renderer like the classic preview (3D blocks).
            block -> previewBlockId(e)?.let { ListBlockIcon(it, PREVIEW_SIZE) }
            custom -> previewCustomFile(e)?.let { CustomIcon(it) }
            else -> InitialIcon(e)
        }
    }
}

private fun previewBlockId(e: OneClientEditorEngine): String? {
    val id = WaypointListIconDropdownState.currentBlockIconId(e) ?: return null
    return if (WaypointIcons.isDefaultBlockIcon(id)) WaypointListIconDropdownState.currentDefaultBlockPreviewIconId(e) else id
}

private fun previewCustomFile(e: OneClientEditorEngine): String? =
    WaypointListIconDropdownState.currentCustomIconPreviewFile(e)?.takeIf { it.isNotBlank() }

/**
 * The initial as the classic preview draws it, in the Minecraft font, at the font's own size
 * relative to the box (8 of 20 classic units). OneClient's bundled Minecraft font is used
 * because game-drawn content here would sit on top of the Preset dropdown that opens over it.
 * Classic draws it white on its dark panel; the theme's text colour keeps it readable on light themes.
 */
@Composable
private fun InitialIcon(e: OneClientEditorEngine) {
    // Its own subscription: this call can be skipped when only the typed name changed.
    val text = live {
        WaypointIconPreviewModel.initialText(
            WaypointListIconDropdownState.currentBulkIconPreviewWaypoint(e),
            WaypointListStyleEditingController.singleDisplayedStyleTarget(e),
            e.nameField?.value,
        )
    }
    Text(
        text, color = PolyTheme.current.textColor, maxLines = 1,
        style = PolyTheme.typography.titleLarge.copy(fontFamily = MinecraftTypography.family, fontSize = 16.sp, fontWeight = FontWeight.Normal),
    )
}

@Composable
private fun CustomIcon(file: String) {
    val bitmap = rememberImageBitmap(ModPaths.customIconsDir().resolve(file), 64) ?: return
    Pixels(bitmap)
}

/** Draws the first square frame with nearest-neighbour scaling, so pixel art stays crisp. */
@Composable
private fun Pixels(bitmap: ImageBitmap) {
    Canvas(Modifier.size(PREVIEW_SIZE)) {
        val frame = min(bitmap.width, bitmap.height)
        drawImage(
            bitmap, IntOffset.Zero, IntSize(frame, frame),
            dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.None,
        )
    }
}
