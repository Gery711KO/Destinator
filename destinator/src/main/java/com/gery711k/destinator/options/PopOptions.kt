package com.gery711k.destinator.options

import androidx.navigation3.runtime.NavKey

/**
 * Options configured when pushing a destination to define pop-up behavior when popped.
 *
 * @property popTo The [NavKey] to pop back to when this entry is popped.
 * @property inclusive Whether the [popTo] destination itself should also be popped.
 */
data class PopOptions(
    val popTo: NavKey,
    val inclusive: Boolean = false
)
