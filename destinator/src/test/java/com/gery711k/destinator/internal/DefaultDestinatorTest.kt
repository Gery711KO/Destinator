package com.gery711k.destinator.internal

import androidx.lifecycle.Lifecycle
import androidx.navigation3.runtime.NavKey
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
        var loggedIn = false
        registry.register(
            destination = TestProfileDestination::class,
            interceptor = {
                if (loggedIn) InterceptorResult.Proceed else {
                    loggedIn = true
                    InterceptorResult.Redirect(
                        destination = TestLoginDestination,
                        removeFromBackstackAfterCompleted = true
                    )
                }
            },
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

        // Resuming from TestLoginDestination should restore TestProfileDestination and TestProtectedDestination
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
        var loggedIn = false
        registry.register(
            destination = TestProfileDestination::class,
            interceptor = {
                if (loggedIn) InterceptorResult.Proceed else {
                    loggedIn = true
                    InterceptorResult.Redirect(
                        destination = TestLoginDestination,
                        removeFromBackstackAfterCompleted = true
                    )
                }
            },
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
    fun `redirect evaluates interceptors on resumed pending targets`() = testScope.runTest {
        val registry = NavigationInterceptorRegistry()
        var loggedIn = false
        registry.register(
            destination = TestProfileDestination::class,
            interceptor = {
                if (loggedIn) InterceptorResult.Proceed else {
                    loggedIn = true
                    InterceptorResult.Redirect(
                        destination = TestLoginDestination,
                        removeFromBackstackAfterCompleted = true
                    )
                }
            },
        )
        registry.register(
            destination = TestProtectedDestination::class,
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
            listOf(TestHomeDestination, TestLoginDestination),
            destinator.backStack
        )

        // Resuming should run TestProfileDestination (proceeds now that loggedIn = true),
        // then run TestProtectedDestination interceptor which blocks.
        val redirected = destinator.redirect()
        assertTrue(redirected)
        assertEquals(
            listOf(TestHomeDestination, TestProfileDestination),
            destinator.backStack
        )
    }

    @Test
    fun `resetTo evaluates interceptors sequentially for multi-destination resets`() = testScope.runTest {
        val registry = NavigationInterceptorRegistry()
        var loggedIn = false
        registry.register(
            destination = TestProfileDestination::class,
            interceptor = {
                if (loggedIn) InterceptorResult.Proceed else {
                    loggedIn = true
                    InterceptorResult.Redirect(
                        destination = TestLoginDestination,
                        removeFromBackstackAfterCompleted = true
                    )
                }
            },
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
        var loggedIn = false
        registry.register(
            destination = TestOuter.Inner::class,
            interceptor = {
                if (loggedIn) InterceptorResult.Proceed else {
                    loggedIn = true
                    InterceptorResult.Redirect(
                        destination = TestLoginDestination,
                        removeFromBackstackAfterCompleted = true
                    )
                }
            }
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

    @Serializable
    data class TestSearchDestination(val query: String) : NavKey

    @Test
    fun `PopOptions inclusive = true pops target destination`() = testScope.runTest {
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            interceptorRegistry = NavigationInterceptorRegistry(),
            coroutineScope = this,
            initialStack = listOf(TestHomeDestination, TestProfileDestination)
        )
        destinator.backstackEntry(TestProfileDestination)?.lifecycleState = Lifecycle.State.RESUMED

        destinator.push(
            destination = TestProtectedDestination,
            popOptions = PopOptions(popTo = TestProfileDestination, inclusive = true)
        )
        destinator.backstackEntry(TestProtectedDestination)?.lifecycleState = Lifecycle.State.RESUMED
        assertEquals(listOf(TestHomeDestination, TestProfileDestination, TestProtectedDestination), destinator.backStack)

        val popped = destinator.pop()
        assertTrue(popped)
        assertEquals(listOf(TestHomeDestination), destinator.backStack)
    }

    @Test
    fun `processDestinationSequence prevents duplicate consecutive destinations (singleTop)`() = testScope.runTest {
        val registry = NavigationInterceptorRegistry()
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            interceptorRegistry = registry,
            coroutineScope = this,
            initialStack = listOf(TestHomeDestination)
        )
        destinator.push(TestProfileDestination)

        val matchResult = createTestBackStackMatchResult(
            listOf(TestHomeDestination, TestProfileDestination, TestProfileDestination)
        )
        destinator.processDeeplinkResult(matchResult, clearStack = false)

        assertEquals(
            listOf(TestHomeDestination, TestProfileDestination),
            destinator.backStack
        )
    }

    @Test
    fun `going back during slow interceptor preserves back action`() = testScope.runTest {
        val registry = NavigationInterceptorRegistry()
        registry.register(
            destination = TestProfileDestination::class,
            interceptor = {
                kotlinx.coroutines.delay(100L)
                InterceptorResult.Proceed
            }
        )
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            interceptorRegistry = registry,
            coroutineScope = this,
            initialStack = listOf(TestHomeDestination)
        )
        destinator.push(TestProtectedDestination)
        destinator.backstackEntry(TestProtectedDestination)?.lifecycleState = Lifecycle.State.RESUMED

        // Trigger push to TestProfileDestination (slow interceptor)
        destinator.push(TestProfileDestination)

        // User goes back immediately while interceptor is delayed
        destinator.pop()

        // Wait for coroutine/delay to complete
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(
            listOf(TestHomeDestination),
            destinator.backStack
        )
    }

    @Test
    fun `saver correctly restores keys containing delimiter special characters like pipe hash`() = testScope.runTest {
        val registry = NavigationInterceptorRegistry()
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            interceptorRegistry = registry,
            coroutineScope = this,
            initialStack = listOf(TestHomeDestination)
        )

        val searchKey = TestSearchDestination("a|#|b")
        destinator.push(searchKey)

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
            listOf(TestHomeDestination, searchKey),
            restoredDestinator.backStack
        )
    }

    @Test
    fun `push returns false and drops push when target entry cannot navigate and stack size gt 1`() = testScope.runTest {
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            interceptorRegistry = NavigationInterceptorRegistry(),
            coroutineScope = this,
            initialStack = listOf(TestHomeDestination, TestProfileDestination)
        )
        // Make top entry un-resumed (canNavigate = false)
        destinator.backstackEntry(TestProfileDestination)?.lifecycleState = Lifecycle.State.CREATED

        val pushed = destinator.push(TestProtectedDestination)
        assertFalse(pushed)
        assertEquals(
            listOf(TestHomeDestination, TestProfileDestination),
            destinator.backStack
        )
    }

    @Test
    fun `replaceTop succeeds when stack has only one entry`() = testScope.runTest {
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            interceptorRegistry = NavigationInterceptorRegistry(),
            coroutineScope = this,
            initialStack = listOf(TestHomeDestination)
        )

        val replaced = destinator.replaceTop(TestProfileDestination)
        assertTrue(replaced)
        assertEquals(listOf(TestProfileDestination), destinator.backStack)
    }

    @Test
    fun `replaceTop succeeds when stack has only one entry even when unresumed`() = testScope.runTest {
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            interceptorRegistry = NavigationInterceptorRegistry(),
            coroutineScope = this,
            initialStack = listOf(TestHomeDestination)
        )
        destinator.backstackEntry(TestHomeDestination)?.lifecycleState = Lifecycle.State.CREATED

        val replaced = destinator.replaceTop(TestProfileDestination)
        assertTrue(replaced)
        assertEquals(listOf(TestProfileDestination), destinator.backStack)
    }

    @Test
    fun `replaceTop with interceptor when stack has only one entry`() = testScope.runTest {
        val registry = NavigationInterceptorRegistry()
        registry.register(
            destination = TestProfileDestination::class,
            interceptor = { InterceptorResult.Proceed }
        )
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            interceptorRegistry = registry,
            coroutineScope = this,
            initialStack = listOf(TestHomeDestination)
        )

        val replaced = destinator.replaceTop(TestProfileDestination)
        assertTrue(replaced)
        // Wait for coroutine in interceptor to execute
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(listOf(TestProfileDestination), destinator.backStack)
    }

    @Test
    fun `replaceTop fails or behaves correctly when top entry cannot navigate and stack size gt 1`() = testScope.runTest {
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            interceptorRegistry = NavigationInterceptorRegistry(),
            coroutineScope = this,
            initialStack = listOf(TestHomeDestination, TestProfileDestination)
        )
        destinator.backstackEntry(TestProfileDestination)?.lifecycleState = Lifecycle.State.CREATED

        val replaced = destinator.replaceTop(TestProtectedDestination)
        assertFalse(replaced)
        assertEquals(listOf(TestHomeDestination, TestProfileDestination), destinator.backStack)
    }
}
