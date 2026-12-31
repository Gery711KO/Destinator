package com.gery711k.destinator.analytics

import androidx.navigation3.runtime.NavKey
import com.gery711k.destinator.observer.DestinatorObserver
import org.koin.core.annotation.Single
import timber.log.Timber

@Single
class SampleAnalyticsObserver : DestinatorObserver {

    override fun onBackStackChanged(backStack: List<NavKey>) {
        Timber.tag("Analytics").d("📊 Backstack Updated -> Current Stack: %s", backStack.map { it::class.simpleName })
    }

    override fun onPushed(destination: NavKey) {
        Timber.tag("Analytics").d("📊 Screen Pushed -> %s (%s)", destination::class.simpleName, destination)
    }

    override fun onPopped(destination: NavKey, popped: NavKey) {
        Timber.tag("Analytics").d("📊 Screen Popped -> Popped: %s, Now Active: %s", popped::class.simpleName, destination::class.simpleName)
    }

    override fun onReplaced(oldDestination: NavKey, newDestination: NavKey) {
        Timber.tag("Analytics").d("📊 Screen Replaced -> Replaced: %s with %s", oldDestination::class.simpleName, newDestination::class.simpleName)
    }

    override fun onReset(destinations: List<NavKey>) {
        Timber.tag("Analytics").d("📊 Backstack Reset -> New Stack: %s", destinations.map { it::class.simpleName })
    }

    override fun onIntercepted(target: NavKey, redirectedTo: NavKey) {
        Timber.tag("Analytics").d("📊 Navigation Intercepted -> Target: %s, Redirected To: %s", target::class.simpleName, redirectedTo::class.simpleName)
    }

    override fun onBlocked(target: NavKey) {
        Timber.tag("Analytics").d("📊 Navigation Blocked -> Target: %s", target::class.simpleName)
    }
}
