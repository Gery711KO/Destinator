package com.gery711k.destinator

import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.compositionLocalWithComputedDefaultOf

val LocalSharedTransitionScope = compositionLocalWithComputedDefaultOf<SharedTransitionScope> {
    error("SharedTransitionScope is not provided yet.")
}
