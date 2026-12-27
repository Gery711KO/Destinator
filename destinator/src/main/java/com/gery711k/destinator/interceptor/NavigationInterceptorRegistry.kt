package com.gery711k.destinator.interceptor

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.navigation3.runtime.NavKey
import timber.log.Timber
import kotlin.reflect.KClass

/**
 * Registry that holds and manages [NavigationInterceptor] instances mapped to specific [NavKey] destination classes.
 */
class NavigationInterceptorRegistry {

    /**
     * Observable state indicating whether any navigation interceptor is currently evaluating.
     */
    internal var isIntercepting by mutableStateOf(false)

    private val interceptors = mutableMapOf<KClass<out NavKey>, NavigationInterceptor>()

    /**
     * Registers a navigation interceptor for a specific destination key class.
     *
     * @param destination The [KClass] of the destination [NavKey] to intercept.
     * @param interceptor The [NavigationInterceptor] to execute when navigating to [destination].
     */
    fun <T : NavKey> register(
        destination: KClass<T>,
        interceptor: NavigationInterceptor?
    ) {
        interceptors[destination] = (interceptor ?: DefaultInterceptor())
    }

    /**
     * Checks whether an interceptor is registered for the given target destination key.
     *
     * @param target The [NavKey] destination to check.
     * @return `true` if an interceptor exists for the target, `false` otherwise.
     */
    fun shouldIntercept(target: NavKey): Boolean {
        return interceptors[target::class].let {
            it != null && it !is DefaultInterceptor
        }
    }

    /**
     * Executes the registered interceptor for the given target destination, if any.
     *
     * @param target The [NavKey] destination being navigated to.
     * @return The [InterceptorResult] returned by the interceptor, or [InterceptorResult.Proceed] if none is registered.
     */
    suspend fun intercept(target: NavKey): InterceptorResult {
        Timber.tag("Navigation").d("Intercepting: $target")

        isIntercepting = true
        return try {
            interceptors[target::class]?.intercept() ?: InterceptorResult.Proceed
        } finally {
            isIntercepting = false
        }
    }

    private class DefaultInterceptor: NavigationInterceptor {

        override suspend fun intercept(): InterceptorResult {
            return InterceptorResult.Proceed
        }
    }
}