package com.gery711k.destinator.internal

import androidx.compose.runtime.saveable.SaverScope
import androidx.lifecycle.Lifecycle
import androidx.navigation3.runtime.NavKey
import com.gery711k.destinator.Destinator
import com.gery711k.destinator.interceptor.InterceptorResult
import com.gery711k.destinator.navEntryInstaller
import com.gery711k.destinator.observer.DestinatorObserver
import com.gery711k.destinator.options.PopOptions
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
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
object TestBottomSheetDestination : NavKey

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
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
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
        var loggedIn = false
        val registry = Destinator.Registry(
            listOf(
                Destinator.navEntryInstaller<TestProfileDestination>(
                    intercept = {
                        if (loggedIn) InterceptorResult.Proceed else {
                            loggedIn = true
                            InterceptorResult.Redirect(
                                destination = TestLoginDestination,
                                removeFromBackstackAfterCompleted = true
                            )
                        }
                    }
                ) { }
            )
        )

        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            coroutineScope = this,
            registry = registry,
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
        val registry = Destinator.Registry(
            listOf(
                Destinator.navEntryInstaller<TestProfileDestination>(
                    intercept = { InterceptorResult.Block }
                ) { }
            )
        )

        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            coroutineScope = this,
            registry = registry,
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
        var loggedIn = false
        val registry = Destinator.Registry(
            listOf(
                Destinator.navEntryInstaller<TestProfileDestination>(
                    intercept = {
                        if (loggedIn) InterceptorResult.Proceed else {
                            loggedIn = true
                            InterceptorResult.Redirect(
                                destination = TestLoginDestination,
                                removeFromBackstackAfterCompleted = true
                            )
                        }
                    }
                ) { }
            )
        )

        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            coroutineScope = this,
            registry = registry,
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
        var loggedIn = false
        val registry = Destinator.Registry(
            listOf(
                Destinator.navEntryInstaller<TestProfileDestination>(
                    intercept = {
                        if (loggedIn) InterceptorResult.Proceed else {
                            loggedIn = true
                            InterceptorResult.Redirect(
                                destination = TestLoginDestination,
                                removeFromBackstackAfterCompleted = true
                            )
                        }
                    }
                ) { },
                Destinator.navEntryInstaller<TestProtectedDestination>(
                    intercept = { InterceptorResult.Block }
                ) { }
            )
        )

        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            coroutineScope = this,
            registry = registry,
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
        var loggedIn = false
        val registry = Destinator.Registry(
            listOf(
                Destinator.navEntryInstaller<TestProfileDestination>(
                    intercept = {
                        if (loggedIn) InterceptorResult.Proceed else {
                            loggedIn = true
                            InterceptorResult.Redirect(
                                destination = TestLoginDestination,
                                removeFromBackstackAfterCompleted = true
                            )
                        }
                    }
                ) { }
            )
        )

        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            coroutineScope = this,
            registry = registry,
        )

        destinator.resetTo(TestHomeDestination, TestProfileDestination, TestProtectedDestination)

        assertEquals(
            listOf(TestHomeDestination, TestLoginDestination),
            destinator.backStack
        )
    }

    @Test
    fun `saver correctly restores nested class keys pendingResumeTarget and PopOptions`() = testScope.runTest {
        var loggedIn = false
        val registry = Destinator.Registry(
            listOf(
                Destinator.navEntryInstaller<TestOuter.Inner>(
                    intercept = {
                        if (loggedIn) InterceptorResult.Proceed else {
                            loggedIn = true
                            InterceptorResult.Redirect(
                                destination = TestLoginDestination,
                                removeFromBackstackAfterCompleted = true
                            )
                        }
                    }
                ) { }
            )
        )

        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            coroutineScope = this,
            registry = registry,
            initialStack = listOf(TestHomeDestination)
        )

        destinator.push(
            destination = TestOuter.Inner,
            singleTop = true,
            popOptions = PopOptions(popTo = TestHomeDestination, inclusive = false)
        )

        val saver = DefaultDestinator.saver(
            startDestination = TestHomeDestination,
            coroutineScope = this,
            registry = registry
        )

        val savedList = with(saver) {
            SaverScope { true }.save(destinator)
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
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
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
        val registry = Destinator.Registry(
            listOf(
                Destinator.navEntryInstaller<TestProfileDestination>(
                    intercept = {
                        delay(100L)
                        InterceptorResult.Proceed
                    }
                ) { }
            )
        )
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            coroutineScope = this,
            registry = registry,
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
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            coroutineScope = this,
            initialStack = listOf(TestHomeDestination)
        )

        val searchKey = TestSearchDestination("a|#|b")
        destinator.push(searchKey)

        val saver = DefaultDestinator.saver(
            startDestination = TestHomeDestination,
            coroutineScope = this
        )

        val savedList = with(saver) {
            SaverScope { true }.save(destinator)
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
            coroutineScope = this,
            initialStack = listOf(TestHomeDestination, TestProfileDestination)
        )
        // Make top entry un-resumed (canNavigate = false)
        destinator.backstackEntry(TestProfileDestination)?.lifecycleState = Lifecycle.State.CREATED

        destinator.push(TestProtectedDestination)
        assertEquals(
            listOf(TestHomeDestination, TestProfileDestination),
            destinator.backStack
        )
    }

    @Test
    fun `replaceTop succeeds when stack has only one entry`() = testScope.runTest {
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            coroutineScope = this,
            initialStack = listOf(TestHomeDestination)
        )

        destinator.replaceTop(TestProfileDestination)
        assertEquals(listOf(TestProfileDestination), destinator.backStack)
    }

    @Test
    fun `replaceTop succeeds when stack has only one entry even when unresumed`() = testScope.runTest {
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            coroutineScope = this,
            initialStack = listOf(TestHomeDestination)
        )
        destinator.backstackEntry(TestHomeDestination)?.lifecycleState = Lifecycle.State.CREATED

        destinator.replaceTop(TestProfileDestination)
        assertEquals(listOf(TestProfileDestination), destinator.backStack)
    }

    @Test
    fun `replaceTop with interceptor when stack has only one entry`() = testScope.runTest {
        val registry = Destinator.Registry(
            listOf(
                Destinator.navEntryInstaller<TestProfileDestination>(
                    intercept = { InterceptorResult.Proceed }
                ) { }
            )
        )
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            coroutineScope = this,
            registry = registry,
            initialStack = listOf(TestHomeDestination)
        )

        destinator.replaceTop(TestProfileDestination)
        // Wait for coroutine in interceptor to execute
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(listOf(TestProfileDestination), destinator.backStack)
    }

    @Test
    fun `replaceTop fails or behaves correctly when top entry cannot navigate and stack size gt 1`() = testScope.runTest {
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            coroutineScope = this,
            initialStack = listOf(TestHomeDestination, TestProfileDestination)
        )
        destinator.backstackEntry(TestProfileDestination)?.lifecycleState = Lifecycle.State.CREATED

        destinator.replaceTop(TestProtectedDestination)

        assertEquals(listOf(TestHomeDestination, TestProfileDestination), destinator.backStack)
    }

    @Test
    fun `going back during a slow deep link interceptor is kept`() = testScope.runTest {
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            coroutineScope = this,
            registry = slowInterceptorFor(TestProfileDestination),
            initialStack = listOf(TestHomeDestination, TestProtectedDestination)
        )
        destinator.backstackEntry(TestProtectedDestination)?.lifecycleState = Lifecycle.State.RESUMED

        destinator.processDeeplinkResult(
            createTestBackStackMatchResult(listOf(TestProfileDestination)),
            clearStack = false
        )
        assertTrue(destinator.pop())
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(listOf(TestHomeDestination, TestProfileDestination), destinator.backStack)
    }

    @Test
    fun `deep link during a slow interceptor is not dropped`() = testScope.runTest {
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            coroutineScope = this,
            registry = slowInterceptorFor(TestProfileDestination)
        )

        destinator.push(TestProfileDestination)
        destinator.processDeeplinkResult(
            createTestBackStackMatchResult(listOf(TestProtectedDestination)),
            clearStack = false
        )
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(
            listOf(TestHomeDestination, TestProfileDestination, TestProtectedDestination),
            destinator.backStack
        )
    }

    @Test
    fun `saver restores inclusive PopOptions`() = testScope.runTest {
        val registry = Destinator.Registry(emptyList())
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            coroutineScope = this,
            initialStack = listOf(TestHomeDestination, TestProfileDestination)
        )
        destinator.backstackEntry(TestProfileDestination)?.lifecycleState = Lifecycle.State.RESUMED
        destinator.push(
            destination = TestProtectedDestination,
            popOptions = PopOptions(popTo = TestProfileDestination, inclusive = true)
        )

        val saver = DefaultDestinator.saver(TestHomeDestination, this, registry)
        val saved = with(saver) { SaverScope { true }.save(destinator) }
        val restored = saver.restore(saved!!) as DefaultDestinator
        restored.backstackEntry(TestProtectedDestination)?.lifecycleState = Lifecycle.State.RESUMED

        assertTrue(restored.pop())
        assertEquals(listOf(TestHomeDestination), restored.backStack)
    }

    @Test
    fun `redirect keeps the redirect screen until the interceptor allows the target`() = testScope.runTest {
        var loggedIn = false
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            coroutineScope = this,
            registry = loginInterceptor { loggedIn }
        )
        destinator.push(TestProfileDestination)
        assertEquals(listOf(TestHomeDestination, TestLoginDestination), destinator.backStack)

        assertTrue(destinator.redirect())
        assertEquals(listOf(TestHomeDestination, TestLoginDestination), destinator.backStack)

        loggedIn = true
        assertTrue(destinator.redirect())
        assertEquals(listOf(TestHomeDestination, TestProfileDestination), destinator.backStack)
    }

    @Test
    fun `redirect never empties the stack when the redirect screen is the root`() = testScope.runTest {
        var loggedIn = false
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            coroutineScope = this,
            registry = loginInterceptor { loggedIn }
        )
        destinator.resetTo(TestProfileDestination)
        assertEquals(listOf(TestLoginDestination), destinator.backStack)

        destinator.redirect()
        assertEquals(listOf(TestLoginDestination), destinator.backStack)

        loggedIn = true
        destinator.redirect()
        assertEquals(listOf(TestProfileDestination), destinator.backStack)
    }

    @Test
    fun `redirect screen stays when the target is blocked`() = testScope.runTest {
        var result: InterceptorResult = InterceptorResult.Redirect(
            destination = TestLoginDestination,
            removeFromBackstackAfterCompleted = true
        )
        val registry = Destinator.Registry(
            listOf(
                Destinator.navEntryInstaller(
                    clazz = TestProfileDestination::class,
                    intercept = { result }
                ) { }
            )
        )
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            coroutineScope = this,
            registry = registry
        )
        destinator.resetTo(TestProfileDestination)

        result = InterceptorResult.Block
        destinator.redirect()

        assertEquals(listOf(TestLoginDestination), destinator.backStack)
    }

    @Test
    fun `leaving the redirect screen during a slow interceptor cancels the redirect`() = testScope.runTest {
        var loggedIn = false
        val registry = Destinator.Registry(
            listOf(
                Destinator.navEntryInstaller<TestProfileDestination>(
                    intercept = {
                        if (loggedIn) {
                            delay(100L)
                            InterceptorResult.Proceed
                        } else {
                            InterceptorResult.Redirect(TestLoginDestination, removeFromBackstackAfterCompleted = true)
                        }
                    }
                ) { }
            )
        )
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            coroutineScope = this,
            registry = registry
        )
        destinator.push(TestProfileDestination)
        destinator.backstackEntry(TestLoginDestination)?.lifecycleState = Lifecycle.State.RESUMED

        loggedIn = true
        destinator.redirect()
        assertTrue(destinator.pop())
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(listOf(TestHomeDestination), destinator.backStack)
    }

    @Test
    fun `pop toDestination calls onRootPop only when it would pop the root`() = testScope.runTest {
        var rootPops = 0
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            coroutineScope = this,
            onRootPop = { rootPops++ }
        )

        assertFalse(destinator.pop(toDestination = TestHomeDestination, inclusive = false))
        assertFalse(destinator.pop(toDestination = TestProfileDestination, inclusive = true))
        assertEquals(0, rootPops)

        assertFalse(destinator.pop(toDestination = TestHomeDestination, inclusive = true))
        assertEquals(1, rootPops)
    }

    @Test
    fun `resetTo during a slow interceptor is not dropped`() = testScope.runTest {
        val registry = Destinator.Registry(
            listOf(
                Destinator.navEntryInstaller<TestProfileDestination>(
                    intercept = {
                        delay(100L)
                        InterceptorResult.Proceed
                    }
                ) { },
                Destinator.navEntryInstaller<TestLoginDestination>(
                    intercept = { InterceptorResult.Proceed }
                ) { }
            )
        )
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            coroutineScope = this,
            registry = registry
        )

        destinator.push(TestProfileDestination)
        destinator.resetTo(TestLoginDestination)
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(listOf(TestLoginDestination), destinator.backStack)
    }

    @Test
    fun `navigation dropped because an interceptor is running returns false`() = testScope.runTest {
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            coroutineScope = this,
            registry = slowInterceptorFor(TestProfileDestination)
        )

        assertTrue(destinator.push(TestProfileDestination))
        assertFalse(destinator.push(TestProfileDestination))
        assertFalse(destinator.replaceTop(TestProfileDestination))
        testDispatcher.scheduler.advanceUntilIdle()

        assertEquals(listOf(TestHomeDestination, TestProfileDestination), destinator.backStack)
    }

    @Test
    fun `redirect returns false while an interceptor is running`() = testScope.runTest {
        var loggedIn = false
        val registry = Destinator.Registry(
            listOf(
                Destinator.navEntryInstaller<TestProfileDestination>(
                    intercept = {
                        if (loggedIn) {
                            InterceptorResult.Proceed
                        } else {
                            InterceptorResult.Redirect(TestLoginDestination, removeFromBackstackAfterCompleted = true)
                        }
                    }
                ) { },
                Destinator.navEntryInstaller<TestProtectedDestination>(
                    intercept = {
                        delay(100L)
                        InterceptorResult.Block
                    }
                ) { }
            )
        )
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            coroutineScope = this,
            registry = registry
        )
        destinator.push(TestProfileDestination)
        destinator.backstackEntry(TestLoginDestination)?.lifecycleState = Lifecycle.State.RESUMED
        loggedIn = true

        assertTrue(destinator.push(TestProtectedDestination))
        assertFalse(destinator.redirect())
        testDispatcher.scheduler.advanceUntilIdle()

        assertTrue(destinator.redirect())
        assertEquals(listOf(TestHomeDestination, TestProfileDestination), destinator.backStack)
    }

    @Test
    fun `intercepted push returns false when the current screen cannot navigate`() = testScope.runTest {
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            coroutineScope = this,
            registry = loginInterceptor { true },
            initialStack = listOf(TestHomeDestination, TestProtectedDestination)
        )

        assertFalse(destinator.push(TestProfileDestination))
        assertFalse(destinator.replaceTop(TestProfileDestination))
        assertEquals(listOf(TestHomeDestination, TestProtectedDestination), destinator.backStack)
    }

    @Test
    fun `redirect to the screen already on top remembers the target`() = testScope.runTest {
        listOf<(DefaultDestinator) -> Boolean>(
            { it.push(TestProfileDestination) },
            { it.replaceTop(TestProfileDestination) }
        ).forEach { navigate ->
            var loggedIn = false
            val destinator = DefaultDestinator(
                startDestination = TestHomeDestination,
                coroutineScope = this,
                registry = loginInterceptor { loggedIn },
                initialStack = listOf(TestHomeDestination, TestLoginDestination)
            )
            destinator.backstackEntry(TestLoginDestination)?.lifecycleState = Lifecycle.State.RESUMED

            navigate(destinator)
            assertEquals(listOf(TestHomeDestination, TestLoginDestination), destinator.backStack)
            assertTrue(destinator.isNavigationAllowed().value)

            loggedIn = true
            assertTrue(destinator.redirect())
            assertEquals(listOf(TestHomeDestination, TestProfileDestination), destinator.backStack)
        }
    }

    @Test
    fun `mutate adds removes and replaces correctly`() = testScope.runTest {
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            coroutineScope = this,
            initialStack = listOf(TestHomeDestination, TestProfileDestination)
        )
        destinator.backstackEntry(TestProfileDestination)?.lifecycleState = Lifecycle.State.RESUMED

        destinator.mutate {
            add(TestLoginDestination, TestProtectedDestination)
        }
        destinator.backstackEntry(TestProtectedDestination)?.lifecycleState = Lifecycle.State.RESUMED
        assertEquals(listOf(TestHomeDestination, TestProfileDestination, TestLoginDestination, TestProtectedDestination), destinator.backStack)

        destinator.mutate {
            replace(TestProfileDestination, TestLoginDestination)
        }
        assertEquals(listOf(TestHomeDestination, TestLoginDestination, TestLoginDestination, TestProtectedDestination), destinator.backStack)

        destinator.mutate {
            remove(TestLoginDestination)
        }
        assertEquals(listOf(TestHomeDestination, TestLoginDestination, TestProtectedDestination), destinator.backStack)
    }

    @Test
    fun `pushing destination under bottom sheet pops the sheet and prevents duplicate`() = testScope.runTest {
        val bottomSheetRegistry = Destinator.Registry(
            listOf(
                Destinator.navEntryInstaller<TestBottomSheetDestination>(
                    metadata = { com.gery711k.destinator.strategy.BottomSheetSceneStrategy.bottomSheet() }
                ) { }
            )
        )
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            coroutineScope = this,
            registry = bottomSheetRegistry,
            initialStack = listOf(TestHomeDestination, TestProtectedDestination, TestBottomSheetDestination)
        )
        destinator.backstackEntry(TestProtectedDestination)?.lifecycleState = Lifecycle.State.RESUMED
        destinator.backstackEntry(TestBottomSheetDestination)?.lifecycleState = Lifecycle.State.RESUMED

        assertTrue(destinator.push(TestProtectedDestination))
        assertEquals(listOf(TestHomeDestination, TestProtectedDestination), destinator.backStack)
    }

    @Test
    fun `pop with consecutive identical destinations pops top instance correctly`() = testScope.runTest {
        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            coroutineScope = this,
            initialStack = listOf(TestHomeDestination, TestProfileDestination, TestProfileDestination)
        )
        destinator.backstackEntry(TestProfileDestination)?.lifecycleState = Lifecycle.State.RESUMED

        assertTrue(destinator.pop())
        assertEquals(listOf(TestHomeDestination, TestProfileDestination), destinator.backStack)
    }

    @Test
    fun `navigation observers receive callbacks for navigation lifecycle events`() = testScope.runTest {
        val pushedList = mutableListOf<NavKey>()
        val poppedList = mutableListOf<Pair<NavKey, NavKey>>()
        val replacedList = mutableListOf<Pair<NavKey, NavKey>>()
        val resetList = mutableListOf<List<NavKey>>()
        val interceptedList = mutableListOf<Pair<NavKey, NavKey>>()
        val stackChangesList = mutableListOf<List<NavKey>>()

        val observer = object : DestinatorObserver {
            override fun onBackStackChanged(backStack: List<NavKey>) {
                stackChangesList.add(backStack)
            }

            override fun onPushed(destination: NavKey) {
                pushedList.add(destination)
            }

            override fun onPopped(destination: NavKey, popped: NavKey) {
                poppedList.add(destination to popped)
            }

            override fun onReplaced(oldDestination: NavKey, newDestination: NavKey) {
                replacedList.add(oldDestination to newDestination)
            }

            override fun onReset(destinations: List<NavKey>) {
                resetList.add(destinations)
            }

            override fun onIntercepted(target: NavKey, redirectedTo: NavKey) {
                interceptedList.add(target to redirectedTo)
            }
        }

        val registry = Destinator.Registry(
            navEntryInstallers = listOf(
                Destinator.navEntryInstaller<TestProfileDestination>(
                    intercept = { InterceptorResult.Redirect(TestLoginDestination, removeFromBackstackAfterCompleted = false) }
                ) { }
            ),
            observers = listOf(observer)
        )

        val destinator = DefaultDestinator(
            startDestination = TestHomeDestination,
            coroutineScope = this,
            registry = registry
        )

        // Push
        destinator.push(TestProtectedDestination)
        destinator.backstackEntry(TestProtectedDestination)?.lifecycleState = Lifecycle.State.RESUMED
        assertEquals(listOf(TestProtectedDestination), pushedList)

        // Replace
        destinator.replaceTop(TestLoginDestination)
        destinator.backstackEntry(TestLoginDestination)?.lifecycleState = Lifecycle.State.RESUMED
        assertEquals(listOf(TestProtectedDestination to TestLoginDestination), replacedList)

        // Pop
        destinator.pop()
        assertEquals(listOf(TestHomeDestination to TestLoginDestination), poppedList)

        // Reset
        destinator.resetTo(TestHomeDestination, TestProtectedDestination)
        destinator.backstackEntry(TestProtectedDestination)?.lifecycleState = Lifecycle.State.RESUMED
        assertEquals(listOf(listOf(TestHomeDestination, TestProtectedDestination)), resetList)

        // Intercepted
        destinator.push(TestProfileDestination)
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(listOf(TestProfileDestination to TestLoginDestination), interceptedList)

        // Sequence processing (deeplink / redirect)
        pushedList.clear()
        destinator.processDeeplinkResult(
            createTestBackStackMatchResult(listOf(TestProtectedDestination)),
            clearStack = false
        )
        testDispatcher.scheduler.advanceUntilIdle()
        assertEquals(listOf(TestProtectedDestination), pushedList)
        assertTrue(stackChangesList.isNotEmpty())
    }

    private fun slowInterceptorFor(destination: NavKey) = Destinator.Registry(
        listOf(
            Destinator.navEntryInstaller(
                clazz = destination::class,
                intercept = {
                    delay(100L)
                    InterceptorResult.Proceed
                }
            ) { }
        )
    )

    private fun loginInterceptor(isLoggedIn: () -> Boolean) = Destinator.Registry(
        listOf(
            Destinator.navEntryInstaller<TestProfileDestination>(
                intercept = {
                    if (isLoggedIn()) {
                        InterceptorResult.Proceed
                    } else {
                        InterceptorResult.Redirect(TestLoginDestination, removeFromBackstackAfterCompleted = true)
                    }
                }
            ) { }
        )
    )
}
