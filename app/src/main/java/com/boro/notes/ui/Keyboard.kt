package com.boro.notes.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

/** How long the keyboard has to stay put before a field is lifted (it slides in over ~250 ms). */
private const val KEYBOARD_SETTLE_MS = 80L

/**
 * The app's one rule for typing: a focused field sits just above the keyboard.
 *
 * Screens shrink above the keyboard (`imePadding`, set once in [BoroRoot] and on full-screen
 * dialogs). That alone isn't enough: a field focuses before the keyboard slides up, so the scroll
 * to it happens while it is still on screen and the keyboard then covers it. This waits for the
 * keyboard to settle and scrolls the field (plus a small [gap]) into view again, through every
 * scrolling parent. Fields taller than [maxLift] (long notes) are left alone: lifting the whole
 * field would scroll its top into view, away from the cursor, which keeps itself on screen.
 *
 * Put it on the field itself, or on the row holding a field and its buttons so they lift together.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.liftAboveKeyboard(gap: Dp = 12.dp, maxLift: Dp = 200.dp): Modifier = composed {
    val requester = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    LaunchedEffect(focused) {
        if (!focused) return@LaunchedEffect
        snapshotFlow { ime.getBottom(density) }.collectLatest { bottom ->
            if (bottom == 0) return@collectLatest
            delay(KEYBOARD_SETTLE_MS)
            val h = size.height.toFloat()
            if (h > with(density) { maxLift.toPx() }) return@collectLatest
            val gapPx = with(density) { gap.toPx() }
            runCatching { requester.bringIntoView(Rect(0f, 0f, size.width.toFloat(), h + gapPx)) }
        }
    }
    this
        .bringIntoViewRequester(requester)
        .onSizeChanged { size = it }
        .onFocusChanged { focused = it.hasFocus }
}

/**
 * True while the keyboard takes up space on screen. Reads its height rather than `isImeVisible`,
 * which reports true before any insets arrive (e.g. in layout tests).
 */
@Composable
internal fun keyboardUp(): Boolean = WindowInsets.ime.getBottom(LocalDensity.current) > 0

/** The keyboard's height right now, in px; read inside a snapshotFlow to follow it. */
@Composable
internal fun rememberKeyboardHeight(): () -> Int {
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    return remember(ime, density) { { ime.getBottom(density) } }
}
