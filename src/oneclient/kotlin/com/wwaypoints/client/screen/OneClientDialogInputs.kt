package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.function.BiFunction
import java.util.function.Function
import java.util.function.Predicate
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.DialogTitle
import org.polyfrost.design.ui.components.ModalDialog
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.theme.PolyTheme

/**
 * A classic modal's frame as a design-ui dialog: classic width, no click-outside close.
 * [minWidth] keeps the dialog from shrinking below a fixed size; classic widths scale with the
 * GUI scale but design-ui text does not, so long button labels can stop fitting at small scales.
 */
@Composable
internal fun ClassicDialog(
    classicWidth: Int,
    classicMinHeight: Int,
    title: String,
    buttons: (@Composable RowScope.() -> Unit)?,
    onEscape: (() -> Unit)? = null,
    minWidth: Dp = 0.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val width = minOf(maxOf(classicDp(classicWidth), minWidth), (windowDp() - 24.dp).coerceAtLeast(240.dp))
    ModalDialog(
        onDismiss = onEscape ?: {},
        modifier = Modifier.heightIn(min = minOf(classicDp(classicMinHeight), 400.dp)),
        width = width,
        title = { DialogTitle(title) },
        buttons = buttons,
        dismissOnScrim = false,
        dismissOnEscape = onEscape != null,
        content = content,
    )
}

/**
 * Puts the caret in a prompt's text field when it opens, as the classic prompts do. Pass
 * [requester] as the field's focusRequester and add [modifier] to the field's modifier.
 */
internal class OpenFocus {
    val requester = FocusRequester()
    private var focused = false
    val modifier: Modifier = Modifier.onFocusChanged { focused = it.hasFocus }

    /**
     * A dialog's body lives in its own popup layer, which is not ready when the dialog's first
     * effect runs, so a single request found no field and typing did nothing until a click.
     * This asks again on the next frames until the field has focus.
     */
    suspend fun request() {
        repeat(OPEN_FOCUS_FRAMES) {
            if (focused) return
            runCatching { requester.requestFocus() }
            withFrameNanos { }
        }
    }

    private companion object {
        const val OPEN_FOCUS_FRAMES = 20
    }
}

/** An [OpenFocus] that focuses its field when first shown and again whenever [key] changes. */
@Composable
internal fun rememberOpenFocus(key: Any? = Unit): OpenFocus {
    val focus = remember { OpenFocus() }
    LaunchedEffect(key) { focus.request() }
    return focus
}

@Composable
internal fun PromptText(text: String) {
    Text(text, color = PolyTheme.current.textColorSecondary, legacyFormatting = false)
}

@Composable
internal fun ErrorText(text: String?) {
    if (!text.isNullOrBlank()) Text(text, color = PolyTheme.current.error, style = PolyTheme.typography.small, legacyFormatting = false)
}

/** Classic [StyledConfirmPopupScreen]: message, Cancel, and a danger-styled confirm button. */
internal class OneClientConfirmDialog(
    private val classic: StyledConfirmPopupScreen,
) : OneClientDialogScreen(classic.title.string, classic.classicField<Screen>("parent")) {
    private val message: Component = classic.classicField("message") ?: Component.empty()
    private val callback: java.util.function.Consumer<Boolean>? = classic.classicField("callback")
    private val confirmLabel: Component = classic.classicField("confirmLabel") ?: Component.literal("Confirm")
    private val cancelLabel: Component = classic.classicField("cancelLabel") ?: Component.literal("Cancel")

    /** Same as classic `finish`: run the callback, close only if it did not navigate itself. */
    private fun finish(confirmed: Boolean) {
        val before = currentScreen()
        callback?.accept(confirmed)
        if (currentScreen() === before) closeToParent()
    }

    override fun onEnter(): Boolean {
        finish(true)
        return true
    }

    @Composable
    override fun Dialog() {
        ClassicDialog(
            360, 150, classic.title.string,
            buttons = {
                TextButton(cancelLabel.string, { finish(false) })
                TextButton(confirmLabel.string, { finish(true) }, style = ControlStyle.DangerFilled)
            },
        ) {
            Text(message.string, color = PolyTheme.current.textColorSecondary, legacyFormatting = false)
        }
    }
}

/** Classic [NumericInputScreen]: one filtered field with live validation, OK / Reset / Cancel. */
internal class OneClientNumericDialog(
    private val classic: NumericInputScreen,
) : OneClientDialogScreen(classic.title.string, classic.classicField<Screen>("parent")) {
    override val overParent: Boolean get() = false
    private val prompt: Component = classic.classicField("prompt") ?: Component.literal("Value")
    private val initialValue: String = classic.classicField("initialValue") ?: ""
    private val defaultValue: String = classic.classicField("defaultValue") ?: ""
    private val allowBlank: Boolean = classic.classicField("allowBlank") ?: false
    private val filter: Predicate<String>? = classic.classicField("filter")
    private val liveValidate: Function<String, String>? = classic.classicField("liveValidate")
    private val onApply: Function<String, String>? = classic.classicField("onApply")

    private var value by mutableStateOf(initialValue)
    private var applyError by mutableStateOf<String?>(null)

    private fun liveError(raw: String): String? {
        val s = raw.trim()
        val err = if (s.isEmpty() && !allowBlank) "Enter a value." else liveValidate?.apply(s)
        return err?.takeIf { it.isNotBlank() }
    }

    /** Classic `apply`: validate, call the callback, close on success, else show its error. */
    private fun apply(raw: String) {
        if (liveError(raw) != null) return
        val err = onApply?.apply(raw.trim())
        if (err.isNullOrBlank()) closeToParent() else applyError = err
    }

    override fun onEnter(): Boolean {
        apply(value)
        return true
    }

    @Composable
    override fun Dialog() {
        val live = liveError(value)
        val focus = rememberOpenFocus()
        ClassicDialog(
            360, 152, classic.title.string,
            buttons = {
                TextButton("OK", { apply(value) }, style = ControlStyle.Primary, enabled = applyError != null || live == null)
                TextButton("Reset", {
                    value = defaultValue
                    applyError = null
                    apply(defaultValue)
                })
                TextButton("Cancel", ::closeToParent)
            },
        ) {
            PromptText(prompt.string)
            TextField(
                value,
                { next ->
                    if (filter == null || filter.test(next)) {
                        value = next
                        applyError = null
                    }
                },
                Modifier.fillMaxWidth().then(focus.modifier),
                invalid = (applyError ?: live) != null,
                label = prompt.string,
                focusRequester = focus.requester,
                onSubmit = { apply(value) },
            )
            ErrorText(applyError ?: live)
        }
    }
}

/** Classic [RangeInputScreen]: start and end fields with joint validation, OK / Reset / Cancel. */
internal class OneClientRangeDialog(
    private val classic: RangeInputScreen,
) : OneClientDialogScreen(classic.title.string, classic.classicField<Screen>("parent")) {
    override val overParent: Boolean get() = false
    private val startPrompt: Component = classic.classicField("startPrompt") ?: Component.literal("Start")
    private val endPrompt: Component = classic.classicField("endPrompt") ?: Component.literal("End")
    private val defaultStart: String = classic.classicField("defaultStart") ?: ""
    private val defaultEnd: String = classic.classicField("defaultEnd") ?: ""
    private val filter: Predicate<String>? = classic.classicField("filter")
    private val liveValidate: BiFunction<String, String, String>? = classic.classicField("liveValidate")
    private val onApply: BiFunction<String, String, String>? = classic.classicField("onApply")

    private var start by mutableStateOf(classic.classicField<String>("initialStart") ?: "")
    private var end by mutableStateOf(classic.classicField<String>("initialEnd") ?: "")
    private var applyError by mutableStateOf<String?>(null)

    private fun liveError(a: String, b: String): String? {
        val s = a.trim()
        val e = b.trim()
        val err = if (s.isEmpty() || e.isEmpty()) "Enter a value." else liveValidate?.apply(s, e)
        return err?.takeIf { it.isNotBlank() }
    }

    private fun apply(a: String, b: String) {
        if (liveError(a, b) != null) return
        val err = onApply?.apply(a.trim(), b.trim())
        if (err.isNullOrBlank()) closeToParent() else applyError = err
    }

    override fun onEnter(): Boolean {
        apply(start, end)
        return true
    }

    @Composable
    override fun Dialog() {
        val live = liveError(start, end)
        val focus = rememberOpenFocus()
        val change = { setter: (String) -> Unit ->
            { next: String ->
                if (filter == null || filter.test(next)) {
                    setter(next)
                    applyError = null
                }
            }
        }
        ClassicDialog(
            360, 196, classic.title.string,
            buttons = {
                TextButton("OK", { apply(start, end) }, style = ControlStyle.Primary, enabled = applyError != null || live == null)
                TextButton("Reset", {
                    start = defaultStart
                    end = defaultEnd
                    applyError = null
                    apply(defaultStart, defaultEnd)
                })
                TextButton("Cancel", ::closeToParent)
            },
        ) {
            PromptText(startPrompt.string)
            TextField(
                start, change { start = it }, Modifier.fillMaxWidth().then(focus.modifier),
                invalid = (applyError ?: live) != null, label = startPrompt.string,
                focusRequester = focus.requester, onSubmit = { apply(start, end) },
            )
            PromptText(endPrompt.string)
            TextField(
                end, change { end = it }, Modifier.fillMaxWidth(),
                invalid = (applyError ?: live) != null, label = endPrompt.string,
                onSubmit = { apply(start, end) },
            )
            ErrorText(applyError ?: live)
        }
    }
}

/** Classic [SimpleNameInputScreen]: a 64-character text value with Confirm / Cancel. */
internal class OneClientNameDialog(
    private val classic: SimpleNameInputScreen,
) : OneClientDialogScreen(classic.title.string, classic.classicField<Screen>("parent")) {
    private val prompt: String = classic.classicField("prompt") ?: classic.title.string
    private val onConfirm: java.util.function.Consumer<String>? = classic.classicField("onConfirm")
    private var value by mutableStateOf(classic.classicField<String>("initialValue") ?: "")

    private fun confirm() {
        val consumer = onConfirm
        if (consumer != null) consumer.accept(value) else closeToParent()
    }

    override fun onEnter(): Boolean {
        confirm()
        return true
    }

    @Composable
    override fun Dialog() {
        val focus = rememberOpenFocus()
        ClassicDialog(
            280, 92, prompt,
            buttons = {
                TextButton("Cancel", ::closeToParent)
                TextButton("Confirm", ::confirm, style = ControlStyle.Primary)
            },
        ) {
            TextField(
                value, { value = it.take(64) }, Modifier.fillMaxWidth().then(focus.modifier),
                label = prompt, maxLength = 64, focusRequester = focus.requester, onSubmit = ::confirm,
            )
        }
    }
}
