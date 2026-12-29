package com.gery711k.destinator

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SizeTransform
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.withCompositionLocal
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.runtime.result.rememberResultEventBusNavEntryDecorator
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.ui.NavDisplay
import androidx.navigation3.ui.defaultPopTransitionSpec
import androidx.navigation3.ui.defaultPredictivePopTransitionSpec
import androidx.navigation3.ui.defaultTransitionSpec
import androidx.navigationevent.NavigationEvent
import com.gery711k.destinator.internal.DefaultDestinator
import com.gery711k.destinator.internal.decorators.rememberSavedStateHandleArgsNavEntryDecorator
import com.gery711k.destinator.internal.decorators.rememberScreenLifecycleStateNavEntryDecorator
import com.gery711k.destinator.strategy.BottomSheetSceneStrategy

/**
 * A Composable host that sets up Jetpack Navigation 3 ([NavDisplay]) and [SharedTransitionLayout]
 * for the [Destinator] navigation graph.
 *
 * @param destinator The [Destinator] navigation manager instance controlling the backstack.
 * @param registry The [Destinator.Registry] containing registered navigation entry installers.
 * @param modifier Modifier to be applied to the navigation display host.
 * @param entryDecorators List of entry decorators applied to navigation entries (e.g. SaveableStateHolder, ViewModelStore, ResultEventBus, SavedStateHandleArgs, ScreenLifecycleState).
 * @param sceneStrategies List of scene strategies (e.g., [BottomSheetSceneStrategy]) used to render specialized scenes.
 * @param sizeTransform Optional size transformation for content animations.
 * @param transitionSpec Animation transition spec for forward navigation between scenes.
 * @param popTransitionSpec Animation transition spec when popping scenes.
 * @param predictivePopTransitionSpec Animation transition spec during predictive back gestures.
 */
@Composable
fun DestinatorHost(
    destinator: Destinator,
    registry: Destinator.Registry,
    modifier: Modifier = Modifier,
    entryDecorators: List<NavEntryDecorator<NavKey>> = emptyList(),
    sceneStrategies: List<SceneStrategy<NavKey>> = emptyList(),
    sizeTransform: SizeTransform? = null,
    transitionSpec: AnimatedContentTransitionScope<Scene<NavKey>>.() -> ContentTransform =
        defaultTransitionSpec(),
    popTransitionSpec: AnimatedContentTransitionScope<Scene<NavKey>>.() -> ContentTransform =
        defaultPopTransitionSpec(),
    predictivePopTransitionSpec:
    AnimatedContentTransitionScope<Scene<NavKey>>.(
        @NavigationEvent.SwipeEdge Int
    ) -> ContentTransform =
        defaultPredictivePopTransitionSpec(),
) {
    SharedTransitionLayout {
        withCompositionLocal(LocalSharedTransitionScope provides this) {
            NavDisplay(
                modifier = modifier,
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
                sceneStrategies = listOf(
                    remember { BottomSheetSceneStrategy(destinator) }
                ).plus(sceneStrategies),
                sizeTransform = sizeTransform,
                transitionSpec = transitionSpec,
                popTransitionSpec = popTransitionSpec,
                predictivePopTransitionSpec = predictivePopTransitionSpec,
                entryProvider = entryProvider {
                    registry.navEntryInstallers.forEach { installer ->
                        installer.install(destinator, registry, this)
                    }
                },
            )
        }
    }
}
