package com.wwaypoints.client.screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.wwaypoints.client.sharing.SharingPlayerIdentities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import net.minecraft.client.Minecraft
import net.minecraft.resources.Identifier
import org.polyfrost.compose.backend.asComposeImageBitmap
import org.polyfrost.compose.render.PolyBitmap
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.theme.PolyTheme
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap
import javax.imageio.ImageIO

// Real player faces for the native windows. Classic's SharePlayerFace chooses the skin (it
// replaces a server's default skin, such as a nick's, with the real one by UUID or name);
// Compose cannot draw Minecraft's GPU skin textures, so the chosen skin PNG is decoded here,
// from Minecraft's skin disk cache, its texture URL, or the game resources for a default skin.

private val HTTP: HttpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build()
private val faces = ConcurrentHashMap<SharePlayerFace.FaceSource, Pair<Long, ImageBitmap?>>()
private const val RETRY_FAILED_MS = 30_000L
private const val SKIN_RECHECK_MS = 500L

/** A player's face (with hat layer) at [size]; shows the initial until the skin is ready. */
@Composable
internal fun SharePlayerFaceImage(username: String, size: Dp = 24.dp) {
    val face = rememberPlayerFace(username, null)
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        if (face == null) {
            Text(username.take(1).uppercase(), color = PolyTheme.current.mutedText, style = PolyTheme.typography.caption)
        } else {
            Canvas(Modifier.size(size)) {
                drawImage(
                    face, IntOffset.Zero, IntSize(face.width, face.height), IntOffset.Zero,
                    IntSize(this.size.width.toInt().coerceAtLeast(1), this.size.height.toInt().coerceAtLeast(1)),
                    filterQuality = FilterQuality.None,
                )
            }
        }
    }
}

/**
 * The face classic draws for [username] ([uuid] defaults to the remembered sharing id), or null
 * while it loads. Classic re-checks every frame
 * (a lookup or tab-list update can swap in the real skin), so the choice is re-read here too.
 */
@Composable
internal fun rememberPlayerFace(username: String, uuid: String?): ImageBitmap? {
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(SKIN_RECHECK_MS)
            tick++
        }
    }
    // Read in composition: the lookup reads the tab list and registers textures on the client thread.
    val source = remember(username, uuid, tick) {
        SharePlayerFace.faceTexture(username, uuid ?: SharingPlayerIdentities.uuid(username))
    }
    val image by produceState(source?.let(::cachedFace), source) {
        val texture = source ?: return@produceState
        value = cachedFace(texture) ?: withContext(Dispatchers.IO) { loadFace(texture) }
        // A download can fail briefly; the row may stay visible long after it would work again.
        while (value == null) {
            delay(retryDelay(texture))
            value = withContext(Dispatchers.IO) { loadFace(texture) }
        }
    }
    return image
}

private fun cachedFace(texture: SharePlayerFace.FaceSource): ImageBitmap? = faces[texture]?.second

/** Time until [loadFace] tries a failed skin again. */
private fun retryDelay(texture: SharePlayerFace.FaceSource): Long {
    val failedAt = faces[texture]?.first ?: return RETRY_FAILED_MS
    return (failedAt + RETRY_FAILED_MS - System.currentTimeMillis()).coerceIn(1L, RETRY_FAILED_MS)
}

private fun loadFace(texture: SharePlayerFace.FaceSource): ImageBitmap? {
    faces[texture]?.let { (stamp, image) ->
        if (image != null || System.currentTimeMillis() - stamp < RETRY_FAILED_MS) return image
    }
    val skin = texture.url()?.let(::readDownloaded) ?: texture.resource()?.let(::readResource)
    val face = skin?.let(::cropFace)?.let { runCatching { PolyBitmap.fromAwt(it).asComposeImageBitmap() }.getOrNull() }
    faces[texture] = System.currentTimeMillis() to face
    return face
}

private fun cropFace(skin: BufferedImage): BufferedImage? {
    if (skin.width < 64 || skin.height < 16) return null
    val out = BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB)
    for (y in 0 until 8) for (x in 0 until 8) {
        val base = skin.getRGB(8 + x, 8 + y) or (0xFF shl 24)
        val hat = skin.getRGB(40 + x, 8 + y)
        out.setRGB(x, y, if ((hat ushr 24) >= 0x80) hat or (0xFF shl 24) else base)
    }
    return out
}

private fun decode(bytes: ByteArray?): BufferedImage? =
    bytes?.let { runCatching { ImageIO.read(ByteArrayInputStream(it)) }.getOrNull() }

/** Minecraft caches downloaded skins at `<skins>/<hash[0..2]>/<hash>`; fall back to the URL. */
private fun readDownloaded(url: String): BufferedImage? {
    val hash = url.substringAfterLast('/')
    skinCacheRoots().forEach { root ->
        val file = root.resolve(if (hash.length > 2) hash.substring(0, 2) else "xx").resolve(hash)
        if (Files.isRegularFile(file)) decode(runCatching { Files.readAllBytes(file) }.getOrNull())?.let { return it }
    }
    return fetch(url)
}

private fun fetch(url: String): BufferedImage? = runCatching {
    val response = HTTP.send(
        HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(3)).build(),
        HttpResponse.BodyHandlers.ofByteArray(),
    )
    if (response.statusCode() != 200 || response.body().size > 65_536) null else decode(response.body())
}.getOrNull()

private fun readResource(id: Identifier): BufferedImage? = runCatching {
    val resource = Minecraft.getInstance().resourceManager.getResource(id).orElse(null) ?: return null
    resource.open().use { ImageIO.read(it) }
}.getOrNull()

@Volatile private var cacheRoots: List<Path>? = null

/** The skin cache folders of the game's SkinManager (found by field type, so mapping-independent). */
private fun skinCacheRoots(): List<Path> {
    cacheRoots?.let { return it }
    val roots = runCatching {
        val manager = Minecraft.getInstance().skinManager
        val found = LinkedHashSet<Path>()
        for (field in manager.javaClass.declaredFields) {
            field.isAccessible = true
            val value = field.get(manager) ?: continue
            if (value is Path) found.add(value)
            else if (value.javaClass.name.startsWith("net.minecraft")) {
                for (inner in value.javaClass.declaredFields) {
                    if (inner.type != Path::class.java) continue
                    inner.isAccessible = true
                    (inner.get(value) as? Path)?.let(found::add)
                }
            }
        }
        found.toList()
    }.getOrDefault(emptyList())
    cacheRoots = roots
    return roots
}
