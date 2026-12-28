package com.gery711k.destinator.internal

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.saveable.listSaver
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
    initialEntries: List<BackstackEntry<NavKey>>? = null
) : Destinator {

    private val navMutex = Mutex()

    private val _backStack = mutableStateListOf<BackstackEntry<NavKey>>().apply {
        if (!initialEntries.isNullOrEmpty()) {
            addAll(initialEntries)
        } else if (!initialStack.isNullOrEmpty()) {
            addAll(initialStack.map { BackstackEntry(key = it) })
        } else {
            add(BackstackEntry(key = startDestination))
        }
    }

    override val backStack by derivedStateOf { _backStack.map { it.key } }
    override val currentDestination by derivedStateOf { _backStack.last().key }

    override fun push(
        destination: NavKey,
        singleTop: Boolean,
        popOptions: PopOptions?
    ) {
        if (!interceptorRegistry.shouldIntercept(destination)) {
            performPush(destination, singleTop, popOptions)
            return
        }

        handleNavigationIntercept(
            target = destination,
            isReplace = false
        ) {
            performPush(destination, singleTop, popOptions)
        }
    }

    override fun pop(): Boolean {
        if (_backStack.size <= 1) return false
        val backEntry = _backStack.lastOrNull() ?: return false
        if (!backEntry.canNavigate) return false

        val popOptions = backEntry
            .navigationOptions
            .filterIsInstance<NavigationOption.PopDestination>()
            .firstOrNull()

        if (popOptions != null) {
            val targetIndex = _backStack.indexOfLast { it.key == popOptions.to }
            if (targetIndex != -1) {
                val inclusive = backEntry.navigationOptions.contains(NavigationOption.Inclusive)
                val keepIndex = if (inclusive) targetIndex else targetIndex + 1
                if (keepIndex in 1.._backStack.size) {
                    val keepList = _backStack.subList(0, keepIndex).toList()
                    _backStack.clear()
                    _backStack.addAll(keepList)
                } else {
                    return false
                }
            } else {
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
        if (_backStack.size <= 1) return false
        val backEntry = _backStack.lastOrNull() ?: return false
        if (!backEntry.canNavigate) return false

        val targetIndex = _backStack.indexOfLast { it.key == toDestination }
        if (targetIndex != -1) {
            val keepIndex = if (inclusive) targetIndex else targetIndex + 1
            if (keepIndex in 1.._backStack.size) {
                val keepList = _backStack.subList(0, keepIndex).toList()
                _backStack.clear()
                _backStack.addAll(keepList)
                return true
            }
        }

        return false
    }

    override fun replaceTop(with: NavKey) {
        if (!interceptorRegistry.shouldIntercept(with)) {
            performReplaceTop(with)
            return
        }

        handleNavigationIntercept(
            target = with,
            isReplace = true
        ) {
            performReplaceTop(with)
        }
    }

    override fun resetTo(vararg destination: NavKey) {
        val destList = destination.toList()
        if (destList.isEmpty()) return

        if (destList.none { interceptorRegistry.shouldIntercept(it) }) {
            performResetTo(*destination)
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
        _backStack.last().canNavigate
    }

    override fun redirect(): Boolean {
        val backEntry = _backStack.lastOrNull() ?: return false
        val pendingTargets = backEntry.pendingResumeTarget ?: return false

        _backStack.removeLastOrNull()
        _backStack.addAll(pendingTargets.map { BackstackEntry(key = it) })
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

        val stagedEntries = if (clearStack) {
            mutableListOf<BackstackEntry<NavKey>>()
        } else {
            _backStack.toMutableList()
        }

        for (i in destinations.indices) {
            val dest = destinations[i]

            if (!interceptorRegistry.shouldIntercept(dest)) {
                stagedEntries.add(BackstackEntry(key = dest))
                continue
            }

            when (val result = interceptorRegistry.intercept(dest)) {
                is InterceptorResult.Proceed -> {
                    stagedEntries.add(BackstackEntry(key = dest))
                }

                is InterceptorResult.Redirect -> {
                    val pendingTargets = if (result.saveForResume) {
                        destinations.subList(i, destinations.size)
                    } else null

                    _backStack.clear()
                    if (!result.cleanStack) {
                        _backStack.addAll(stagedEntries)
                    }
                    _backStack.add(
                        BackstackEntry(
                            key = result.destination,
                            pendingResumeTarget = pendingTargets
                        )
                    )
                    return
                }

                is InterceptorResult.Block -> {
                    if (!clearStack && stagedEntries.isNotEmpty()) {
                        _backStack.clear()
                        _backStack.addAll(stagedEntries)
                    }
                    return
                }
            }
        }

        if (stagedEntries.isEmpty()) {
            stagedEntries.add(BackstackEntry(key = startDestination))
        }

        _backStack.clear()
        _backStack.addAll(stagedEntries)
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
                performReplaceTop(with = originalTarget)
            } else {
                performPush(destination = originalTarget, singleTop = true, popOptions = null)
            }
            return
        }

        val pendingTarget = if (result.saveForResume) listOf(originalTarget) else null
        if (result.cleanStack) {
            _backStack.clear()
            _backStack.add(
                BackstackEntry(
                    key = result.destination,
                    pendingResumeTarget = pendingTarget
                )
            )
        } else if (isReplace) {
            performReplaceTop(
                with = result.destination,
                pendingResumeTarget = pendingTarget
            )
        } else {
            performPush(
                destination = result.destination,
                singleTop = true,
                popOptions = null,
                pendingResumeTarget = pendingTarget
            )
        }
    }

    private fun performPush(
        destination: NavKey,
        singleTop: Boolean,
        popOptions: PopOptions?,
        pendingResumeTarget: List<NavKey>? = null
    ) {
        val currentEntry = _backStack.lastOrNull()
        val options = listOfNotNull(
            NavigationOption.SingleTop.takeIf { singleTop },
            popOptions?.let {
                NavigationOption.PopDestination(to = it.popTo, inclusive = it.inclusive)
            },
        )
        if (singleTop && currentEntry?.key == destination) return

        if (currentEntry?.canNavigate == true || _backStack.size <= 1 || _backStack.isEmpty()) {
            _backStack.add(
                BackstackEntry(
                    key = destination,
                    navigationOptions = options,
                    pendingResumeTarget = pendingResumeTarget
                )
            )
        }
    }

    private fun performResetTo(vararg destination: NavKey) {
        val newStack = destination.toList().map { key ->
            BackstackEntry(key)
        }
        _backStack.clear()
        _backStack.addAll(newStack)
    }

    private fun performReplaceTop(
        with: NavKey,
        pendingResumeTarget: List<NavKey>? = null
    ) {
        _backStack.removeLastOrNull()
        _backStack.add(
            BackstackEntry(
                key = with,
                pendingResumeTarget = pendingResumeTarget
            )
        )
    }

    private fun handleNavigationIntercept(
        target: NavKey,
        isReplace: Boolean,
        onProceed: () -> Unit,
    ) {
        coroutineScope.launch {
            if (navMutex.isLocked) return@launch
            navMutex.withLock {
                when (val result = interceptorRegistry.intercept(target)) {
                    is InterceptorResult.Proceed -> onProceed()
                    is InterceptorResult.Redirect -> handleRedirectResult(
                        originalTarget = target,
                        result = result,
                        isReplace = isReplace
                    )

                    is InterceptorResult.Block -> return@withLock
                }
            }
        }
    }

    companion object {
        fun saver(
            startDestination: NavKey,
            interceptorRegistry: NavigationInterceptorRegistry,
            coroutineScope: CoroutineScope,
        ) = listSaver<Destinator, Any>(
            save = { destinator ->
                val defaultDestinator = destinator as? DefaultDestinator
                defaultDestinator?._backStack?.map { entry ->
                    val keyClass = entry.key::class.java.name
                    val keyJson = Json.encodeToString(serializer(entry.key::class.java), entry.key)

                    val pendingTargets = entry.pendingResumeTarget?.map { target ->
                        val targetClass = target::class.java.name
                        val targetJson = Json.encodeToString(serializer(target::class.java), target)
                        "$targetClass::$targetJson"
                    }?.joinToString("||") ?: ""

                    val popOptions = entry.navigationOptions.filterIsInstance<NavigationOption.PopDestination>().firstOrNull()
                    val popToClass = popOptions?.to?.let { it::class.java.name } ?: ""
                    val popToJson = popOptions?.to?.let { Json.encodeToString(serializer(it::class.java), it) } ?: ""
                    val isInclusive = entry.navigationOptions.contains(NavigationOption.Inclusive)

                    "$keyClass|#|$keyJson|#|$pendingTargets|#|$popToClass|#|$popToJson|#|$isInclusive"
                } ?: emptyList()
            },
            restore = { savedList ->
                val restoredEntries = savedList.mapNotNull { rawItem ->
                    runCatching {
                        val item = rawItem as String
                        val parts = item.split("|#|")
                        if (parts.size < 6) return@mapNotNull null

                        val keyClass = Class.forName(parts[0])
                        val key = Json.decodeFromString(serializer(keyClass), parts[1]) as NavKey

                        val pendingTargetsRaw = parts[2]
                        val pendingTargets = if (pendingTargetsRaw.isNotEmpty()) {
                            pendingTargetsRaw.split("||").mapNotNull { targetItem ->
                                runCatching {
                                    val splitIndex = targetItem.indexOf("::")
                                    val tClass = Class.forName(targetItem.substring(0, splitIndex))
                                    val tJson = targetItem.substring(splitIndex + 2)
                                    Json.decodeFromString(serializer(tClass), tJson) as NavKey
                                }.getOrNull()
                            }
                        } else null

                        val popToClassStr = parts[3]
                        val popToJsonStr = parts[4]
                        val isInclusive = parts[5].toBoolean()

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
                            navigationOptions = options
                        )
                    }.getOrNull()
                }

                DefaultDestinator(
                    startDestination = startDestination,
                    initialStack = restoredEntries.map { it.key }.takeIf { it.isNotEmpty() },
                    initialEntries = restoredEntries.takeIf { it.isNotEmpty() },
                    interceptorRegistry = interceptorRegistry,
                    coroutineScope = coroutineScope
                )
            }
        )
    }
}
