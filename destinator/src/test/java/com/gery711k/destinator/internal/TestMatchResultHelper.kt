package com.gery711k.destinator.internal

import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.deeplink.BackStackMatchResult
import androidx.navigation3.runtime.deeplink.DeepLinkMatcher

@Suppress("UNCHECKED_CAST")
fun createTestBackStackMatchResult(destinations: List<NavKey>): BackStackMatchResult<NavKey, NavKey> {
    val singleResult = object : DeepLinkMatcher.MatchResult<NavKey>(destinations.last()) {}
    val constructor = BackStackMatchResult::class.java.declaredConstructors.first()
    constructor.isAccessible = true
    val backStackBuilder: (DeepLinkMatcher.MatchResult<NavKey>) -> List<NavKey> = { destinations }
    return constructor.newInstance(singleResult, backStackBuilder) as BackStackMatchResult<NavKey, NavKey>
}
