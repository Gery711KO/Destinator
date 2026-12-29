package com.gery711k.destinator

import androidx.navigation3.runtime.NavKey
import com.gery711k.destinator.internal.DefaultDestinator
import com.gery711k.destinator.strategy.BottomSheetSceneStrategy
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafeNavigationTest {

    @Serializable
    object RegularDest : NavKey

    @Serializable
    object BottomSheetDest : NavKey

    private val testScope = TestScope()

    private val registry = Destinator.Registry(
        listOf(
            Destinator.navEntryInstaller<RegularDest> { },
            Destinator.navEntryInstaller<BottomSheetDest>(
                metadata = { BottomSheetSceneStrategy.bottomSheet() }
            ) { }
        )
    )

    @Test
    fun `isBottomSheet correctly identifies bottom sheets`() {
        assertFalse(registry.isBottomSheet(RegularDest))
        assertTrue(registry.isBottomSheet(BottomSheetDest))
    }

    @Test
    fun `resetTo succeeds when bottom sheet is at the end`() = testScope.runTest {
        val destinator = DefaultDestinator(
            startDestination = RegularDest,
            coroutineScope = this,
            registry = registry
        )
        destinator.resetTo(RegularDest, BottomSheetDest)
        assertTrue(destinator.backStack.size == 2)
        assertTrue(registry.isBottomSheet(destinator.backStack.last()))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `resetTo throws exception when bottom sheet is not at the end`() = testScope.runTest {
        val destinator = DefaultDestinator(
            startDestination = RegularDest,
            coroutineScope = this,
            registry = registry
        )
        destinator.resetTo(BottomSheetDest, RegularDest)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `resetTo throws exception when single destination is a bottom sheet`() = testScope.runTest {
        val destinator = DefaultDestinator(
            startDestination = RegularDest,
            coroutineScope = this,
            registry = registry
        )
        destinator.resetTo(BottomSheetDest)
    }
}
