package com.gery711k.destinator.internal

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.deeplink.BackStackMatchResult
import androidx.navigation3.runtime.deeplink.DeepLinkMatcher
import com.gery711k.destinator.Destinator
import com.gery711k.destinator.interceptor.InterceptorResult
import com.gery711k.destinator.interceptor.NavigationInterceptorRegistry
import com.gery711k.destinator.internal.options.NavigationOption
import com.gery711k.destinator.options.PopOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer

@Immutable
internal class DefaultDestinator(
    val startDestination: NavKey,
    val interceptorRegistry: NavigationInterceptorRegistry,
    val coroutineScope: CoroutineScope,
    initialStack: List<NavKey>? = null,
    initialEntries: List<BackstackEntry<NavKey>>? = null,
    val onRootPop: () -> Unit = {}
) : Destinator {

    private val navMutex = Mutex()

    private val _backStack = mutableStateListOf<BackstackEntry<NavKey>>().apply {
        addAll(
            initialEntries.takeIf { !it.isNullOrEmpty() }
                ?: initialStack?.map { BackstackEntry(key = it) }
                ?: listOf(BackstackEntry(key = startDestination))
        )
    }

    override val backStack by derivedStateOf { _backStack.map { it.key } }

    override val currentDestination by derivedStateOf { _backStack.last().key }

    private val canPerformNavigation: Boolean
        get() = _backStack.isEmpty() || _backStack.size <= 1 || (_backStack.lastOrNull()?.canNavigate ?: true)

    override fun push(
        destination: NavKey,
        singleTop: Boolean,
        popOptions: PopOptions?
    ): Boolean = handleOperation(destination, isReplace = false) {
        performPush(destination, singleTop, popOptions)
    }

    override fun replaceTop(with: NavKey): Boolean = handleOperation(with, isReplace = true) {
        performReplaceTop(with)
    }

    override fun pop(): Boolean {
        val backEntry = _backStack.lastOrNull() ?: return false
        val popOptions = backEntry.navigationOptions.filterIsInstance<NavigationOption.PopDestination>().firstOrNull()

        if (popOptions != null) {
            if (pop(popOptions.to, popOptions.inclusive)) {
                return true
            }
        }
        return popSingle()
    }

    private fun popSingle(): Boolean {
        if (_backStack.size <= 1) {
            onRootPop()
            return false
        }

        val backEntry = _backStack.last()
        if (!backEntry.canNavigate) return false

        val newEntries = _backStack.toMutableList()
        newEntries.removeLastOrNull()
        if (newEntries.isEmpty()) {
            newEntries.add(BackstackEntry(startDestination))
        }
        _backStack.updateTo(newEntries)
        return true
    }

    override fun pop(
        toDestination: NavKey,
        inclusive: Boolean
    ): Boolean {
        if (_backStack.size <= 1) {
            onRootPop()
            return false
        }
        val backEntry = _backStack.lastOrNull() ?: return false
        if (!backEntry.canNavigate) return false

        val targetIndex = _backStack.indexOfLast { it.key == toDestination }
        if (targetIndex != -1) {
            val keepIndex = if (inclusive) targetIndex else targetIndex + 1
            if (keepIndex in 1.._backStack.size) {
                val newEntries = _backStack.take(keepIndex)
                if (newEntries.isNotEmpty()) {
                    _backStack.updateTo(newEntries)
                    return true
                }
            }
        }
        return false
    }

    override fun resetTo(vararg destination: NavKey) {
        val destList = destination.toList()
        if (destList.isEmpty()) return

        if (destList.none { interceptorRegistry.shouldIntercept(it) }) {
            performResetTo(destination = destList.toTypedArray())
            return
        }

        coroutineScope.launch {
            if (navMutex.isLocked) return@launch
            navMutex.withLock {
                processDestinationSequence(
                    destinations = destList,
                    clearStack = true
                )
            }
        }
    }

    override fun isNavigationAllowed(): State<Boolean> = derivedStateOf {
        _backStack.lastOrNull()?.canNavigate ?: true
    }

    override fun redirect(): Boolean {
        val backEntry = _backStack.lastOrNull() ?: return false
        val pendingTargets = backEntry.pendingResumeTarget ?: return false
        val shouldRemoveAfterRedirect = backEntry.pendingRedirectClear == true

        coroutineScope.launch {
            if (navMutex.isLocked) return@launch
            navMutex.withLock {
                processDestinationSequence(
                    destinations = pendingTargets,
                    clearStack = false,
                )
                if (shouldRemoveAfterRedirect) {
                    _backStack.removeIf { it.key == backEntry.key }
                }
            }
        }
        return true
    }

    override fun processDeeplinkResult(
        matchResult: DeepLinkMatcher.MatchResult<NavKey>,
        clearStack: Boolean
    ) {
        val resultList = if (matchResult is BackStackMatchResult<*, *>) {
            matchResult.backStack.filterIsInstance<NavKey>()
        } else {
            listOf(matchResult.key)
        }

        coroutineScope.launch {
            if (navMutex.isLocked) return@launch
            navMutex.withLock {
                processDestinationSequence(
                    destinations = resultList,
                    clearStack = clearStack
                )
            }
        }
    }

    private suspend fun processDestinationSequence(
        destinations: List<NavKey>,
        clearStack: Boolean
    ) {
        if (destinations.isEmpty()) return

        val newEntries = mutableListOf<BackstackEntry<NavKey>>()
        if (!clearStack) {
            newEntries.addAll(_backStack)
        }

        if (!clearStack && destinations.lastOrNull() == newEntries.lastOrNull()?.key) {
            return
        }


        for (i in destinations.indices) {
            val dest = destinations[i]
            if (newEntries.lastOrNull()?.key == dest) continue

            val sourceEntry = newEntries.lastOrNull()

            if (interceptorRegistry.shouldIntercept(dest)) {
                when (val result = interceptorRegistry.intercept(dest)) {
                    is InterceptorResult.Proceed -> {
                        if (!clearStack && newEntries.lastOrNull() != sourceEntry && newEntries.isNotEmpty()) {
                            _backStack.updateTo(newEntries)
                            return
                        }
                    }
                    is InterceptorResult.Redirect -> {
                        val pendingTargets = destinations.subList(i, destinations.size)
                        newEntries.add(
                            BackstackEntry(
                                key = result.destination,
                                pendingResumeTarget = pendingTargets,
                                pendingRedirectClear = result.removeFromBackstackAfterCompleted
                            )
                        )
                        _backStack.updateTo(newEntries)
                        return
                    }
                    is InterceptorResult.Block -> {
                        _backStack.updateTo(newEntries)
                        return
                    }
                }
            }
            if (newEntries.isEmpty() || newEntries.lastOrNull()?.key != dest) {
                newEntries.add(BackstackEntry(key = dest))
            }
        }

        _backStack.updateTo(newEntries)
    }

    internal fun backstackEntry(entry: NavKey) =
        _backStack.findLast { it.key == entry }

    private fun handleRedirectResult(
        originalTarget: NavKey,
        result: InterceptorResult.Redirect,
        isReplace: Boolean = false
    ) {
        if (result.destination == originalTarget) {
            if (isReplace) {
                performReplaceTop(with = originalTarget) {
                    it.copy(pendingRedirectClear = result.removeFromBackstackAfterCompleted)
                }
            } else {
                performPush(destination = originalTarget, singleTop = true, popOptions = null) {
                    it.copy(pendingRedirectClear = result.removeFromBackstackAfterCompleted)
                }
            }
            return
        }

        val pendingTarget = listOf(originalTarget)
        if (isReplace) {
            performReplaceTop(
                with = result.destination,
                pendingResumeTarget = pendingTarget
            ) {
                it.copy(pendingRedirectClear = result.removeFromBackstackAfterCompleted)
            }
        } else {
            performPush(
                destination = result.destination,
                singleTop = true,
                popOptions = null,
                pendingResumeTarget = pendingTarget
            ) {
                it.copy(pendingRedirectClear = result.removeFromBackstackAfterCompleted)
            }
        }
    }

    private fun performPush(
        destination: NavKey,
        singleTop: Boolean,
        popOptions: PopOptions?,
        pendingResumeTarget: List<NavKey>? = null,
        modifyEntry: (BackstackEntry<NavKey>) -> BackstackEntry<NavKey> = { it }
    ): Boolean {
        if (singleTop && _backStack.lastOrNull()?.key == destination) return true
        if (!canPerformNavigation) return false

        val options = listOfNotNull(
            NavigationOption.SingleTop.takeIf { singleTop },
            popOptions?.let {
                NavigationOption.PopDestination(to = it.popTo, inclusive = it.inclusive)
            },
        )
        _backStack.add(
            modifyEntry(
                BackstackEntry(
                    key = destination,
                    navigationOptions = options,
                    pendingResumeTarget = pendingResumeTarget
                )
            )
        )
        return true
    }

    private fun performResetTo(
        modifyEntry: (BackstackEntry<NavKey>) -> BackstackEntry<NavKey> = { it },
        vararg destination: NavKey
    ) {
        _backStack.updateTo(destination.map { modifyEntry(BackstackEntry(it)) })
    }

    private fun performReplaceTop(
        with: NavKey,
        pendingResumeTarget: List<NavKey>? = null,
        modifyEntry: (BackstackEntry<NavKey>) -> BackstackEntry<NavKey> = { it }
    ): Boolean {
        if (!canPerformNavigation) return false
        val newEntry = modifyEntry(
            BackstackEntry(
                key = with,
                pendingResumeTarget = pendingResumeTarget
            )
        )
        _backStack[_backStack.lastIndex] = newEntry

        return true
    }

    private fun handleNavigationIntercept(
        target: NavKey,
        isReplace: Boolean,
        onProceed: () -> Boolean,
    ) {
        val sourceEntry = _backStack.lastOrNull()
        coroutineScope.launch {
            if (navMutex.isLocked) return@launch
            navMutex.withLock {
                // Check if backstack changed before intercepting
                if (_backStack.lastOrNull() != sourceEntry) return@withLock

                // Intercept target
                val result = interceptorRegistry.intercept(target)

                // Check if backstack changed before handling navigation
                if (_backStack.lastOrNull() != sourceEntry) return@withLock
                when (result) {
                    is InterceptorResult.Proceed -> onProceed()
                    is InterceptorResult.Redirect -> handleRedirectResult(target, result, isReplace)
                    is InterceptorResult.Block -> {}
                }
            }
        }
    }

    private fun handleOperation(
        target: NavKey,
        isReplace: Boolean,
        action: () -> Boolean
    ): Boolean {
        if (!interceptorRegistry.shouldIntercept(target)) {
            return action()
        }
        handleNavigationIntercept(target, isReplace, action)
        return true
    }

    private fun <T> SnapshotStateList<T>.updateTo(newList: List<T>) {
        if (newList.isEmpty()) return
        val commonSize = minOf(this.size, newList.size)
        for (i in 0 until commonSize) {
            this[i] = newList[i]
        }
        if (this.size > newList.size) {
            this.subList(newList.size, this.size).clear()
        }
        if (newList.size > this.size) {
            this.addAll(newList.subList(this.size, newList.size))
        }
    }

    companion object {
        fun saver(
            startDestination: NavKey,
            interceptorRegistry: NavigationInterceptorRegistry,
            coroutineScope: CoroutineScope,
            onRootPop: () -> Unit = {}
        ) = listSaver<Destinator, Any>(
            save = { destinator ->
                val defaultDestinator = destinator as? DefaultDestinator
                defaultDestinator?._backStack?.map { entry ->
                    val keyClass = entry.key::class.java.name
                    val keyJson = Json.encodeToString(serializer(entry.key::class.java), entry.key)

                    val pendingTargets = entry.pendingResumeTarget?.map { target ->
                        val targetClass = target::class.java.name
                        val targetJson = Json.encodeToString(serializer(target::class.java), target)
                        listOf(targetClass, targetJson)
                    } ?: emptyList<List<String>>()
                    val pendingRedirectClear = entry.pendingRedirectClear == true
                    val popOptions = entry.navigationOptions.filterIsInstance<NavigationOption.PopDestination>().firstOrNull()
                    val popToClass = popOptions?.to?.let { it::class.java.name } ?: ""
                    val popToJson = popOptions?.to?.let { Json.encodeToString(serializer(it::class.java), it) } ?: ""
                    val isInclusive = entry.navigationOptions.contains(NavigationOption.Inclusive)

                    listOf<Any>(keyClass, keyJson, pendingTargets, pendingRedirectClear, popToClass, popToJson, isInclusive)
                } ?: emptyList()
            },
            restore = { savedList ->
                val restoredEntries = savedList.mapNotNull { rawItem ->
                    runCatching {
                        @Suppress("UNCHECKED_CAST")
                        val parts = rawItem as? List<Any> ?: return@mapNotNull null
                        if (parts.size < 7) return@mapNotNull null

                        val keyClass = Class.forName(parts[0] as String)
                        val key = Json.decodeFromString(serializer(keyClass), parts[1] as String) as NavKey

                        @Suppress("UNCHECKED_CAST")
                        val pendingTargetsRaw = parts[2] as? List<List<String>>
                        val pendingTargets = pendingTargetsRaw?.mapNotNull { targetParts ->
                            runCatching {
                                if (targetParts.size < 2) return@mapNotNull null
                                val tClass = Class.forName(targetParts[0])
                                Json.decodeFromString(serializer(tClass), targetParts[1]) as NavKey
                            }.getOrNull()
                        }?.takeIf { it.isNotEmpty() }
                        val pendingRedirectClear = parts[3] as Boolean
                        val popToClassStr = parts[4] as String
                        val popToJsonStr = parts[5] as String
                        val isInclusive = parts[6] as Boolean

                        val options = mutableListOf<NavigationOption>(NavigationOption.SingleTop)
                        if (popToClassStr.isNotEmpty() && popToJsonStr.isNotEmpty()) {
                            val popToClass = Class.forName(popToClassStr)
                            val popToKey = Json.decodeFromString(serializer(popToClass), popToJsonStr) as NavKey
                            options.add(NavigationOption.PopDestination(to = popToKey, inclusive = isInclusive))
                            if (isInclusive) {
                                options.add(NavigationOption.Inclusive)
                            }
                        }

                        BackstackEntry(
                            key = key,
                            pendingResumeTarget = pendingTargets,
                            pendingRedirectClear = pendingRedirectClear.takeIf { it },
                            navigationOptions = options
                        )
                    }.getOrNull()
                }

                DefaultDestinator(
                    startDestination = startDestination,
                    initialStack = restoredEntries.map { it.key }.takeIf { it.isNotEmpty() },
                    initialEntries = restoredEntries.takeIf { it.isNotEmpty() },
                    interceptorRegistry = interceptorRegistry,
                    coroutineScope = coroutineScope,
                    onRootPop = onRootPop
                )
            }
        )
    }
}
