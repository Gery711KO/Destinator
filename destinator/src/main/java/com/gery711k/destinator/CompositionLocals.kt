package com.gery711k.destinator

import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.compositionLocalWithComputedDefaultOf

/**
 * CompositionLocal providing access to the [SharedTransitionScope] across destinations
 * for shared element animations inside [DestinatorHost].
 */
val LocalSharedTransitionScope = compositionLocalWithComputedDefaultOf<SharedTransitionScope> {
    error("SharedTransitionScope is not provided yet.")
}
