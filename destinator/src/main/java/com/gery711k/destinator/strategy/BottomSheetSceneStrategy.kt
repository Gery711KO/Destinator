package com.gery711k.destinator.strategy

import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.NavMetadataKey
import androidx.navigation3.runtime.get
import androidx.navigation3.runtime.metadata
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope
import com.gery711k.destinator.Destinator
import com.gery711k.destinator.internal.DefaultDestinator
import com.gery711k.destinator.internal.scene.BottomSheetScene
import com.gery711k.destinator.utils.getNavKey

/**
 * A [SceneStrategy] that displays entries that have added [bottomSheet] to their [NavEntry.metadata]
 * within a [ModalBottomSheet] instance.
 *
 * This strategy should always be added before any non-overlay scene strategies.
 */
class BottomSheetSceneStrategy(
    private val destinator: Destinator
) : SceneStrategy<NavKey> {

    /**
     * Calculates the scene for the current entry stack, returning a [BottomSheetScene]
     * if the top entry has bottom sheet metadata.
     */
    override fun SceneStrategyScope<NavKey>.calculateScene(
        entries: List<NavEntry<NavKey>>
    ): Scene<NavKey>? {
        val lastEntry = entries.lastOrNull() ?: return null
        val navigator = destinator as DefaultDestinator

        val bottomSheetProperties = lastEntry.metadata[BottomSheetKey] ?: return null

        val sheetEntries = entries.takeLastWhile { entry ->
            entry.metadata[BottomSheetKey] != null && destinator.backStack.contains(entry.getNavKey())
        }

        val underlyingEntries = entries.dropLast(sheetEntries.size)

        return BottomSheetScene(
            key = lastEntry.getNavKey(),
            previousEntries = underlyingEntries,
            overlaidEntries = underlyingEntries,
            entries = sheetEntries,
            modalBottomSheetProperties = bottomSheetProperties,
            onBack = onBack,
            onRemoveSheet = {
                navigator.mutate {
                    remove(it)
                }
            }
        )
    }

    companion object {

        /**
         * Metadata key marking a destination as a modal bottom sheet.
         */
        object BottomSheetKey : NavMetadataKey<ModalBottomSheetProperties>

        /**
         * Marks an entry metadata as something that should be displayed within a [ModalBottomSheet].
         *
         * @param properties Properties that should be passed to the containing [ModalBottomSheet].
         */
        fun bottomSheet(properties: ModalBottomSheetProperties = ModalBottomSheetProperties()) = metadata {
            put(BottomSheetKey, properties)
        }
    }
}
