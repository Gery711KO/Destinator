package com.gery711k.destinator.strategy

import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavMetadataKey
import androidx.navigation3.runtime.get
import androidx.navigation3.runtime.metadata
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope
import com.gery711k.destinator.internal.metadatakey.NavArgKey
import com.gery711k.destinator.internal.scene.BottomSheetScene

/**
 * A [SceneStrategy] that displays entries that have added [bottomSheet] to their [NavEntry.metadata]
 * within a [ModalBottomSheet] instance.
 *
 * This strategy should always be added before any non-overlay scene strategies.
 */
class BottomSheetSceneStrategy<T : Any> : SceneStrategy<T> {

    @Suppress("UNCHECKED_CAST")
    override fun SceneStrategyScope<T>.calculateScene(entries: List<NavEntry<T>>): Scene<T>? {
        val lastEntry = entries.lastOrNull() ?: return null
        val bottomSheetProperties = lastEntry.metadata[BottomSheetKey] ?: return null
        val args = lastEntry.metadata[NavArgKey] ?: return null

        return BottomSheetScene(
            key = args as T,
            previousEntries = entries.dropLast(1),
            overlaidEntries = entries.dropLast(1),
            entry = lastEntry,
            modalBottomSheetProperties = bottomSheetProperties,
            onBack = onBack
        )
    }

    companion object {

        object BottomSheetKey : NavMetadataKey<ModalBottomSheetProperties>

        /**
         * Function to be called on the [NavEntry.metadata] to mark this entry as something that
         * should be displayed within a [ModalBottomSheet].
         *
         * @param properties properties that should be passed to the containing [ModalBottomSheet].
         */
        fun bottomSheet(properties: ModalBottomSheetProperties = ModalBottomSheetProperties()) = metadata {
            put(BottomSheetKey, properties)
        }
    }
}
