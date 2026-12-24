package com.gery711k.destinator

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.withCompositionLocal
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.runtime.result.rememberResultEventBusNavEntryDecorator
import androidx.navigation3.scene.Scene
import androidx.navigation3.ui.NavDisplay
import androidx.navigationevent.NavigationEvent
import com.gery711k.destinator.internal.DefaultDestinator
import com.gery711k.destinator.internal.decorators.rememberSavedStateHandleArgsNavEntryDecorator
import com.gery711k.destinator.internal.decorators.rememberScreenLifecycleStateNavEntryDecorator
import com.gery711k.destinator.strategy.BottomSheetSceneStrategy
import com.gery711k.destinator.utils.getTransitionKey

@Composable
fun DestinatorHost(
    destinator: Destinator,
    registry: Destinator.Registry,
    modifier: Modifier = Modifier,
    entryDecorators: List<NavEntryDecorator<NavKey>> = emptyList(),
) {
    SharedTransitionLayout {
        withCompositionLocal(LocalSharedTransitionScope provides this) {
            NavDisplay(
                sharedTransitionScope = this,
                backStack = destinator.backStack,
                onBack = destinator::pop,
                entryDecorators = entryDecorators + listOf(
                    rememberSaveableStateHolderNavEntryDecorator(),
                    rememberViewModelStoreNavEntryDecorator(),
                    rememberResultEventBusNavEntryDecorator(),
                    rememberSavedStateHandleArgsNavEntryDecorator(),
                    rememberScreenLifecycleStateNavEntryDecorator(destinator as DefaultDestinator)
                ),
                sceneStrategies = listOf(BottomSheetSceneStrategy()),
                transitionSpec = findTransition(false),
                popTransitionSpec = findTransition(true),
                predictivePopTransitionSpec = findPredictivePopTransition(),
                modifier = modifier,
                entryProvider = entryProvider {
                    registry.navEntryInstallers.forEach { installer ->
                        installer.install(destinator, registry.deeplinkRegistry, this)
                    }
                },
            )
        }
    }
}

private fun findTransition(isPop: Boolean): AnimatedContentTransitionScope<Scene<NavKey>>.() -> ContentTransform = {
    val targetTransition = targetState.getTransitionKey()
    val initialTransition = initialState.getTransitionKey()

    if (isPop) {
        initialTransition?.popTransition(this) ?: fadeIn(tween(700))
            .togetherWith(fadeOut(tween(700)))
    } else {
        targetTransition?.transition(this) ?: fadeIn(tween(700))
            .togetherWith(fadeOut(tween(700)))
    }
}

private fun findPredictivePopTransition(): AnimatedContentTransitionScope<Scene<NavKey>>.(
    @NavigationEvent.SwipeEdge Int
) -> ContentTransform = {
    val initialTransition = initialState.getTransitionKey()

    initialTransition
        ?.predictivePopTransition(it, this)
        ?: ContentTransform(
            targetContentEnter = fadeIn(
                spring(
                    dampingRatio = 1.0f,
                    stiffness = 1600.0f,
                )
            ),
            initialContentExit = scaleOut(targetScale = 0.7f),
        )
}
