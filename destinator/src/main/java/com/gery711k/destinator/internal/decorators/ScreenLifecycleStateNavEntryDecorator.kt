package com.gery711k.destinator.internal.decorators

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigationevent.NavigationEventTransitionState
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import com.gery711k.destinator.internal.BackstackEntry
import com.gery711k.destinator.internal.DefaultDestinator
import com.gery711k.destinator.utils.getNavKey

@Composable
internal fun rememberScreenLifecycleStateNavEntryDecorator(
    destinator: DefaultDestinator
) = remember(destinator) {
    ScreenLifecycleStateNavEntryDecorator(destinator)
}

internal class ScreenLifecycleStateNavEntryDecorator(val destinator: DefaultDestinator) : NavEntryDecorator<NavKey>(
    decorate = { entry ->
        val args = entry.getNavKey()

        val lifecycle = LocalLifecycleOwner.current.lifecycle
        val currentState by lifecycle.currentStateAsState()
        val currentScreen by remember(destinator.backStack) {
            computedStateOf { destinator.backstackEntry(args) }
        }

        SyncPredictiveBackState(currentScreen, destinator)

        LaunchedEffect(currentState, currentScreen) {
            currentScreen?.lifecycleState = currentState
        }

        entry.Content()
    }
)

@Composable
private fun SyncPredictiveBackState(
    entry: BackstackEntry<NavKey>?,
    navigator: DefaultDestinator
) {
    val dispatcherOwner = LocalNavigationEventDispatcherOwner.current ?: return
    val dispatcher = dispatcherOwner.navigationEventDispatcher

    LaunchedEffect(dispatcher, navigator) {
        dispatcher.transitionState.collect { state ->
            entry?.isPredictiveBackInProgress = state is NavigationEventTransitionState.InProgress
        }
    }
}
