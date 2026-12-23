package com.gery711k.destinator

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.deeplink.DeepLinkMatcher
import androidx.navigation3.runtime.metadata
import com.gery711k.destinator.deeplink.DeeplinkRegistry
import com.gery711k.destinator.entry.NavEntryInstaller
import com.gery711k.destinator.entry.NavEntryScope
import com.gery711k.destinator.entry.RedirectingDestination
import com.gery711k.destinator.internal.DefaultDestinator
import com.gery711k.destinator.internal.metadatakey.NavArgKey
import com.gery711k.destinator.internal.registry.NavEntryInstallerImpl
import com.gery711k.destinator.internal.registry.NavEntryScopeImpl
import com.gery711k.destinator.options.PopOptions
import kotlinx.serialization.Serializable
import org.koin.core.annotation.Qualifier
import org.koin.core.annotation.Single
import kotlin.reflect.KClass

/**
 * Interface defining the navigation operations and state management for the application.
 *
 * It manages a backstack of [NavKey]s and provides methods for forward and backward navigation.
 */
@Stable
interface Destinator {

    /**
     * The current stack of navigation keys representing the history of screens.
     * The last element in the list represents the currently active screen.
     */
    val backStack: List<NavKey>

    /**
     * Represents the key of the screen currently at the top of the [backStack].
     */
    val currentDestination: NavKey

    /**
     * Navigates to a new destination by adding the provided [NavKey] to the backstack.
     * The navigation only occurs if the current state allows navigation (e.g., the current screen is loaded).
     *
     * @param destination The key representing the destination screen to navigate to.
     * @param singleTop If true the same screen can only be on top once. Otherwise, there can be multiple
     * instances of the same screen on top of the backstack.
     * @param popOptions Sets the [PopOptions] for [destination] that is used when calling [Destinator.pop].
     */
    fun push(
        destination: NavKey,
        singleTop: Boolean = true,
        popOptions: PopOptions? = null
    )

    /**
     * Navigates one step back in the backstack or to a specific destination.
     *
     * @return `true` if the backstack was successfully modified, `false` if the
     * backstack contains only the start destination or if navigation is currently disabled.
     */
    fun pop(): Boolean

    /**
     * Navigates one step back in the backstack or to a specific destination.
     *
     * @param toDestination The optional [NavKey] to navigate back to. If provided, the backstack is
     * popped until this destination is reached. If null, only the top entry is removed.
     * @param inclusive Whether to also pop the [toDestination] screen when navigating back.
     * @return `true` if the backstack was successfully modified, `false` if the
     * backstack contains only the start destination or if navigation is currently disabled.
     */
    fun pop(
        toDestination: NavKey,
        inclusive: Boolean = false,
    ): Boolean

    /**
     * Replaces the current screen at the top of the backstack [with] the provided [NavKey].
     *
     * This operation removes the last entry and adds the new one, ensuring the backstack
     * size remains the same.
     *
     * @param with The key representing the new destination screen.
     */
    fun replaceTop(with: NavKey)

    /**
     * Resets the entire navigation stack and puts [destination] on top in order.
     *
     * @param destination screen or list of screens to put on the navigation stack.
     */
    fun resetTo(vararg destination: NavKey)

    /**
     * Navigates on the backstack with a redirected [destination]
     *
     * @param destination A redirection with [RedirectingDestination.initial] and [RedirectingDestination.redirectTo] params.
     * @param cleanStack If true the back stack is cleared and the redirection happens on an empty backstack.
     */
    fun redirected(
        destination: RedirectingDestination,
        cleanStack: Boolean,
    )

    /**
     * Attempts to redirect the current screen.
     *
     * @return true if the redirect succeeded otherwise false.
     */
    fun redirect(): Boolean

    /**
     * Returns whether navigation is allowed on [currentDestination] or not.
     */
    fun isNavigationAllowed(): State<Boolean>

    /**
     * A registry class that serves as a central collection point for all [NavEntryInstaller] instances.
     *
     * This class is managed as a singleton by Koin and automatically aggregates all registered
     * navigation entries provided in the dependency graph, allowing the navigation system
     * to dynamically discover and configure routes.
     *
     * @property navEntryInstallers The list of all registered navigation modules and their configurations.
     */
    class Registry(
        val navEntryInstallers: List<NavEntryInstaller>,
        val deeplinkRegistry: DeeplinkRegistry = DeeplinkRegistry(),
    )

    companion object {

        /**
         * Creates and returns an instance of the [Destinator] with the specified starting destination
         * and available navigation entries.
         *
         * @param startDestination The initial [NavKey] to be placed on the backstack.
         * @return A new [Destinator] instance initialized with the provided configuration.
         */
        fun create(startDestination: NavKey): Destinator = DefaultDestinator(
            startDestination = startDestination
        )

        /**
         * Creates a [NavEntryInstaller] for the reified navigation key type [T].
         *
         * @param T The type of [NavKey] representing the destination.
         * @param metadata Optional builder block to configure additional navigation metadata.
         * @param content The composable content to render for destination [T].
         *
         * @sample NavigationSample
         */
        inline fun <reified T : NavKey> navEntryInstaller(
            vararg deeplinkMatcher: DeepLinkMatcher<NavKey, *> = emptyArray(),
            noinline metadata: (T) -> Map<String, Any> = { emptyMap() },
            noinline content: @Composable NavEntryScope.(T) -> Unit
        ) = navEntryInstaller(
            clazz = T::class,
            deeplinkMatcher = deeplinkMatcher,
            metadata = metadata,
            content = content
        )

        /**
         * Creates a [NavEntryInstaller] for the specified navigation key class [clazz].
         *
         * @param T The type of [NavKey] representing the destination.
         * @param clazz The [KClass] of the navigation key.
         * @param metadata Optional builder block to configure additional navigation metadata.
         * @param content The composable content to render for destination [T].
         *
         * @sample NavigationSample
         */
        fun <T : NavKey> navEntryInstaller(
            clazz: KClass<T>,
            vararg deeplinkMatcher: DeepLinkMatcher<NavKey, *> = emptyArray(),
            metadata: (T) -> Map<String, Any> = { emptyMap() },
            content: @Composable NavEntryScope.(T) -> Unit
        ): NavEntryInstaller {
            return NavEntryInstallerImpl(
                entry = { navigator, deeplinkRegistry ->
                    deeplinkRegistry.register(*deeplinkMatcher)
                    addEntryProvider(
                        clazz = clazz,
                        metadata = { key ->
                            metadata(key) + metadata {
                                put(NavArgKey, key)
                            }
                        },
                        content = {
                            val scope = remember(navigator) {
                                NavEntryScopeImpl(navigator)
                            }
                            content(scope, it)
                        }
                    )
                }
            )
        }
    }
}

object NavigationSample {

    @Serializable
    class SampleDestination : NavKey

    /**
     * **IMPORTANT**: Always annotate with [Single] and [Qualifier] in the DI module.
     */
    @Single
    @Qualifier(SampleDestination::class)
    fun sampleScreen() = Destinator.navEntryInstaller<SampleDestination> {
        Text("Preview content")
    }
}
