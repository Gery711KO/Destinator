package com.gery711k.destinator

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.navigation3.runtime.NavKey
import com.gery711k.destinator.internal.DefaultDestinator

/**
 * Creates and remembers a [Destinator] instance that automatically preserves its backstack
 * across configuration changes and process death.
 *
 * @param startDestination The initial [NavKey] to be placed on the backstack.
 * @param registry The [Destinator.Registry] containing registered installers, deep link matchers, and interceptors.
 */
@Composable
fun rememberDestinator(
    startDestination: NavKey,
    registry: Destinator.Registry,
): Destinator {
    val scope = rememberCoroutineScope()

    return rememberSaveable(
        startDestination,
        registry,
        saver = DefaultDestinator.saver(
            startDestination = startDestination,
            interceptorRegistry = registry.interceptorRegistry,
            coroutineScope = scope
        )
    ) {
        DefaultDestinator(
            startDestination = startDestination,
            interceptorRegistry = registry.interceptorRegistry,
            coroutineScope = scope
        )
    }
}
