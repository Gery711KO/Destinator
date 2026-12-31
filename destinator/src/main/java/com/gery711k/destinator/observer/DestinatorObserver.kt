package com.gery711k.destinator.observer

import androidx.navigation3.runtime.NavKey
import com.gery711k.destinator.Destinator
import com.gery711k.destinator.interceptor.NavigationInterceptor

/**
 * An observer interface that listens to navigation lifecycle events performed on a [Destinator] instance.
 *
 * Observers are registered centrally within [Destinator.Registry] and automatically receive callbacks whenever navigation state changes,
 * including pushes, pops, replacements, backstack resets, and interceptor redirections or blocks.
 *
 * This is ideal for cross-cutting concerns such as:
 * - Screen view analytics (e.g., Firebase Analytics, Mixpanel, Datadog)
 * - Navigation logging and debugging (e.g., Timber)
 * - Crash report breadcrumbs (e.g., Firebase Crashlytics, Sentry)
 *
 * Example:
 * ```kotlin
 * val analyticsObserver = object : DestinatorObserver {
 *     override fun onPushed(destination: NavKey) {
 *         analytics.logScreenView(destination::class.simpleName)
 *     }
 * }
 *
 * val registry = Destinator.Registry(
 *     navEntryInstallers = listOf(...),
 *     observers = listOf(analyticsObserver)
 * )
 * ```
 */
interface DestinatorObserver {

    /**
     * Called whenever the navigation backstack is modified by any operation (push, pop, replace, reset, mutate).
     *
     * @param backStack The updated list of [NavKey] screens currently on the navigation backstack, in order from bottom to top.
     */
    fun onBackStackChanged(backStack: List<NavKey>) {}

    /**
     * Called when a new destination is successfully pushed onto the navigation backstack.
     *
     * @param destination The [NavKey] of the newly pushed destination screen.
     */
    fun onPushed(destination: NavKey) {}

    /**
     * Called when a destination is popped from the navigation backstack.
     *
     * @param destination The [NavKey] of the screen that became active at the top of the backstack after the pop.
     * @param popped The [NavKey] of the destination screen that was removed from the backstack.
     */
    fun onPopped(destination: NavKey, popped: NavKey) {}

    /**
     * Called when the current top screen on the navigation backstack is replaced with a new destination.
     *
     * @param oldDestination The [NavKey] of the screen that was replaced and removed.
     * @param newDestination The [NavKey] of the new screen that replaced it at the top of the backstack.
     */
    fun onReplaced(oldDestination: NavKey, newDestination: NavKey) {}

    /**
     * Called when the entire navigation backstack is reset to a new sequence of destinations.
     *
     * @param destinations The new list of [NavKey] screens that now form the navigation backstack, in order from bottom to top.
     */
    fun onReset(destinations: List<NavKey>) {}

    /**
     * Called when navigation to a target destination is intercepted by a [NavigationInterceptor]
     * and redirected to a different screen.
     *
     * @param target The original target [NavKey] the user or app attempted to navigate to.
     * @param redirectedTo The [NavKey] of the screen the interceptor redirected navigation to (e.g. a login screen).
     */
    fun onIntercepted(target: NavKey, redirectedTo: NavKey) {}

    /**
     * Called when navigation to a target destination is blocked by a [NavigationInterceptor].
     *
     * @param target The [NavKey] of the destination whose navigation was blocked.
     */
    fun onBlocked(target: NavKey) {}
}
