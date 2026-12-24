package com.gery711k.destinator.utils

import androidx.lifecycle.SavedStateHandle
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.get
import androidx.navigation3.scene.Scene
import com.gery711k.destinator.internal.metadatakey.NavArgKey
import com.gery711k.destinator.internal.metadatakey.TransitionKey
import com.gery711k.destinator.transition.Transition
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.reflect.KClass

/**
 * Checks if the [NavKey] of this [Scene] is a subclass of or the same class as the specified
 * [transition] class.
 *
 * @param transition The [KClass] to check against the scene's key.
 * @return `true` if the scene's key can be assigned to the given [transition] class,
 * `false` otherwise.
 */
fun <T : @Serializable Transition> Scene<NavKey>.isSubclassOf(transition: KClass<T>): Boolean {
    val navKey = requireNotNull(metadata[NavArgKey])
    return transition.java.isAssignableFrom(navKey::class.java)
}

fun Scene<NavKey>.getTransitionKey() = metadata[TransitionKey]

inline fun <reified T : NavKey> SavedStateHandle.toNavKey(): T {
    val raw = checkNotNull(get<String>("nav_key_json")) {
        "No nav_key_json found in SavedStateHandle for type ${T::class.java.simpleName}"
    }
    return Json.decodeFromString<T>(raw)
}

internal fun NavEntry<NavKey>.getNavKey() = requireNotNull(metadata[NavArgKey])

internal fun NavEntry<NavKey>.getTransitionKey() = metadata[TransitionKey]
