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
    initialStack: List<NavKey>? = null
) : Destinator {

    private val navMutex = Mutex()

    private val _backStack = mutableStateListOf<BackstackEntry<NavKey>>().apply {
        if (!initialStack.isNullOrEmpty()) {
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
        val backEntry = _backStack.lastOrNull() ?: return false
        if (!backEntry.canNavigate) return false

        val popOptions = backEntry
            .navigationOptions
            .filterIsInstance<NavigationOption.PopDestination>()
            .firstOrNull()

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
        val backEntry = _backStack.lastOrNull() ?: return false
        if (!backEntry.canNavigate) return false

        val options = listOfNotNull(
            NavigationOption.Inclusive.takeIf { inclusive }
        )

        val targetEntry = _backStack.find { it.key == toDestination }
        if (targetEntry != null) {
            val targetIndex = backStack.indexOfLast { it == targetEntry.key }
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
        val target = destination.lastOrNull() ?: return

        if (!interceptorRegistry.shouldIntercept(target)) {
            performResetTo(*destination)
            return
        }

        coroutineScope.launch {
            if (navMutex.isLocked) return@launch
            navMutex.withLock {
                when (val result = interceptorRegistry.intercept(target)) {
                    is InterceptorResult.Proceed -> performResetTo(*destination)
                    is InterceptorResult.Redirect -> handleRedirectResult(
                        originalTarget = target,
                        result = result,
                        isReplace = false
                    )

                    is InterceptorResult.Block -> return@withLock
                }
            }
        }
    }

    override fun isNavigationAllowed(): State<Boolean> = derivedStateOf {
        _backStack.last().canNavigate
    }

    override fun redirect(): Boolean {
        val backEntry = _backStack.lastOrNull() ?: return false
        val pendingTarget = backEntry.pendingResumeTarget ?: return false

        performReplaceTop(with = pendingTarget, pendingResumeTarget = null)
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

        if (clearStack) {
            _backStack.clear()
            _backStack.addAll(
                resultList.map {
                    BackstackEntry(key = it)
                }
            )
        } else {
            resultList.forEach {
                performPush(
                    destination = it,
                    singleTop = true,
                    popOptions = null
                )
            }
        }
    }

    internal fun backstackEntry(entry: NavKey) =
        _backStack.find { it.key == entry }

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

        val pendingTarget = if (result.saveForResume) originalTarget else null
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
        pendingResumeTarget: NavKey? = null
    ) {
        val currentEntry = _backStack.lastOrNull()
        val options = listOfNotNull(
            NavigationOption.SingleTop.takeIf { singleTop },
            popOptions?.let {
                NavigationOption.PopDestination(to = it.popTo, inclusive = it.inclusive)
            },
        )
        if (singleTop && currentEntry?.key == destination) return

        if (currentEntry?.canNavigate == true || _backStack.isEmpty()) {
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
        pendingResumeTarget: NavKey? = null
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
                destinator.backStack.map { key ->
                    val clazz = key::class.qualifiedName ?: ""
                    val json = Json.encodeToString(serializer(key::class.java), key)
                    "$clazz::$json"
                }
            },
            restore = { savedList ->
                val restoredKeys = savedList.mapNotNull { rawItem ->
                    runCatching {
                        val item = rawItem as String
                        val splitIndex = item.indexOf("::")
                        val className = item.substring(0, splitIndex)
                        val json = item.substring(splitIndex + 2)
                        val clazz = Class.forName(className)
                        Json.decodeFromString(serializer(clazz), json) as NavKey
                    }.getOrNull()
                }
                DefaultDestinator(
                    startDestination = startDestination,
                    initialStack = restoredKeys.takeIf { it.isNotEmpty() },
                    interceptorRegistry = interceptorRegistry,
                    coroutineScope = coroutineScope
                )
            }
        )
    }
}
