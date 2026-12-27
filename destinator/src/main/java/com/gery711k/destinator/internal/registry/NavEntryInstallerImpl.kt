package com.gery711k.destinator.internal.registry

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import com.gery711k.destinator.Destinator
import com.gery711k.destinator.entry.NavEntryInstaller
import com.gery711k.destinator.interceptor.NavigationInterceptor

internal class NavEntryInstallerImpl(
    val interceptor: NavigationInterceptor?,
    val entry: EntryProviderScope<NavKey>.(Destinator, Destinator.Registry) -> Unit
) : NavEntryInstaller {

    override fun install(
        navigator: Destinator,
        registry: Destinator.Registry,
        scope: EntryProviderScope<NavKey>
    ) {
        scope.entry(navigator, registry)
    }
}
