package com.gery711k.destinator.transition

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.Scene
import androidx.navigationevent.NavigationEvent

/**
 * Defines a collection of pre-configured navigation transitions for the application's UI.
 */
interface Transition {

    /**
     * Defines the content transform animation when navigating forward to a new destination.
     */
    fun transition(scope: AnimatedContentTransitionScope<Scene<NavKey>>): ContentTransform

    /**
     * Defines the content transform animation when popping back from a destination.
     */
    fun popTransition(scope: AnimatedContentTransitionScope<Scene<NavKey>>): ContentTransform

    /**
     * Defines the content transform animation during a predictive back gesture.
     */
    fun predictivePopTransition(
        navigationEvent: @NavigationEvent.SwipeEdge Int,
        scope: AnimatedContentTransitionScope<Scene<NavKey>>
    ): ContentTransform
}
