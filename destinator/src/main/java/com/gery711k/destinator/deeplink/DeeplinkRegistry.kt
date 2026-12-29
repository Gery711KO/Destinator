package com.gery711k.destinator.deeplink

import androidx.compose.runtime.Stable
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.deeplink.DeepLinkMatcher
import androidx.navigation3.runtime.deeplink.DeepLinkRequest

/**
 * Central registry managing deep link matchers ([DeepLinkMatcher]) for deep link resolution.
 */
@Stable
class DeeplinkRegistry {

    private val matchers = mutableListOf<DeepLinkMatcher<NavKey, *>>()

    /**
     * Finds the best matching [NavKey] for the given [deeplink] request.
     *
     * @param deeplink The [DeepLinkRequest] to match against registered matchers.
     * @return The best matching [NavKey] or `null` if no matcher matches the request.
     */
    fun find(deeplink: DeepLinkRequest) = matchers.mapNotNull { matcher ->
        matcher.match(deeplink)
    }.maxOrNull()

    /**
     * Registers one or more deep link matchers.
     *
     * @param matcher One or more [DeepLinkMatcher] instances to add to the registry.
     */
    fun register(vararg matcher: DeepLinkMatcher<NavKey, *>) {
        matcher.forEach { m ->
            if (m !in matchers) {
                matchers.add(m)
            }
        }
    }
}
