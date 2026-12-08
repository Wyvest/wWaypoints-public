package com.wwaypoints.client.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.wwaypoints.WaypointsClient
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen

// Native routes for the pickers: when classic code opens the HSV color picker or the icon
// pickers, a native window hosts the existing native picker popups and delivers the result
// through the classic screen's own callback, then returns to the classic screen's parent.

internal fun registerPickerRoutes() {
    OneClientRoutes.register(HsvColorPickerScreen::class.java) { OneClientColorPickerHost(it) }
    OneClientRoutes.register(IconPickerScreen::class.java) { OneClientIconPickerHost(it) }
    OneClientRoutes.register(CustomIconPickerScreen::class.java) { OneClientCustomIconPickerHost(it) }
}

/**
 * Draws [content] at the native windows' scale ([LIBRARY_DP_PER_UNIT] dp per classic unit), so a
 * picker opened over a window has the same text and control sizes as that window instead of the
 * larger host scale (which made its classic-sized icon cells look tiny next to oversized chrome).
 */
@Composable
internal fun WindowScale(content: @Composable () -> Unit) {
    val mc = Minecraft.getInstance()
    val gui = mc.window.guiScale.toFloat().coerceAtLeast(1f)
    val guiW = kotlin.math.ceil(mc.window.width / gui).toInt()
    val guiH = kotlin.math.ceil(mc.window.height / gui).toInt()
    val menuScale = UiMenuFrameLayout.scale(mc, WaypointsClient.getConfig(), guiW, guiH).coerceAtLeast(0.25f)
    val host = LocalDensity.current
    // Physical pixels per classic unit, in the host's pixel space (its density maps dp to those pixels).
    val density = (menuScale * gui / LIBRARY_DP_PER_UNIT).coerceAtLeast(0.3f)
    CompositionLocalProvider(LocalDensity provides Density(density, host.fontScale)) { content() }
}

/** The classic HSV picker's Done: its callback, then back to the parent. Cancel just goes back. */
internal class OneClientColorPickerHost(
    private val classic: HsvColorPickerScreen,
) : OneClientDialogScreen(classic.title.string, classic.classicField<Screen>("parent")) {
    private var finished = false

    @Composable
    override fun Dialog() {
        WindowScale {
            ColorPickerPopup(
                classic.nativeInitialRgb(), false,
                onPick = { rgb -> classic.nativeAccept(rgb) },
                onDismiss = { if (!finished) { finished = true; closeToParent() } },
            )
        }
    }
}

/** The classic icon picker: pick calls its callback, and closing resumes a waypoint list parent. */
internal class OneClientIconPickerHost(
    private val classic: IconPickerScreen,
) : OneClientDialogScreen("Choose Icon", classic.classicField<Screen>("parent")) {
    private var finished = false

    /** Classic `closeScreen`: a waypoint list parent resumes where it left off. */
    private fun finish() {
        if (finished) return
        finished = true
        val parent = classicParent
        if (parent is WaypointListScreen) {
            val create: Boolean = classic.classicField("returnToCreateMode") ?: false
            val selected: String? = classic.classicField("returnSelectedId")
            parent.prepareResumeAfterChild(create, selected)
        }
        closeToParent()
    }

    override fun onEscape() = finish()

    @Composable
    override fun Dialog() {
        WindowScale {
            IconPickerPopup(
                classic.nativeSelectedId(),
                onPick = { id -> classic.nativeAccept(id) },
                onDismiss = ::finish,
            )
        }
    }
}

/** The classic custom icon picker: pick calls its callback, then back to the parent. */
internal class OneClientCustomIconPickerHost(
    private val classic: CustomIconPickerScreen,
) : OneClientDialogScreen("Choose Custom Icon", classic.classicField<Screen>("parent")) {
    private var finished = false

    private fun finish() {
        if (finished) return
        finished = true
        closeToParent()
    }

    override fun onEscape() = finish()

    @Composable
    override fun Dialog() {
        WindowScale {
            CustomIconPickerPopup(
                classic.classicField<String>("currentSelected"),
                onPick = { name -> classic.classicField<java.util.function.Consumer<String>>("onSelect")?.accept(name) },
                onDismiss = ::finish,
            )
        }
    }
}
