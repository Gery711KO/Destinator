package com.gery711k.destinator.options

import androidx.navigation3.runtime.NavKey

data class PopOptions(
    val popTo: NavKey,
    val inclusive: Boolean = false
)
