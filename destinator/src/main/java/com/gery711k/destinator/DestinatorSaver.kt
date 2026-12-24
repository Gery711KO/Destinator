package com.gery711k.destinator

import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.navigation3.runtime.NavKey
import com.gery711k.destinator.internal.DefaultDestinator

/**
 * Creates and remembers a [Destinator] instance that automatically preserves its backstack
 * across configuration changes and process death.
 *
 * @param startDestination The initial [NavKey] to be placed on the backstack.
 */
@Composable
fun rememberDestinator(startDestination: NavKey): Destinator {
    return rememberSaveable(
        startDestination,
        saver = DefaultDestinator.saver(startDestination)
    ) {
        Destinator.create(startDestination)
    }
}
