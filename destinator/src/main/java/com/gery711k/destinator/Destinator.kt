package com.gery711k.destinator

import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.deeplink.DeepLinkMatcher
import com.gery711k.destinator.deeplink.DeeplinkRegistry
import com.gery711k.destinator.deeplink.DeeplinkResolver
import com.gery711k.destinator.entry.NavEntryInstaller
import com.gery711k.destinator.interceptor.NavigationInterceptor
import com.gery711k.destinator.interceptor.NavigationInterceptorRegistry
import com.gery711k.destinator.observer.DestinatorObserver
import com.gery711k.destinator.options.PopOptions

/**
 * Interface defining the navigation operations and state management for the application.
 *
 * It manages a backstack of [NavKey]s and provides methods for forward and backward navigation.
 * Navigation operations seamlessly support automatic interception via [NavigationInterceptor].
 */
@Stable
interface Destinator {

    /**
     * The current stack of navigation keys representing the history of screens.
     * The last element in the list represents the currently active screen.
     */
    val backStack: List<NavKey>

    /**
     * Represents the key of the screen currently at the top of the [backStack].
     */
    val currentDestination: NavKey

    /**
     * Navigates to a new destination by adding the provided [NavKey] to the backstack.
     * The navigation only occurs if the current state allows navigation (e.g., the current screen is loaded).
     *
     * If a [NavigationInterceptor] is registered for [destination], navigation will evaluate
     * the interceptor before executing the push.
     *
     * @param destination The key representing the destination screen to navigate to.
     * @param singleTop If true the same screen can only be on top once. Otherwise, there can be multiple
     * instances of the same screen on top of the backstack.
     * @param popOptions Sets the [PopOptions] for [destination] that is used when calling [Destinator.pop].
     * @return `false` if the call was dropped, because the current state doesn't allow navigation or another
     * interceptor is running. For an intercepted [destination], `true` only means that its interceptor was
     * started, which can still block or redirect the navigation.
     */
    fun push(
        destination: NavKey,
        singleTop: Boolean = true,
        popOptions: PopOptions? = null
    ): Boolean

    /**
     * Navigates one step back in the backstack or to a specific destination.
     *
     * @return `true` if the backstack was successfully modified, `false` if the
     * backstack contains only the start destination or if navigation is currently disabled.
     */
    fun pop(): Boolean

    /**
     * Navigates one step back in the backstack or to a specific destination.
     *
     * @param toDestination The optional [NavKey] to navigate back to. If provided, the backstack is
     * popped until this destination is reached. If null, only the top entry is removed.
     * @param inclusive Whether to also pop the [toDestination] screen when navigating back.
     * @return `true` if the backstack was successfully modified, `false` if the
     * backstack contains only the start destination or if navigation is currently disabled.
     */
    fun pop(
        toDestination: NavKey,
        inclusive: Boolean = false,
    ): Boolean

    /**
     * Replaces the current screen at the top of the backstack [with] the provided [NavKey].
     *
     * This operation removes the last entry and adds the new one, ensuring the backstack
     * size remains the same.
     *
     * If a [NavigationInterceptor] is registered for [with], navigation will evaluate
     * the interceptor before replacing the top entry.
     *
     * @param with The key representing the new destination screen.
     * @return `false` if the call was dropped, with the same rules as [push].
     */
    fun replaceTop(with: NavKey): Boolean

    /**
     * Resets the entire navigation stack and puts [destination] on top in order.
     *
     * If a [NavigationInterceptor] is registered for the top destination key, navigation
     * will evaluate the interceptor before updating the stack.
     *
     * @param destination screen or list of screens to put on the navigation stack.
     * @throws IllegalArgumentException if any destination other than the last one is registered as a modal bottom sheet,
     * or if resetting to a bottom sheet destination without at least one underlying screen.
     */
    fun resetTo(vararg destination: NavKey)

    /**
     * Executes a pending redirection flow if one was saved by a [NavigationInterceptor].
     *
     * Opens the original target destination saved during interception. The current destination is removed
     * if it was opened with `removeFromBackstackAfterCompleted = true`.
     *
     * For example, if navigation to `DashboardDestination` was intercepted and redirected to `LoginDestination`
     * calling `redirect()` from `LoginDestination` after successful login will resume navigation to
     * `DashboardDestination`. The interceptor is evaluated again: if it still redirects to `LoginDestination`
     * or blocks the navigation, `LoginDestination` stays open.
     *
     * @return `true` if a pending redirection existed and its interceptors were started, `false` if there was
     * none or another interceptor is running.
     */
    fun redirect(): Boolean


    /**
     * Executes a batch of direct backstack modifications within the provided [block].
     *
     * This allows adding, removing, or replacing screens in the backstack atomically
     * using the [BackStackMutationScope] DSL.
     *
     * @param block The lambda block defining the backstack mutations using [BackStackMutationScope].
     */
    fun mutate(block: BackStackMutationScope.() -> Unit)

    /**
     * Processes the [DeepLinkMatcher.MatchResult] from the [DeeplinkResolver].
     *
     * @param matchResult The result of [DeeplinkResolver.resolve].
     * @param clearStack Specifies if the stack should be cleared before applying the deeplink
     * result to the backstack.
     */
    fun processDeeplinkResult(matchResult: DeepLinkMatcher.MatchResult<NavKey>, clearStack: Boolean)

    /**
     * Returns whether navigation is allowed on [currentDestination] or not.
     */
    fun isNavigationAllowed(): State<Boolean>

    /**
     * A scope providing operations to mutate the navigation backstack directly.
     *
     * ## Warning!
     *
     * Mutations from here doesn't get intercepted, so any change on the backstack from here
     * will bypass the interceptors.
     *
     * Used within [Destinator.mutate] to perform batch additions, removals, and replacements of screens.
     */
    interface BackStackMutationScope {


        /**
         * Adds one or more [NavKey] screens to the backstack.
         *
         * @param screen The [NavKey] screens to add.
         */
        fun add(vararg screen: NavKey)

        /**
         * Removes the specified [screen] from the backstack.
         *
         * If multiple instances of the screen exist in the backstack, the last occurrence is removed.
         *
         * @param screen The [NavKey] of the screen to remove.
         * @return `true` if the screen was found and successfully removed, `false` otherwise.
         */
        fun remove(screen: NavKey): Boolean

        /**
         * Replaces an existing [screen] in the backstack with a new [with] screen.
         *
         * If multiple instances of [screen] exist in the backstack, the last occurrence is replaced.
         *
         * @param screen The [NavKey] of the screen to be replaced.
         * @param with The [NavKey] of the new screen.
         * @return `true` if the screen was found and successfully replaced, `false` otherwise.
         */
        fun replace(screen: NavKey, with: NavKey): Boolean
    }

    /**
     * A registry class that serves as a central collection point for all [NavEntryInstaller] instances,
     * deep link matchers, and navigation interceptors.
     *
     * This class can be managed as a singleton by dependency injection (e.g. Koin, Hilt) or instantiated manually,
     * aggregating all registered navigation entries, allowing the navigation system to dynamically
     * discover routes, deep links, and interceptors.
     *
     * @property navEntryInstallers The list of all registered navigation modules and their configurations.
     * @property deeplinkRegistry Central deep link matcher registry.
     * @property interceptorRegistry Central navigation interceptor registry.
     */
    class Registry(
        val navEntryInstallers: List<NavEntryInstaller>,
        val observers: List<DestinatorObserver> = emptyList()
    ) {

        val deeplinkRegistry: DeeplinkRegistry = DeeplinkRegistry()
        val interceptorRegistry: NavigationInterceptorRegistry = NavigationInterceptorRegistry()

        init {
            navEntryInstallers.forEach { installer ->
                installer.register(this)
            }
        }
    }

    companion object
}
