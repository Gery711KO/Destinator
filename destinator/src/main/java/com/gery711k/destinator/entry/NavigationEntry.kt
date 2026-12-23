package com.gery711k.destinator.entry

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.gery711k.destinator.Destinator
import com.gery711k.destinator.deeplink.DeeplinkRegistry

/**
 * Installer interface for registering navigation entries within an [EntryProviderScope].
 */
interface NavEntryInstaller {
    /**
     * Installs navigation entries into the given [scope].
     */
    fun install(
        navigator: Destinator,
        deeplinkRegistry: DeeplinkRegistry,
        scope: EntryProviderScope<NavKey>
    )
}

/**
 * Scope that is available inside a [NavEntryInstaller]'s install block.
 *
 * @property navigator Navigator used for navigation between screens.
 */
interface NavEntryScope {

    val navigator: Destinator
}
