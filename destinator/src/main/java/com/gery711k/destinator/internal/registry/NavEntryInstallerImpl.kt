package com.gery711k.destinator.internal.registry

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.gery711k.destinator.Destinator
import com.gery711k.destinator.deeplink.DeeplinkRegistry
import com.gery711k.destinator.entry.NavEntryInstaller

internal class NavEntryInstallerImpl(
    val entry: EntryProviderScope<NavKey>.(Destinator, DeeplinkRegistry) -> Unit
) : NavEntryInstaller {

    override fun install(
        navigator: Destinator,
        deeplinkRegistry: DeeplinkRegistry,
        scope: EntryProviderScope<NavKey>
    ) {
        with(scope) { entry(navigator, deeplinkRegistry) }
    }
}
