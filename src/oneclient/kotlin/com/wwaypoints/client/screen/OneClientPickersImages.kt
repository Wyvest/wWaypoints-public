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
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.wwaypoints.client.ModPaths
import com.wwaypoints.client.WaypointIcons
import com.wwaypoints.client.compat.CompatId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.minecraft.client.Minecraft
import net.minecraft.resources.Identifier
import org.polyfrost.compose.backend.asComposeImageBitmap
import org.polyfrost.compose.render.PolyBitmap
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.theme.PolyTheme
import java.io.InputStreamReader
import java.nio.file.Files
import java.util.concurrent.ConcurrentHashMap

// Image sources for the picker grids: item textures from the resource packs, the bundled
// wWaypoints icons and the files of the custom icon folder.

private val NONE = Any()
private val itemImages = ConcurrentHashMap<String, Any>()
private val customImages = ConcurrentHashMap<String, Pair<Long, Any>>()

/** A tile showing the texture of a built-in icon id (an item, or a wWaypoints texture icon). */
@Composable
internal fun ItemIconImage(iconId: String, modifier: Modifier = Modifier) {
    val image by produceState<ImageBitmap?>(cachedItem(iconId), iconId) {
        if (value == null) value = withContext(Dispatchers.IO) { loadItemImage(iconId) }
    }
    PixelImage(image, modifier, iconId.substringAfter(':').take(2).uppercase())
}

/** A tile showing a file of the custom icon folder (or a bundled custom icon). */
@Composable
internal fun PickerCustomIconImage(filename: String, modifier: Modifier = Modifier) {
    val image by produceState<ImageBitmap?>(null, filename) {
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

private fun cachedItem(iconId: String): ImageBitmap? = itemImages[iconId] as? ImageBitmap

private fun loadItemImage(iconId: String): ImageBitmap? {
    val cached = itemImages[iconId]
    if (cached != null) return cached as? ImageBitmap
    val image = runCatching { resolveItemImage(iconId) }.getOrNull()
    itemImages[iconId] = image ?: NONE
    return image
}

private fun resolveItemImage(iconId: String): ImageBitmap? {
    if (WaypointIcons.AUTOPICK_ICON_ID == iconId) return readTexture(WaypointIcons.AUTOPICK_ICON_TEX)
    val target = if (WaypointIcons.DEFAULT_BLOCK_ICON_ID == iconId) WaypointIcons.defaultBlockPreviewIconId() else iconId
    val (ns, name) = splitId(target)
    val textures = LinkedHashSet<String>()
    runCatching { modelTexture(itemModelId(ns, name))?.let(textures::add) }
    textures += "$ns:item/$name"
    textures += "$ns:block/$name"
    for (texture in textures) {
        val (tns, tpath) = splitId(texture)
        readTexture(CompatId.of(tns, "textures/$tpath.png"))?.let { return it }
    }
    return null
}

private fun splitId(id: String): Pair<String, String> {
    val colon = id.indexOf(':')
    return if (colon < 0) "minecraft" to id else id.substring(0, colon) to id.substring(colon + 1)
}

private fun readJson(identifier: Identifier): JsonElement? {
    val resource = Minecraft.getInstance().resourceManager.getResource(identifier).orElse(null) ?: return null
    return resource.open().use { JsonParser.parseReader(InputStreamReader(it, Charsets.UTF_8)) }
}

private fun readTexture(identifier: Identifier): ImageBitmap? {
    val resource = Minecraft.getInstance().resourceManager.getResource(identifier).orElse(null) ?: return null
    val bytes = resource.open().use { it.readBytes() }
    return runCatching { PolyBitmap.decode(bytes)?.asComposeImageBitmap() }.getOrNull()
}

/** Model id used by the item definition (items/NAME.json), falling back to item/NAME. */
private fun itemModelId(ns: String, name: String): String {
    val definition = readJson(CompatId.of(ns, "items/$name.json"))
    return (definition?.let(::firstModel)) ?: "$ns:item/$name"
}

private fun firstModel(element: JsonElement, depth: Int = 0): String? {
    if (depth > 8) return null
    if (element.isJsonObject) {
        val obj = element.asJsonObject
        val direct = obj.get("model")
        if (direct != null && direct.isJsonPrimitive && direct.asJsonPrimitive.isString) return direct.asString
        for ((_, child) in obj.entrySet()) firstModel(child, depth + 1)?.let { return it }
    } else if (element.isJsonArray) {
        for (child in element.asJsonArray) firstModel(child, depth + 1)?.let { return it }
    }
    return null
}

private val TEXTURE_KEYS = listOf("layer0", "all", "front", "top", "side", "end", "texture", "particle", "north", "up")

/** First usable texture id of a model, walking the parent chain. */
private fun modelTexture(model: String): String? {
    val merged = LinkedHashMap<String, String>()
    var current: String? = model
    var guard = 0
    while (current != null && guard++ < 10) {
        val (ns, path) = splitId(current)
        val json = readJson(CompatId.of(ns, "models/$path.json"))?.takeIf { it.isJsonObject }?.asJsonObject ?: break
        json.getAsJsonObject("textures")?.entrySet()?.forEach { (key, value) ->
            if (value.isJsonPrimitive) merged.putIfAbsent(key, value.asString)
        }
        current = json.get("parent")?.takeIf { it.isJsonPrimitive }?.asString
    }
    fun resolve(value: String): String? {
        var out = value
        var hops = 0
        while (out.startsWith("#") && hops++ < 6) out = merged[out.substring(1)] ?: return null
        return out
    }
    for (key in TEXTURE_KEYS) merged[key]?.let(::resolve)?.let { return it }
    return merged.values.firstNotNullOfOrNull(::resolve)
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
