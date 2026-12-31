package com.gery711k.destinator.entry

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.gery711k.destinator.Destinator
import com.gery711k.destinator.interceptor.NavigationInterceptor

/**
 * Installer interface for registering navigation entries within an [EntryProviderScope].
 */
interface NavEntryInstaller {
    /**
     * Registers deep link matchers and navigation interceptors into the given [registry].
     */
    fun register(registry: Destinator.Registry)

    /**
     * Installs navigation entries into the given [scope].
     *
     * @param navigator The [Destinator] instance controlling navigation operations.
     * @param registry The central [Destinator.Registry] holding installers, deep links, and interceptors.
     * @param scope The [EntryProviderScope] in which entry providers are registered.
     */
    fun install(
        navigator: Destinator,
        registry: Destinator.Registry,
        scope: EntryProviderScope<NavKey>
    )
}

/**
 * Scope that is available inside a [NavEntryInstaller]'s composable content block.
 *
 * @property destinator Navigator used for navigation between screens.
 * @property isNavigationInterceptionInProgress `true` when an asynchronous [NavigationInterceptor]
 * is actively running.
 */
interface NavEntryScope {

    val destinator: Destinator

    /**
     * Observable boolean state indicating whether an asynchronous navigation interceptor is
     * currently evaluating.
     */
    val isNavigationInterceptionInProgress: Boolean
}
