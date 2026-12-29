package com.gery711k.destinator

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.deeplink.DeepLinkMatcher
import androidx.navigation3.runtime.get
import androidx.navigation3.runtime.metadata
import androidx.navigation3.scene.Scene
import androidx.navigation3.ui.NavDisplay
import com.gery711k.destinator.entry.NavEntryInstaller
import com.gery711k.destinator.entry.NavEntryScope
import com.gery711k.destinator.interceptor.NavigationInterceptor
import com.gery711k.destinator.internal.registry.NavEntryInstallerImpl
import com.gery711k.destinator.strategy.BottomSheetSceneStrategy
import com.gery711k.destinator.strategy.BottomSheetSceneStrategy.Companion.BottomSheetKey
import com.gery711k.destinator.transition.Transition
import kotlin.reflect.KClass

/**
 * Creates a [NavEntryInstaller] for the reified navigation key type [T].
 *
 * @param T The type of [NavKey] representing the destination.
 * @param intercept Optional [NavigationInterceptor] to execute when navigating to destination [T].
 * @param deeplinkMatcher Optional array of [DeepLinkMatcher] instances to match deep link requests to destination [T].
 * @param metadata Optional builder block to configure additional navigation metadata.
 * @param content The composable content to render for destination [T].
 * Inside the content block, `this` is [NavEntryScope].
 */
inline fun <reified T : NavKey> Destinator.Companion.navEntryInstaller(
    intercept: NavigationInterceptor? = null,
    vararg deeplinkMatcher: DeepLinkMatcher<NavKey, *> = emptyArray(),
    noinline metadata: (T) -> Map<String, Any> = { emptyMap() },
    noinline content: @Composable NavEntryScope.(T) -> Unit
) = navEntryInstaller(
    clazz = T::class,
    intercept = intercept,
    deeplinkMatcher = deeplinkMatcher,
    metadata = metadata,
    content = content
)

/**
 * Creates a [NavEntryInstaller] for the specified navigation key class [clazz].
 *
 * @param T The type of [NavKey] representing the destination.
 * @param clazz The [KClass] of the navigation key.
 * @param intercept Optional [NavigationInterceptor] to execute when navigating to destination [T].
 * @param deeplinkMatcher Optional array of [DeepLinkMatcher] instances to match deep link requests to destination [T].
 * @param metadata Optional builder block to configure additional navigation metadata.
 * @param content The composable content to render for destination [T].
 * Inside the content block, `this` is [NavEntryScope].
 */
fun <T : NavKey> Destinator.Companion.navEntryInstaller(
    clazz: KClass<T>,
    intercept: NavigationInterceptor?,
    vararg deeplinkMatcher: DeepLinkMatcher<NavKey, *> = emptyArray(),
    metadata: (T) -> Map<String, Any> = { emptyMap() },
    content: @Composable NavEntryScope.(T) -> Unit
): NavEntryInstaller {
    return NavEntryInstallerImpl(
        clazz = clazz,
        interceptor = intercept,
        deeplinkMatchers = deeplinkMatcher.toList(),
        metadata = metadata,
        content = content
    )
}

/**
 * Creates navigation metadata containing transition specs for [DestinatorHost].
 *
 * @param transition The [Transition] implementation providing animations.
 */
@Suppress("UNCHECKED_CAST")
fun Destinator.Companion.transition(transition: Transition) = metadata {
    put(NavDisplay.PopTransitionKey) {
        transition.popTransition(this as AnimatedContentTransitionScope<Scene<NavKey>>)
    }
    put(NavDisplay.TransitionKey) {
        transition.transition(this as AnimatedContentTransitionScope<Scene<NavKey>>)
    }
    put(NavDisplay.PredictivePopTransitionKey) {
        transition.predictivePopTransition(
            navigationEvent = it,
            scope = this as AnimatedContentTransitionScope<Scene<NavKey>>
        )
    }
}

/**
 * Checks whether the given navigation [key] is registered as a modal bottom sheet destination
 * in this [Destinator.Registry].
 */
@Suppress("UNCHECKED_CAST")
fun Destinator.Registry.isBottomSheet(key: NavKey): Boolean {
    val installer = navEntryInstallers.find {
        it is NavEntryInstallerImpl<*> && it.clazz == key::class
    } as? NavEntryInstallerImpl<NavKey> ?: return false

    val meta = installer.metadata(key)
    return meta[BottomSheetKey] != null
}
