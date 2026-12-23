package com.gery711k.destinator.deeplink

import androidx.compose.runtime.Stable
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.deeplink.DeepLinkMatcher
import androidx.navigation3.runtime.deeplink.DeepLinkRequest

@Stable
class DeeplinkRegistry {

    private val matchers = mutableListOf<DeepLinkMatcher<NavKey, *>>()

    fun find(deeplink: DeepLinkRequest) = matchers.mapNotNull { matcher ->
        matcher.match(deeplink)
    }.maxOrNull()

    fun register(vararg matcher: DeepLinkMatcher<NavKey, *>) {
        matchers.addAll(matcher.toList())
    }
}
