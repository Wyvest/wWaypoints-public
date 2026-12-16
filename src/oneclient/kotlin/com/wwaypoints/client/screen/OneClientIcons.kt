package com.wwaypoints.client.screen

import net.minecraft.resources.Identifier
import org.polyfrost.design.ui.theme.PolyTheme

/**
 * wWaypoints' own OneClient-style icons (assets/wwaypoints/oneclient/ico). Each has a smooth
 * 16px stroke version for the Polyfrosted and PolyGlass themes and a pixel version that the
 * Minecraft themes swap in, so folders and dimensions match OneClient's icon set everywhere.
 */
internal object OneClientIcons {
    private const val ROOT = "/assets/wwaypoints/oneclient/ico/"
    const val FOLDER = ROOT + "folder.svg"
    const val FOLDER_OPEN = ROOT + "folder-open.svg"
    const val OVERWORLD = ROOT + "overworld.svg"
    const val NETHER = ROOT + "nether.svg"
    const val END = ROOT + "end.svg"
    const val DIMENSION = ROOT + "dimension.svg"
    const val DOWNLOAD = ROOT + "download.svg"

    private var registered = false

    fun register() {
        if (registered) return
        registered = true
        PolyTheme.registerPixelIcons(
            listOf(FOLDER, FOLDER_OPEN, OVERWORLD, NETHER, END, DIMENSION, DOWNLOAD)
                .associateWith { it.replace(ROOT, ROOT + "minecraft/") },
        )
    }

    /** The folder icon for a classic folder texture: closed while folded, open otherwise. */
    fun folder(classicTexture: Identifier): String =
        if (classicTexture.path.contains("closed")) FOLDER else FOLDER_OPEN

    fun dimension(dimensionId: String?): String = when (dimensionId) {
        "minecraft:overworld" -> OVERWORLD
        "minecraft:the_nether" -> NETHER
        "minecraft:the_end" -> END
        else -> DIMENSION
    }
}
