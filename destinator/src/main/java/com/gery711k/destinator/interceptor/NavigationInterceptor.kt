package com.gery711k.destinator.interceptor

import com.gery711k.destinator.Destinator

/**
 * Interface defining a suspending navigation interceptor.
 *
 * Implementations inspect or validate conditions before navigation operations
 * (such as [Destinator.push], [Destinator.replaceTop],or [Destinator.resetTo]) to a target
 * destination take place.
 *
 * Interceptors can perform asynchronous work such as checking session validity or loading user
 * profile details before returning an [InterceptorResult].
 *
 * Example usage:
 * ```kotlin
 * NavigationInterceptor {
 *     delay(2.seconds) // Simulate async session or auth check
 *     InterceptorResult.Redirect(
 *         destination = LoginDestination,
 *         removeFromBackstackAfterCompleted = true
 *     )
 * }
 * ```
 */
fun interface NavigationInterceptor {

    /**
     * Intercepts a navigation attempt to the target destination.
     *
     * @return An [InterceptorResult] indicating whether to [InterceptorResult.Proceed],
     * [InterceptorResult.Redirect], or [InterceptorResult.Block].
     */
    suspend fun intercept(): InterceptorResult
}
