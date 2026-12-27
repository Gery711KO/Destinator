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
     * @property cleanStack If `true`, clears the current backstack before navigating to [destination].
     * @property saveForResume If `true`, creates a redirection flow where completing [destination]
     * can resume navigation to the original target destination by calling [Destinator.redirect].
     */
    data class Redirect(
        val destination: NavKey,
        val cleanStack: Boolean = false,
        val saveForResume: Boolean = true
    ) : InterceptorResult

    /**
     * Blocks the navigation target entirely, leaving the backstack unchanged.
     */
    data object Block : InterceptorResult
}
