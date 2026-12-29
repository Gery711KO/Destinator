package com.gery711k.destinator.internal.registry

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.deeplink.DeepLinkMatcher
import androidx.navigation3.runtime.metadata
import com.gery711k.destinator.Destinator
import com.gery711k.destinator.entry.NavEntryInstaller
import com.gery711k.destinator.entry.NavEntryScope
import com.gery711k.destinator.interceptor.NavigationInterceptor
import com.gery711k.destinator.internal.metadatakey.NavArgKey
import kotlin.reflect.KClass

internal class NavEntryInstallerImpl<T : NavKey>(
    val clazz: KClass<T>,
    val interceptor: NavigationInterceptor?,
    val deeplinkMatchers: List<DeepLinkMatcher<NavKey, *>>,
    val metadata: (T) -> Map<String, Any>,
    val content: @Composable NavEntryScope.(T) -> Unit
) : NavEntryInstaller {

    override fun register(registry: Destinator.Registry) {
        if (deeplinkMatchers.isNotEmpty()) {
            registry.deeplinkRegistry.register(*deeplinkMatchers.toTypedArray())
        }
        registry.interceptorRegistry.register(
            destination = clazz,
            interceptor = interceptor
        )
    }

    override fun install(
        navigator: Destinator,
        registry: Destinator.Registry,
        scope: EntryProviderScope<NavKey>
    ) {
        scope.addEntryProvider(
            clazz = clazz,
            metadata = { key ->
                metadata(key) + metadata {
                    put(NavArgKey, key)
                }
            },
            content = { args ->
                val navScope = remember(navigator) {
                    NavEntryScopeImpl(navigator)
                }.apply {
                    isNavigationInterceptionInProgress =
                        registry.interceptorRegistry.isIntercepting
                }
                content(navScope, args)
            }
        )
    }
}
