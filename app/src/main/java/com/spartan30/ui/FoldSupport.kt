package com.spartan30.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowLayoutInfo

/**
 * What the app needs to know about a foldable's hinge (e.g. Galaxy Z Fold inner screen).
 * Bounds are in window pixels.
 */
@Immutable
data class FoldState(
    /** Half-opened like a book with a vertical hinge: split panes on either side. */
    val bookHingeLeftPx: Int? = null,
    val bookHingeRightPx: Int? = null,
    /** Half-opened like a laptop (horizontal hinge): content on top, controls below. */
    val tabletopHingeTopPx: Int? = null,
    val tabletopHingeBottomPx: Int? = null,
) {
    val isBook: Boolean get() = bookHingeLeftPx != null
    val isTabletop: Boolean get() = tabletopHingeTopPx != null

    companion object {
        fun from(info: WindowLayoutInfo?): FoldState {
            val fold = info?.displayFeatures?.filterIsInstance<FoldingFeature>()?.firstOrNull() ?: return FoldState()
            val separating = fold.isSeparating || fold.state == FoldingFeature.State.HALF_OPENED
            if (!separating) return FoldState()
            return if (fold.orientation == FoldingFeature.Orientation.VERTICAL) {
                FoldState(bookHingeLeftPx = fold.bounds.left, bookHingeRightPx = fold.bounds.right)
            } else {
                FoldState(tabletopHingeTopPx = fold.bounds.top, tabletopHingeBottomPx = fold.bounds.bottom)
            }
        }
    }
}

val LocalFoldState = staticCompositionLocalOf { FoldState() }

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Sets FLAG_KEEP_SCREEN_ON on the window while this composable is in composition. */
@Composable
fun KeepScreenOn() {
    val activity = LocalContext.current.findActivity()
    DisposableEffect(activity) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }
}
