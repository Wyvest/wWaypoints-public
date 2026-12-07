package com.wwaypoints.client.screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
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
import kotlinx.coroutines.withContext
import net.minecraft.client.Minecraft
import net.minecraft.client.resources.DefaultPlayerSkin
import net.minecraft.core.ClientAsset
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
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.time.Duration
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.imageio.ImageIO

// Real player faces for the native sharing windows. Compose cannot draw Minecraft's GPU skin
// textures, so the face is decoded from the same skin PNG the game uses: the online player's
// downloaded skin (from Minecraft's skin disk cache, or its texture URL), the public
// mc-heads.net skin the classic SharePlayerFace falls back to, or the default skin by UUID.

private val HTTP: HttpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build()
private val faces = ConcurrentHashMap<String, Pair<Long, ImageBitmap?>>()
private const val RETRY_FAILED_MS = 30_000L

/** A player's face (with hat layer) at [size]; shows the initial until the skin is ready. */
@Composable
internal fun SharePlayerFaceImage(username: String, size: Dp = 24.dp) {
    val key = username.lowercase(Locale.ROOT)
    // The online skin lookup reads the tab list, so it runs here on the client thread.
    val online = onlineSkinSource(username)
    val image by produceState(cachedFace(key), key, online) {
        if (value == null) value = withContext(Dispatchers.IO) { loadFace(key, username, online) }
    }
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        val face = image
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

private fun cachedFace(key: String): ImageBitmap? = faces[key]?.second

private sealed interface SkinSource {
    data class Downloaded(val url: String) : SkinSource
    data class Resource(val path: Identifier) : SkinSource
}

private fun onlineSkinSource(username: String): SkinSource? = runCatching {
    val mc = Minecraft.getInstance()
    val connection = mc.connection ?: return null
    val info = connection.getPlayerInfo(username)
        ?: connection.onlinePlayers.firstOrNull { it.profile.name().equals(username, ignoreCase = true) }
        ?: return null
    when (val body = info.skin.body()) {
        is ClientAsset.DownloadedTexture -> SkinSource.Downloaded(body.url())
        is ClientAsset.ResourceTexture -> null // default skin: try the public skin first
        else -> null
    }
}.getOrNull()

private fun loadFace(key: String, username: String, online: SkinSource?): ImageBitmap? {
    faces[key]?.let { (stamp, image) ->
        if (image != null || System.currentTimeMillis() - stamp < RETRY_FAILED_MS) return image
    }
    val skin = (online as? SkinSource.Downloaded)?.let { readDownloaded(it.url) }
        ?: readPublicSkin(username)
        ?: readResource(defaultSkin(username))
    val face = skin?.let(::cropFace)?.let { runCatching { PolyBitmap.fromAwt(it).asComposeImageBitmap() }.getOrNull() }
    faces[key] = System.currentTimeMillis() to face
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

private fun readPublicSkin(username: String): BufferedImage? {
    val uuid = runCatching { UUID.fromString(SharingPlayerIdentities.uuid(username)) }.getOrNull()
    val key = when {
        uuid != null && uuid.version() != 3 -> uuid.toString()
        username.matches(Regex("[A-Za-z0-9_]{3,16}")) -> username.lowercase(Locale.ROOT)
        else -> return null
    }
    return fetch("https://mc-heads.net/skin/$key")
}

private fun fetch(url: String): BufferedImage? = runCatching {
    val response = HTTP.send(
        HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(3)).build(),
        HttpResponse.BodyHandlers.ofByteArray(),
    )
    if (response.statusCode() != 200 || response.body().size > 65_536) null else decode(response.body())
}.getOrNull()

private fun defaultSkin(username: String): Identifier {
    val uuid = runCatching { UUID.fromString(SharingPlayerIdentities.uuid(username)) }.getOrNull()
        ?: UUID.nameUUIDFromBytes("OfflinePlayer:$username".toByteArray(StandardCharsets.UTF_8))
    return DefaultPlayerSkin.get(uuid).body().texturePath()
}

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
