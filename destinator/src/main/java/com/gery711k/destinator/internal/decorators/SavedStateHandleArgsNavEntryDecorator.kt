package com.gery711k.destinator.internal.decorators

import android.os.Bundle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.lifecycle.DEFAULT_ARGS_KEY
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.navigation3.runtime.NavEntryDecorator
import androidx.navigation3.runtime.NavKey
import com.gery711k.destinator.utils.getNavKey
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import timber.log.Timber

@Composable
internal fun rememberSavedStateHandleArgsNavEntryDecorator() = remember {
    SavedStateHandleArgsNavEntryDecorator()
}

internal class SavedStateHandleArgsNavEntryDecorator : NavEntryDecorator<NavKey>(
    decorate = { entry ->
        val args = entry.getNavKey()
        val parentOwner = checkNotNull(LocalViewModelStoreOwner.current) {
            "No ViewModelStoreOwner provided when decorating SavedStateHandleArgs"
        }

        val wrappedOwner = remember(parentOwner, entry.contentKey, args) {
            val baseFactory = (parentOwner as? HasDefaultViewModelProviderFactory)
                ?.defaultViewModelProviderFactory
                ?: ViewModelProvider.NewInstanceFactory()
            val baseExtras = (parentOwner as? HasDefaultViewModelProviderFactory)
                ?.defaultViewModelCreationExtras
                ?: CreationExtras.Empty

            val extrasWithArgs = MutableCreationExtras(baseExtras).apply {
                val existingBundle = get(DEFAULT_ARGS_KEY)
                val bundleArgs = (existingBundle?.let { Bundle(it) } ?: Bundle()).apply {
                    runCatching {
                        val serializer = serializer(args::class.java)
                        putString(
                            "nav_key_json",
                            Json.encodeToString(serializer, args)
                        )
                    }.onFailure {
                        Timber.e(it)
                    }
                }
                set(DEFAULT_ARGS_KEY, bundleArgs)
            }

            object : ViewModelStoreOwner, HasDefaultViewModelProviderFactory {
                override val viewModelStore: ViewModelStore
                    get() = parentOwner.viewModelStore

                override val defaultViewModelProviderFactory: ViewModelProvider.Factory
                    get() = baseFactory

                override val defaultViewModelCreationExtras: CreationExtras
                    get() = extrasWithArgs
            }
        }

        CompositionLocalProvider(LocalViewModelStoreOwner provides wrappedOwner) {
            entry.Content()
        }
    }
)
