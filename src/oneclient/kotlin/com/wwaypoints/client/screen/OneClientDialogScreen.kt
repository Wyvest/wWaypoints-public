package com.wwaypoints.client.screen

import com.wwaypoints.client.compat.GuiCompat
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.wwaypoints.client.compat.ClientScreenCompat
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import org.lwjgl.glfw.GLFW
import org.polyfrost.oneconfig.api.ui.v1.platform.OneConfigComposeScreen
import org.slf4j.LoggerFactory

/**
 * Shell for the native dialogs that replace classic modal screens. The dialog is a design-ui
 * [org.polyfrost.design.ui.components.ModalDialog] that is drawn over the screen it was opened
 * from (its parent), the way the classic modals were drawn over their parent. Navigation back
 * goes through [ScreenPopupHost.closeTo], so the classic parent redirect (the hidden list behind
 * the native Waypoints window) and nested popup stacks keep working.
 *
 * [behind] is the screen that was showing when the dialog was created; see [ParentBackdrop].
 */
internal abstract class OneClientDialogScreen(
    windowTitle: String,
    protected val classicParent: Screen?,
    private val behind: Screen? = ClientScreenCompat.screen(Minecraft.getInstance()),
) : OneClientHostScreen(windowTitle, behind ?: classicParent) {
    private val backdrop = ParentBackdrop(behind, this)

    override val pausesGame: Boolean get() = false

    /**
     * Over a parent window, blur the game the way that window does. The window's translucent
     * panel shows the blurred copy of the game that this blur makes; without it the panel showed
     * the sharp game world through it, so the dialog looked like it sat over the world.
     */
    override val blurBackground: Boolean get() = when {
        !overParent -> false
        behind == null -> true
        else -> backdrop.parentBlurs()
    }
    override val dimBackground: Boolean get() = behind == null || !overParent

    /**
     * False for prompts that classic opens as their own screen (Set Value, range input): those show
     * the dimmed game world, not the window they came from. Navigation still returns to [behind].
     */
    protected open val overParent: Boolean get() = true

    /** Keeps the parent's blur at its full strength instead of fading it in again for the dialog. */
    override fun blurAlpha(): Float =
        if (overParent) backdrop.parentBlurAlpha() ?: super.blurAlpha() else super.blurAlpha()
    override val panoramaBackground: Boolean get() = false

    /** Draws the parent window behind the dialog (the dialog's own scrim dims it). */
    override fun gameUnderlay(): ((GameGraphics) -> Unit)? = if (overParent) backdrop.underlay() else null

    /** Navigates back exactly like the classic modal's `closeToParent()`. */
    protected fun closeToParent() {
        ScreenPopupHost.closeTo(behind ?: classicParent)
    }

    /** The screen currently shown, for the "did the callback navigate away" check. */
    protected fun currentScreen(): Screen? = ClientScreenCompat.screen(Minecraft.getInstance())

    /** Escape action; classic modals close to their parent without calling any callback. */
    protected open fun onEscape() = closeToParent()

    /** Enter pressed (before Compose sees it); true when consumed. */
    protected open fun onEnter(): Boolean = false

    override fun handleKeyPressed(key: Int, modifiers: Int): Boolean {
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            onEscape()
            return true
        }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) return onEnter()
        return super.handleKeyPressed(key, modifiers)
    }

    override fun init() {
        super.init()
        backdrop.release()
    }

    @Composable
    override fun Content() {
        Box(Modifier.fillMaxSize()) { Dialog() }
    }

    /** The dialog itself, usually a single ModalDialog. */
    @Composable
    abstract fun Dialog()
}

/**
 * Draws the screen a native window or dialog was opened over behind it. A Compose parent only
 * keeps its scene and keeps rendering while it is "covered" by the new screen, which the
 * Compose host does when its private `pendingCover` names that screen before the screen
 * change; this sets it on creation and clears it once the new screen is showing. Parents that
 * are not Compose screens are simply rendered. Any failure only means no parent is drawn.
 */
internal class ParentBackdrop(private val behind: Screen?, private val owner: Screen) {
    private var failed = false

    init {
        val screen = behind
        if (screen != null) runCatching { if (covers(screen)) field?.set(screen, owner) }
    }

    fun release() {
        val screen = behind ?: return
        runCatching { if (covers(screen) && field?.get(screen) === owner) field?.set(screen, null) }
    }

    fun underlay(): ((GameGraphics) -> Unit)? = behind?.takeIf { !failed }?.let { parent ->
        { graphics ->
            try {
                drawBackdropWindow { drawAsShown(parent) { GuiCompat.renderScreen(parent, graphics, -99999, -99999, 0f) } }
            } catch (failure: RuntimeException) {
                failed = true
                LoggerFactory.getLogger("wwaypoints").warn("Could not draw the parent window behind a dialog", failure)
            }
        }
    }

    /**
     * The OneClient settings window draws nothing unless it is the game's current screen, so a
     * dialog opened from it (the Data page resets, Restore) showed only the game world. It is
     * shown as the current screen for just this draw, then the dialog is put back.
     */
    private inline fun drawAsShown(parent: Screen, draw: () -> Unit) {
        val client = Minecraft.getInstance()
        val shown = ClientScreenCompat.screen(client)
        if (shown === parent || parent.javaClass.name != ONECLIENT_WINDOW) return draw()
        ClientScreenCompat.setCurrent(client, parent)
        try {
            draw()
        } finally {
            if (ClientScreenCompat.screen(client) === parent) ClientScreenCompat.setCurrent(client, shown)
        }
    }

    /** Whether the parent window blurs the game behind it (OneClient's background blur setting). */
    fun parentBlurs(): Boolean =
        (behind as? OneConfigComposeScreen)?.blurBackground ?: ((parentBlurAlpha() ?: 0f) > 0f)

    /** The parent window's current blur strength, or null when it cannot be read. */
    fun parentBlurAlpha(): Float? {
        val parent = behind ?: return null
        if (!covers(parent)) return null
        return runCatching { blurAlpha?.invoke(parent) as Float }.getOrNull()
    }

    private fun covers(screen: Screen): Boolean = field?.declaringClass?.isInstance(screen) == true

    private companion object {
        /** OneClient's own settings window (internal to OneConfig, so matched by name). */
        const val ONECLIENT_WINDOW = "org.polyfrost.oneconfig.internal.ui.compose.impls.OneConfigUIScreen"

        val composeScreen by lazy {
            runCatching { Class.forName("org.polyfrost.compose.minecraft.screen.ComposeScreen") }.getOrNull()
        }

        val field by lazy {
            runCatching { composeScreen!!.getDeclaredField("pendingCover").apply { isAccessible = true } }.getOrNull()
        }

        /**
         * A Compose window's own (protected) blur strength, already faded in while it was open.
         * Declared on the base Compose screen so OneClient's settings window answers too.
         */
        val blurAlpha by lazy {
            runCatching { composeScreen!!.getDeclaredMethod("blurAlpha").apply { isAccessible = true } }.getOrNull()
        }
    }
}

/** Reads a (possibly private or inherited) field of a classic screen; null when it is missing. */
@Suppress("UNCHECKED_CAST")
internal fun <T> Any.classicField(name: String): T? {
    var type: Class<*>? = javaClass
    while (type != null) {
        try {
            return type.getDeclaredField(name).apply { isAccessible = true }.get(this) as T?
        } catch (_: NoSuchFieldException) {
            type = type.superclass
        }
    }
    return null
}
