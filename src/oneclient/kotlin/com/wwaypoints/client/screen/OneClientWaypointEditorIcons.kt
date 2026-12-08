package com.wwaypoints.client.screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wwaypoints.client.ModPaths
import com.wwaypoints.client.WaypointIcons
import com.wwaypoints.client.compat.CompatId
import net.minecraft.client.Minecraft
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier
import org.polyfrost.compose.backend.asComposeImageBitmap
import org.polyfrost.compose.render.PolyBitmap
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
            block -> previewBlockId(e)?.let { BlockIcon(it) }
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
 * The initial as the classic preview draws it: white, in the Minecraft font, at the font's own
 * size relative to the box (8 of 20 classic units). OneClient's bundled Minecraft font is used
 * because game-drawn content here would sit on top of the Preset dropdown that opens over it.
 */
@Composable
private fun InitialIcon(e: OneClientEditorEngine) {
    val text = WaypointIconPreviewModel.initialText(
        WaypointListIconDropdownState.currentBulkIconPreviewWaypoint(e),
        WaypointListStyleEditingController.singleDisplayedStyleTarget(e),
        e.nameField?.value,
    )
    Text(
        text, color = Color.White, maxLines = 1,
        style = PolyTheme.typography.titleLarge.copy(fontFamily = MinecraftTypography.family, fontSize = 16.sp, fontWeight = FontWeight.Normal),
    )
}

@Composable
private fun CustomIcon(file: String) {
    val bitmap = rememberImageBitmap(ModPaths.customIconsDir().resolve(file), 64) ?: return
    Pixels(bitmap)
}

@Composable
private fun BlockIcon(iconId: String) {
    val bitmap = BlockIconBitmaps.get(iconId) ?: return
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

/**
 * Block icons as flat textures from the active resource packs: the item sprite when there is
 * one, otherwise the block's top or side face. The classic panel renders the 3D item model.
 */
private object BlockIconBitmaps {
    private val cache = HashMap<String, ImageBitmap?>()

    fun get(iconId: String): ImageBitmap? = cache.getOrPut(iconId) { load(iconId) }

    private fun load(iconId: String): ImageBitmap? = runCatching {
        if (WaypointIcons.isCustomTexture(iconId)) return@runCatching read(WaypointIcons.texture(iconId))
        val item = WaypointIcons.resolveItem(iconId) ?: return@runCatching null
        val key = BuiltInRegistries.ITEM.getKey(item)
        val path = key.path
        val candidates = listOf("item/$path", "block/$path", "block/${path}_top", "block/${path}_side", "block/${path}_front", "item/${path}_00")
        candidates.firstNotNullOfOrNull { read(CompatId.of(key.namespace, "textures/$it.png")) }
    }.getOrNull()

    private fun read(id: Identifier?): ImageBitmap? {
        if (id == null) return null
        val resource = Minecraft.getInstance().resourceManager.getResource(id).orElse(null) ?: return null
        val bytes = resource.open().use { it.readBytes() }
        return PolyBitmap.decode(bytes)?.asComposeImageBitmap()
    }
}
