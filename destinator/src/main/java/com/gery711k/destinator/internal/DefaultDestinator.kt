package com.gery711k.destinator.internal

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.deeplink.BackStackMatchResult
import androidx.navigation3.runtime.deeplink.DeepLinkMatcher
import com.gery711k.destinator.Destinator
import com.gery711k.destinator.isBottomSheet
import com.gery711k.destinator.interceptor.InterceptorResult
import com.gery711k.destinator.internal.options.NavigationOption
import com.gery711k.destinator.observer.DestinatorObserver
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
    val coroutineScope: CoroutineScope,
    val registry: Destinator.Registry = Destinator.Registry(emptyList()),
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

        val poppedEntry = _backStack.lastOrNull()?.key
        val newEntries = _backStack.toMutableList()
        newEntries.removeLastOrNull()
        _backStack.updateTo(newEntries)
        val newTop = _backStack.lastOrNull()?.key
        if (poppedEntry != null && newTop != null) {
            notifyObservers {
                onPopped(destination = newTop, popped = poppedEntry)
                onBackStackChanged(_backStack.map { it.key })
            }
        }
        return true
    }

    override fun pop(
        toDestination: NavKey,
        inclusive: Boolean
    ): Boolean {
        if (_backStack.size <= 1) {
            if (inclusive && _backStack.lastOrNull()?.key == toDestination) onRootPop()
            return false
        }

        val targetIndex = _backStack.subList(0, _backStack.lastIndex).indexOfLast { it.key == toDestination }

        if (targetIndex == -1 && _backStack.lastOrNull()?.key == toDestination) {
            return popSingle()
        }

        if (targetIndex != -1) {
            val keepIndex = if (inclusive) targetIndex else targetIndex + 1
            if (keepIndex in 1.._backStack.size) {
                val poppedEntry = _backStack.lastOrNull()?.key
                val newEntries = _backStack.take(keepIndex)
                if (newEntries.isNotEmpty()) {
                    _backStack.updateTo(newEntries)
                    val newTop = _backStack.lastOrNull()?.key
                    if (poppedEntry != null && newTop != null) {
                        notifyObservers {
                            onPopped(destination = newTop, popped = poppedEntry)
                            onBackStackChanged(_backStack.map { it.key })
                        }
                    }
                    return true
                }
            }
        }
        return false
    }

    override fun resetTo(vararg destination: NavKey) {
        val destList = destination.toList()
        if (destList.isEmpty()) return

        val invalidBottomSheet = destList.dropLast(1).any { key ->
            registry.isBottomSheet(key)
        }

        require(!invalidBottomSheet) {
            "Cannot reset backstack: A modal bottom sheet can only be placed at the end (top) of the navigation stack."
        }

        if (registry.isBottomSheet(destList.last())) {
            require(destList.size >= 2) {
                "Cannot reset backstack: A modal bottom sheet requires at least one underlying screen on the navigation stack."
            }
        }

        if (destList.none { registry.interceptorRegistry.shouldIntercept(it) }) {
            performResetTo(destination = destList.toTypedArray())
            return
        }

        coroutineScope.launch {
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

    override fun mutate(block: Destinator.BackStackMutationScope.() -> Unit) {
        if (!canPerformNavigation) return
        val mutableList = _backStack.toMutableList()
        val scope = object : Destinator.BackStackMutationScope {

            override fun add(vararg screen: NavKey) {
                mutableList.addAll(screen.map { key ->
                    _backStack.find { it.key == key }?.let { existing ->
                        BackstackEntry(
                            key = existing.key,
                            pendingResumeTarget = existing.pendingResumeTarget,
                            pendingRedirectClear = existing.pendingRedirectClear,
                            navigationOptions = existing.navigationOptions
                        ).apply {
                            lifecycleState = existing.lifecycleState
                            isPredictiveBackInProgress = existing.isPredictiveBackInProgress
                        }
                    } ?: BackstackEntry(key)
                })
            }

            override fun remove(screen: NavKey): Boolean {
                val index = mutableList.indexOfLast { it.key == screen }
                if (index != -1) {
                    if (mutableList.size <= 1) {
                        onRootPop()
                        return false
                    }
                    mutableList.removeAt(index)
                    return true
                }
                return false
            }

            override fun replace(screen: NavKey, with: NavKey): Boolean {
                val index = mutableList.indexOfLast { it.key == screen }
                if (index != -1) {
                    mutableList[index] = BackstackEntry(with)
                    return true
                }
                return false
            }
        }
        scope.block()
        if (mutableList.isNotEmpty()) {
            val oldTop = _backStack.lastOrNull()?.key
            _backStack.updateTo(mutableList)
            val newTop = _backStack.lastOrNull()?.key
            notifyObservers {
                if (newTop != null && newTop != oldTop) {
                    onPushed(newTop)
                }
                onBackStackChanged(_backStack.map { it.key })
            }
        }
    }

    override fun redirect(): Boolean {
        val backEntry = _backStack.lastOrNull() ?: return false
        val pendingTargets = backEntry.pendingResumeTarget ?: return false

        return launchIfIdle {
            processDestinationSequence(
                destinations = pendingTargets,
                clearStack = false,
                completedRedirect = backEntry
            )
        }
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
            navMutex.withLock {
                processDestinationSequence(
                    destinations = resultList,
                    clearStack = clearStack
                )
            }
        }
    }

    /**
     * Evaluates the interceptors of [destinations], then applies the result to the stack as it is
     * at that moment, so navigation made while an interceptor was running is kept.
     *
     * @param completedRedirect The entry [redirect] was called from. It is removed if it asked for that,
     * unless the interceptors blocked the navigation or led back to the same destination.
     */
    private suspend fun processDestinationSequence(
        destinations: List<NavKey>,
        clearStack: Boolean,
        completedRedirect: BackstackEntry<NavKey>? = null
    ) {
        val topKey = if (clearStack) null else _backStack.lastOrNull()?.key
        if (destinations.isEmpty() || destinations.last() == topKey) return

        val resolvedEntries = resolveEntries(destinations, topKey)
        if (resolvedEntries.isEmpty()) return

        if (completedRedirect != null && _backStack.lastOrNull() !== completedRedirect) return

        val oldTop = _backStack.lastOrNull()?.key
        val entryToRemove = completedRedirect?.takeIf {
            it.pendingRedirectClear && resolvedEntries.first().key != it.key
        }
        val newEntries = if (clearStack) {
            mutableListOf()
        } else {
            _backStack.filterTo(mutableListOf()) { it !== entryToRemove }
        }
        resolvedEntries.forEach { newEntries.addOrUpdateTop(it) }
        _backStack.updateTo(newEntries)
        val newTop = _backStack.lastOrNull()?.key

        if (clearStack) {
            notifyObservers {
                onReset(_backStack.map { it.key })
                onBackStackChanged(_backStack.map { it.key })
            }
        } else if (newTop != null && newTop != oldTop) {
            notifyObservers {
                onPushed(newTop)
                onBackStackChanged(_backStack.map { it.key })
            }
        } else {
            notifyObservers { onBackStackChanged(_backStack.map { it.key }) }
        }
    }

    /**
     * Returns the entries to add for [destinations], up to the first one that is blocked or redirected.
     */
    private suspend fun resolveEntries(
        destinations: List<NavKey>,
        topKey: NavKey?
    ): List<BackstackEntry<NavKey>> {
        val entries = mutableListOf<BackstackEntry<NavKey>>()
        destinations.forEachIndexed { index, destination ->
            val previousKey = entries.lastOrNull()?.key ?: topKey
            if (previousKey == destination) return@forEachIndexed

            val result = if (registry.interceptorRegistry.shouldIntercept(destination)) {
                registry.interceptorRegistry.intercept(destination)
            } else {
                InterceptorResult.Proceed
            }
            when (result) {
                is InterceptorResult.Proceed -> entries.add(BackstackEntry(key = destination))
                is InterceptorResult.Redirect -> {
                    notifyObservers { onIntercepted(target = destination, redirectedTo = result.destination) }
                    entries.add(
                        BackstackEntry(
                            key = result.destination,
                            pendingResumeTarget = destinations.drop(index),
                            pendingRedirectClear = result.removeFromBackstackAfterCompleted
                        )
                    )
                    return entries
                }
                is InterceptorResult.Block -> {
                    notifyObservers { onBlocked(target = destination) }
                    return entries
                }
            }
        }
        return entries
    }

    /**
     * Adds [entry]. If its key is already on top, only updates the redirect saved there.
     */
    private fun MutableList<BackstackEntry<NavKey>>.addOrUpdateTop(entry: BackstackEntry<NavKey>) {
        val top = lastOrNull()
        when {
            top?.key != entry.key -> add(entry)
            entry.pendingResumeTarget != null -> {
                this[lastIndex] = top.copy(
                    pendingResumeTarget = entry.pendingResumeTarget,
                    pendingRedirectClear = entry.pendingRedirectClear
                ).also {
                    it.lifecycleState = top.lifecycleState
                    it.isPredictiveBackInProgress = top.isPredictiveBackInProgress
                }
            }
        }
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
        if (_backStack.lastOrNull()?.key == result.destination) {
            _backStack.addOrUpdateTop(
                BackstackEntry(
                    key = result.destination,
                    pendingResumeTarget = pendingTarget,
                    pendingRedirectClear = result.removeFromBackstackAfterCompleted
                )
            )
        } else if (isReplace) {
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
        val currentEntry = _backStack.lastOrNull()
        val isCurrentBottomSheet = currentEntry != null && registry.isBottomSheet(currentEntry.key)

        if (isCurrentBottomSheet) {
            val underlyingKey = if (_backStack.size >= 2) _backStack[_backStack.lastIndex - 1] else null
            if (underlyingKey?.key == destination) {
                if (underlyingKey.navigationOptions.contains(NavigationOption.SingleTop)) {
                    val newEntries = _backStack.dropLast(1)
                    _backStack.updateTo(newEntries)
                    return true
                }
            }
        } else {
            if (singleTop && currentEntry?.key == destination) return true
        }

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
        notifyObservers {
            onPushed(destination)
            onBackStackChanged(_backStack.map { it.key })
        }
        return true
    }

    private fun performResetTo(
        modifyEntry: (BackstackEntry<NavKey>) -> BackstackEntry<NavKey> = { it },
        vararg destination: NavKey
    ) {
        _backStack.updateTo(destination.map { modifyEntry(BackstackEntry(it)) })
        notifyObservers {
            onReset(destination.toList())
            onBackStackChanged(_backStack.map { it.key })
        }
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
        val currentEntry = _backStack.lastOrNull()
        val oldTop = currentEntry?.key
        val isCurrentBottomSheet = currentEntry != null && registry.isBottomSheet(currentEntry.key)

        if (isCurrentBottomSheet && _backStack.size >= 2) {
            val newEntries = _backStack.toMutableList()
            newEntries[newEntries.lastIndex - 1] = newEntry
            newEntries.removeLastOrNull()
            _backStack.updateTo(newEntries)
            if (oldTop != null) {
                notifyObservers {
                    onReplaced(oldDestination = oldTop, newDestination = with)
                    onBackStackChanged(_backStack.map { it.key })
                }
            }
            return true
        }

        _backStack[_backStack.lastIndex] = newEntry
        if (oldTop != null) {
            notifyObservers {
                onReplaced(oldDestination = oldTop, newDestination = with)
                onBackStackChanged(_backStack.map { it.key })
            }
        }

        return true
    }

    private fun handleNavigationIntercept(
        target: NavKey,
        isReplace: Boolean,
        onProceed: () -> Boolean,
    ): Boolean {
        if (!canPerformNavigation) return false

        val sourceEntry = _backStack.lastOrNull()
        return launchIfIdle {
            // Check if backstack changed before intercepting
            if (_backStack.lastOrNull() != sourceEntry) return@launchIfIdle

            // Intercept target
            val result = registry.interceptorRegistry.intercept(target)

            // Check if backstack changed before handling navigation
            if (_backStack.lastOrNull() != sourceEntry) return@launchIfIdle
            when (result) {
                is InterceptorResult.Proceed -> onProceed()
                is InterceptorResult.Redirect -> {
                    notifyObservers { onIntercepted(target = target, redirectedTo = result.destination) }
                    handleRedirectResult(target, result, isReplace)
                }
                is InterceptorResult.Block -> {
                    notifyObservers { onBlocked(target = target) }
                }
            }
        }
    }

    /**
     * Launches [block] unless another interceptor is running, for example after a double tap.
     *
     * @return `false` if [block] was dropped.
     */
    private fun launchIfIdle(block: suspend () -> Unit): Boolean {
        if (!navMutex.tryLock()) return false
        // On completion, so the lock is released even if the scope is cancelled before the block starts
        coroutineScope.launch { block() }.invokeOnCompletion { navMutex.unlock() }
        return true
    }

    private fun handleOperation(
        target: NavKey,
        isReplace: Boolean,
        action: () -> Boolean
    ): Boolean {
        if (!registry.interceptorRegistry.shouldIntercept(target)) {
            return action()
        }
        return handleNavigationIntercept(target, isReplace, action)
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

    private fun notifyObservers(block: DestinatorObserver.() -> Unit) {
        registry.observers.forEach(block)
    }

    companion object {
        fun saver(
            startDestination: NavKey,
            coroutineScope: CoroutineScope,
            registry: Destinator.Registry = Destinator.Registry(emptyList()),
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
                    } ?: emptyList()
                    val pendingRedirectClear = entry.pendingRedirectClear
                    val popOptions = entry.navigationOptions.filterIsInstance<NavigationOption.PopDestination>().firstOrNull()
                    val popToClass = popOptions?.to?.let { it::class.java.name } ?: ""
                    val popToJson = popOptions?.to?.let { Json.encodeToString(serializer(it::class.java), it) } ?: ""
                    val isInclusive = popOptions?.inclusive == true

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
                        }

                        BackstackEntry(
                            key = key,
                            pendingResumeTarget = pendingTargets,
                            pendingRedirectClear = pendingRedirectClear,
                            navigationOptions = options
                        )
                    }.getOrNull()
                }

                DefaultDestinator(
                    startDestination = startDestination,
                    coroutineScope = coroutineScope,
                    registry = registry,
                    initialStack = restoredEntries.map { it.key }.takeIf { it.isNotEmpty() },
                    initialEntries = restoredEntries.takeIf { it.isNotEmpty() },
                    onRootPop = onRootPop
                )
            }
        )
    }
}
