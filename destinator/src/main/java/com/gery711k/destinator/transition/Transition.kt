package com.gery711k.destinator.transition

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.metadata
import androidx.navigation3.scene.Scene
import androidx.navigationevent.NavigationEvent
import com.gery711k.destinator.internal.metadatakey.TransitionKey

/**
 * Defines a collection of pre-configured navigation transitions for the application's UI.
 *
 * This interface provides a set of static helper methods within its companion object
 * to create [ContentTransform] animations used by the navigation system to animate transitions
 * between different [Scene]s.
 */
interface Transition {

    fun transition(scope: AnimatedContentTransitionScope<Scene<NavKey>>): ContentTransform

    fun popTransition(scope: AnimatedContentTransitionScope<Scene<NavKey>>): ContentTransform

    fun predictivePopTransition(
        navigationEvent: @NavigationEvent.SwipeEdge Int,
        scope: AnimatedContentTransitionScope<Scene<NavKey>>
    ): ContentTransform

    companion object {

        fun transition(transition: Transition) = metadata {
            put(TransitionKey, transition)
        }
    }
}
