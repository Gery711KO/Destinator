package com.gery711k.destinator.internal.scene

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.rememberLifecycleOwner
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.scene.OverlayScene

/**
 *  An [OverlayScene] that renders the last entry from [entries] within a [ModalBottomSheet].
 */
internal data class BottomSheetScene<T : Any>(
    override val key: T,
    override val previousEntries: List<NavEntry<T>>,
    override val overlaidEntries: List<NavEntry<T>>,
    override val entries: List<NavEntry<T>>,
    private val modalBottomSheetProperties: ModalBottomSheetProperties,
    private val onBack: () -> Unit,
    private val onRemoveSheet: (key: T) -> Unit,
) : OverlayScene<T> {

    private var isSheetShown = false
    private lateinit var currentSheetState: SheetState
    private val entry = entries.last()

    override val content: @Composable (() -> Unit) = {
        currentSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val lifecycleOwner = rememberLifecycleOwner()

        DisposableEffect(currentSheetState.isVisible) {
            onDispose {
                if (currentSheetState.isVisible) {
                    isSheetShown = true
                } else {
                    if (isSheetShown) {
                        onRemoveSheet(key)
                    }
                }
            }
        }

        ModalBottomSheet(
            onDismissRequest = onBack,
            properties = modalBottomSheetProperties,
            sheetState = currentSheetState,
            containerColor = MaterialTheme.colorScheme.background,
        ) {
            key(key) {
                CompositionLocalProvider(LocalLifecycleOwner provides lifecycleOwner) {
                    entry.Content()
                }
            }
        }
    }

    override suspend fun onRemove() {
        currentSheetState.hide()
    }
}
