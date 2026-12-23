package com.gery711k.destinator.transition

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.Scene
import androidx.navigationevent.NavigationEvent

class SlideInOutTransition : Transition {

    override fun transition(scope: AnimatedContentTransitionScope<Scene<NavKey>>): ContentTransform {
        return ContentTransform(
            targetContentEnter = slideInHorizontally { it },
            initialContentExit = slideOutHorizontally { -it }
        )
    }

    override fun popTransition(scope: AnimatedContentTransitionScope<Scene<NavKey>>): ContentTransform {
        return ContentTransform(
            targetContentEnter = slideInHorizontally { -it },
            initialContentExit = slideOutHorizontally { it }
        )
    }

    override fun predictivePopTransition(
        navigationEvent: @NavigationEvent.SwipeEdge Int,
        scope: AnimatedContentTransitionScope<Scene<NavKey>>
    ): ContentTransform = ContentTransform(
        targetContentEnter = slideInHorizontally { -it },
        initialContentExit = slideOutHorizontally { it }
    )
}
