package com.gery711k.destinator.internal

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.navigation3.runtime.NavKey
import com.gery711k.destinator.Destinator
import com.gery711k.destinator.entry.RedirectingDestination
import com.gery711k.destinator.internal.options.NavigationOption
import com.gery711k.destinator.internal.redirect.RedirectHandler
import com.gery711k.destinator.options.PopOptions

@Immutable
internal class DefaultDestinator(
    val startDestination: NavKey
) : Destinator {

    private val redirectHandler = RedirectHandler(this)

    private val _backStack = mutableStateListOf(
        BackstackEntry(key = startDestination)
    )

    override val backStack: List<NavKey> by derivedStateOf { _backStack.map { it.key } }

    override val currentDestination: NavKey by derivedStateOf { _backStack.last().key }

    internal fun backstackEntry(entry: NavKey) =
        _backStack.find { it.key == entry }

    override fun push(
        destination: NavKey,
        singleTop: Boolean,
        popOptions: PopOptions?
    ) {
        val currentEntry = _backStack.lastOrNull()
        val options = listOfNotNull(
            NavigationOption.SingleTop.takeIf { singleTop },
            popOptions?.let {
                NavigationOption.PopDestination(to = it.popTo, inclusive = it.inclusive)
            },
        )
        if (singleTop && currentEntry == destination) return

        if (currentEntry?.canNavigate == true) {
            _backStack.add(
                BackstackEntry(
                    key = destination,
                    navigationOptions = options,
                )
            )
        }
    }

    override fun pop(): Boolean {
        val backEntry = _backStack.lastOrNull()
        if (backEntry?.canNavigate == false) return false

        val popOptions = backEntry
            ?.navigationOptions
            ?.filterIsInstance<NavigationOption.PopDestination>()
            ?.firstOrNull()

        if (popOptions != null) {
            val targetIndex = backStack.indexOfLast { it == popOptions.to }
            if (targetIndex != -1) {
                val list = _backStack.subList(0, targetIndex)

                _backStack.removeAll(_backStack - list.toSet())
            }

            if (backEntry.navigationOptions.contains(NavigationOption.Inclusive)) {
                _backStack.removeLastOrNull()
            }
        } else {
            _backStack.removeLastOrNull()
        }

        return true
    }

    override fun pop(
        toDestination: NavKey,
        inclusive: Boolean
    ): Boolean {
        val backEntry = _backStack.lastOrNull()
        if (backEntry?.canNavigate == false) return false

        val options = listOfNotNull(
            NavigationOption.Inclusive.takeIf { inclusive }
        )

        val toDestination = _backStack.find { it.key == toDestination }
        if (toDestination != null) {
            val targetIndex = backStack.indexOfLast { it == toDestination }
            if (targetIndex != -1) {
                val list = _backStack.subList(0, targetIndex)

                _backStack.removeAll(_backStack - list.toSet())
            }
        } else {
            return false
        }

        if (options.contains(NavigationOption.Inclusive)) {
            _backStack.removeLastOrNull()
        }

        return true
    }

    override fun replaceTop(with: NavKey) {
        _backStack.removeLastOrNull()
        _backStack.add(BackstackEntry(key = with))
    }

    override fun resetTo(vararg destination: NavKey) {
        val newStack = destination.toList().map { key ->
            BackstackEntry(key)
        }
        _backStack.clear()
        _backStack.addAll(newStack)
    }

    override fun redirected(
        destination: RedirectingDestination,
        cleanStack: Boolean,
    ) {
        redirectHandler.start(
            destination = destination,
            cleanStack = cleanStack,
        )
    }

    override fun redirect(): Boolean {
        return redirectHandler.redirect()
    }

    override fun isNavigationAllowed(): State<Boolean> = derivedStateOf {
        _backStack.last().canNavigate
    }
}
