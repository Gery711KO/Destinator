package com.gery711k.destinator.internal.registry

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.gery711k.destinator.Destinator
import com.gery711k.destinator.entry.NavEntryScope

internal data class NavEntryScopeImpl(
    override val destinator: Destinator,
) : NavEntryScope {

    override var isNavigationInterceptionInProgress by mutableStateOf(false)
}
