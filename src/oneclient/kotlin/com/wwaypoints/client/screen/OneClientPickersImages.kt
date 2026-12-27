package com.wwaypoints.client.screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.wwaypoints.client.ModPaths
import com.wwaypoints.client.WaypointIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.polyfrost.compose.backend.asComposeImageBitmap
import org.polyfrost.compose.render.PolyBitmap
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.theme.PolyTheme
import java.nio.file.Files
import java.util.concurrent.ConcurrentHashMap

// Image sources for the custom icon picker: the bundled wWaypoints icons and the files of the
// custom icon folder.

private val NONE = Any()
private val customImages = ConcurrentHashMap<String, Pair<Long, Any>>()

/** A tile showing a file of the custom icon folder (or a bundled custom icon); a new [revision] reads it again. */
@Composable
internal fun PickerCustomIconImage(filename: String, revision: Int, modifier: Modifier = Modifier) {
    val image by produceState<ImageBitmap?>(null, filename, revision) {
        value = withContext(Dispatchers.IO) { loadCustomImage(filename) }
    }
    PixelImage(image, modifier, filename.take(2).uppercase())
}

@Composable
private fun PixelImage(image: ImageBitmap?, modifier: Modifier, fallback: String) {
    Box(modifier, contentAlignment = Alignment.Center) {
        if (image == null) {
            Text(fallback, color = PolyTheme.current.textColorSecondary, style = PolyTheme.typography.caption)
        } else {
            // Animated textures stack their frames vertically: show the first square frame.
            val frame = if (image.height > image.width) IntSize(image.width, image.width) else IntSize(image.width, image.height)
            Canvas(Modifier.fillMaxSize()) {
                val side = size.minDimension
                val scale = side / maxOf(frame.width, frame.height)
                val w = frame.width * scale
                val h = frame.height * scale
                drawImage(
                    image,
                    srcOffset = IntOffset.Zero,
                    srcSize = frame,
                    dstOffset = IntOffset(((size.width - w) / 2f).toInt(), ((size.height - h) / 2f).toInt()),
                    dstSize = IntSize(w.toInt().coerceAtLeast(1), h.toInt().coerceAtLeast(1)),
                    filterQuality = FilterQuality.None,
                )
            }
        }
    }
}

private fun loadCustomImage(filename: String): ImageBitmap? {
    val bundled = BUNDLED_CUSTOM[filename]
    if (bundled != null) {
        return runCatching {
            WaypointIcons::class.java.classLoader.getResourceAsStream(bundled)?.use { PolyBitmap.decode(it.readBytes())?.asComposeImageBitmap() }
        }.getOrNull()
    }
    val path = ModPaths.customIconsDir().resolve(filename)
    val modified = runCatching { Files.getLastModifiedTime(path).toMillis() }.getOrDefault(-1L)
    customImages[filename]?.let { (stamp, image) -> if (stamp == modified) return image as? ImageBitmap }
    val image = runCatching {
        if (Files.size(path) > (16L shl 20)) null else decodeFile(path)
    }.getOrNull()
    customImages[filename] = modified to (image ?: NONE)
    return image
}

private fun decodeFile(path: java.nio.file.Path): ImageBitmap? {
    // GIF and TGA first frames decode through ImageIO when PolyBitmap rejects the bytes.
    val bytes = Files.readAllBytes(path)
    runCatching { PolyBitmap.decode(bytes)?.asComposeImageBitmap() }.getOrNull()?.let { return it }
    val awt = javax.imageio.ImageIO.read(java.io.ByteArrayInputStream(bytes)) ?: return null
    return PolyBitmap.fromAwt(awt).asComposeImageBitmap()
}

/** Forget cached custom icon images (the Refresh button). */
internal fun invalidateCustomIconImages() = customImages.clear()

private val BUNDLED_CUSTOM = mapOf(
    "autopick.png" to "assets/wwaypoints/textures/gui/icons/autopick.png",
    "supply_drop.png" to "assets/wwaypoints/textures/gui/icons/supply_drop.png",
)
