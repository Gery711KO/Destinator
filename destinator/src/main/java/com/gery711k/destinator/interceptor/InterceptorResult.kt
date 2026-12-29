package com.gery711k.destinator.interceptor

import androidx.navigation3.runtime.NavKey
import com.gery711k.destinator.Destinator

/**
 * Result returned by a [NavigationInterceptor] when evaluating a navigation target.
 */
sealed interface InterceptorResult {

    /**
     * Allows navigation to the target destination to proceed normally.
     */
    data object Proceed : InterceptorResult

    /**
     * Redirects navigation to [destination] instead of the original target destination.
     *
     * @property destination The fallback target destination to navigate to.
     * @property removeFromBackstackAfterCompleted If `true`, removes the [destination] from the backstack after [Destinator.redirect]
     * otherwise leaves it on the backstack.
     */
    data class Redirect(
        val destination: NavKey,
        val removeFromBackstackAfterCompleted: Boolean,
    ) : InterceptorResult

    /**
     * Blocks the navigation target entirely, leaving the backstack unchanged.
     */
    data object Block : InterceptorResult
}
