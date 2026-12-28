package com.gery711k.destinator.internal

import androidx.lifecycle.Lifecycle
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.deeplink.BackStackMatchResult
import androidx.navigation3.runtime.deeplink.DeepLinkMatcher
import com.gery711k.destinator.interceptor.InterceptorResult
import com.gery711k.destinator.interceptor.NavigationInterceptorRegistry
import com.gery711k.destinator.options.PopOptions
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

@Serializable
object TestHomeDestination : NavKey

@Serializable
object TestProfileDestination : NavKey

@Serializable
object TestProtectedDestination : NavKey

@Serializable
object TestLoginDestination : NavKey

@Serializable
sealed class TestOuter : NavKey {
    @Serializable
    data object Inner : TestOuter()
}

@OptIn(ExperimentalCoroutinesApi::class)
class DefaultDestinatorTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val testScope = TestScope(testDispatcher)

    @Test
    fun `pop on single item stack returns false and does not empty stack`() = testScope.runTest {
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            interceptorRegistry = NavigationInterceptorRegistry(),
            coroutineScope = this
        )

        val result = destinator.pop()

        assertFalse(result)
        assertEquals(listOf(TestHomeDestination), destinator.backStack)
    }

    @Test
    fun `pop toDestination non-inclusive preserves toDestination on stack`() = testScope.runTest {
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            interceptorRegistry = NavigationInterceptorRegistry(),
            coroutineScope = this,
            initialStack = listOf(TestHomeDestination, TestProfileDestination, TestProtectedDestination)
        )
        destinator.backstackEntry(TestProtectedDestination)?.lifecycleState = Lifecycle.State.RESUMED

        val result = destinator.pop(toDestination = TestHomeDestination, inclusive = false)

        assertTrue(result)
        assertEquals(listOf(TestHomeDestination), destinator.backStack)
    }

    @Test
    fun `duplicate keys in backstack work correctly with backstackEntry finding last entry`() = testScope.runTest {
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            interceptorRegistry = NavigationInterceptorRegistry(),
            coroutineScope = this,
            initialStack = listOf(TestHomeDestination, TestProfileDestination, TestHomeDestination)
        )

        val topEntry = destinator.backstackEntry(TestHomeDestination)
        assertNotNull(topEntry)

        topEntry?.lifecycleState = Lifecycle.State.RESUMED
        assertTrue(destinator.isNavigationAllowed().value)

        destinator.push(TestProtectedDestination)
        assertEquals(
            listOf(TestHomeDestination, TestProfileDestination, TestHomeDestination, TestProtectedDestination),
            destinator.backStack
        )
    }

    @Test
    fun `processDeeplinkResult pushes all destinations when no interceptors exist`() = testScope.runTest {
        val registry = NavigationInterceptorRegistry()
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            interceptorRegistry = registry,
            coroutineScope = this,
        )

        val matchResult = createTestBackStackMatchResult(
            listOf(TestHomeDestination, TestProfileDestination, TestProtectedDestination)
        )

        destinator.processDeeplinkResult(matchResult, clearStack = true)

        assertEquals(
            listOf(TestHomeDestination, TestProfileDestination, TestProtectedDestination),
            destinator.backStack
        )
    }

    @Test
    fun `processDeeplinkResult evaluates interceptors sequentially and redirects`() = testScope.runTest {
        val registry = NavigationInterceptorRegistry()
        registry.register(
            destination = TestProtectedDestination::class,
            interceptor = { InterceptorResult.Redirect(destination = TestLoginDestination, saveForResume = true) },
        )

        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            interceptorRegistry = registry,
            coroutineScope = this,
        )

        val matchResult = createTestBackStackMatchResult(
            listOf(TestHomeDestination, TestProfileDestination, TestProtectedDestination)
        )

        destinator.processDeeplinkResult(matchResult, clearStack = true)

        assertEquals(
            listOf(TestHomeDestination, TestProfileDestination, TestLoginDestination),
            destinator.backStack
        )

        // Resuming from TestLoginDestination should restore TestProtectedDestination
        val redirected = destinator.redirect()
        assertTrue(redirected)
        assertEquals(
            listOf(TestHomeDestination, TestProfileDestination, TestProtectedDestination),
            destinator.backStack
        )
    }

    @Test
    fun `processDeeplinkResult stops processing remaining destinations when interceptor blocks`() = testScope.runTest {
        val registry = NavigationInterceptorRegistry()
        registry.register(
            destination = TestProfileDestination::class,
            interceptor = { InterceptorResult.Block },
        )

        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            interceptorRegistry = registry,
            coroutineScope = this,
        )

        val matchResult = createTestBackStackMatchResult(
            listOf(TestHomeDestination, TestProfileDestination, TestProtectedDestination)
        )

        destinator.processDeeplinkResult(matchResult, clearStack = true)

        assertEquals(
            listOf(TestHomeDestination),
            destinator.backStack
        )
    }

    @Test
    fun `processDeeplinkResult saves full remaining destination tail for resume on redirection`() = testScope.runTest {
        val registry = NavigationInterceptorRegistry()
        registry.register(
            destination = TestProfileDestination::class,
            interceptor = { InterceptorResult.Redirect(destination = TestLoginDestination, saveForResume = true) },
        )

        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            interceptorRegistry = registry,
            coroutineScope = this,
        )

        val matchResult = createTestBackStackMatchResult(
            listOf(TestHomeDestination, TestProfileDestination, TestProtectedDestination)
        )

        destinator.processDeeplinkResult(matchResult, clearStack = true)

        assertEquals(
            listOf(TestHomeDestination, TestLoginDestination),
            destinator.backStack
        )

        // Redirecting should restore both TestProfileDestination and TestProtectedDestination
        val redirected = destinator.redirect()
        assertTrue(redirected)
        assertEquals(
            listOf(TestHomeDestination, TestProfileDestination, TestProtectedDestination),
            destinator.backStack
        )
    }

    @Test
    fun `resetTo evaluates interceptors sequentially for multi-destination resets`() = testScope.runTest {
        val registry = NavigationInterceptorRegistry()
        registry.register(
            destination = TestProfileDestination::class,
            interceptor = { InterceptorResult.Redirect(destination = TestLoginDestination, saveForResume = true) },
        )

        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            interceptorRegistry = registry,
            coroutineScope = this,
        )

        destinator.resetTo(TestHomeDestination, TestProfileDestination, TestProtectedDestination)

        assertEquals(
            listOf(TestHomeDestination, TestLoginDestination),
            destinator.backStack
        )
    }

    @Test
    fun `saver correctly restores nested class keys pendingResumeTarget and PopOptions`() = testScope.runTest {
        val registry = NavigationInterceptorRegistry()
        registry.register(
            destination = TestOuter.Inner::class,
            interceptor = { InterceptorResult.Redirect(destination = TestLoginDestination, saveForResume = true) }
        )

        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            interceptorRegistry = registry,
            coroutineScope = this,
            initialStack = listOf(TestHomeDestination)
        )

        destinator.push(
            destination = TestOuter.Inner,
            singleTop = true,
            popOptions = PopOptions(popTo = TestHomeDestination, inclusive = false)
        )

        val saver = DefaultDestinator.saver(
            startDestination = TestHomeDestination,
            interceptorRegistry = registry,
            coroutineScope = this
        )

        val savedList = with(saver) {
            androidx.compose.runtime.saveable.SaverScope { true }.save(destinator)
        }
        assertNotNull(savedList)

        val restoredDestinator = saver.restore(savedList!!) as DefaultDestinator
        assertEquals(
            listOf(TestHomeDestination, TestLoginDestination),
            restoredDestinator.backStack
        )

        val redirected = restoredDestinator.redirect()
        assertTrue(redirected)
        assertEquals(
            listOf(TestHomeDestination, TestOuter.Inner),
            restoredDestinator.backStack
        )
    }

    @Suppress("UNCHECKED_CAST")
    private fun createTestBackStackMatchResult(destinations: List<NavKey>): BackStackMatchResult<NavKey, NavKey> {
        val singleResult = object : DeepLinkMatcher.MatchResult<NavKey>(destinations.last()) {}
        val constructor = BackStackMatchResult::class.java.declaredConstructors.first()
        constructor.isAccessible = true
        val backStackBuilder: (DeepLinkMatcher.MatchResult<NavKey>) -> List<NavKey> = { destinations }
        return constructor.newInstance(singleResult, backStackBuilder) as BackStackMatchResult<NavKey, NavKey>
    }
}
