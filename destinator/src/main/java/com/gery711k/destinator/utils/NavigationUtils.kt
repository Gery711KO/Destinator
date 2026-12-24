package com.gery711k.destinator.utils

import androidx.lifecycle.SavedStateHandle
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.get
import com.gery711k.destinator.internal.metadatakey.NavArgKey
import kotlinx.serialization.json.Json

/**
 * Extracts a strongly-typed serializable [NavKey] of type [T] from the [SavedStateHandle].
 *
 * @param T The type of [NavKey] to decode.
 * @return The decoded [NavKey] instance.
 * @throws IllegalStateException if no `nav_key_json` is found in the SavedStateHandle.
 */
inline fun <reified T : NavKey> SavedStateHandle.toNavKey(): T {
    val raw = checkNotNull(get<String>("nav_key_json")) {
        "No nav_key_json found in SavedStateHandle for type ${T::class.java.simpleName}"
    }
    return Json.decodeFromString<T>(raw)
}

internal fun NavEntry<NavKey>.getNavKey() = requireNotNull(metadata[NavArgKey])

