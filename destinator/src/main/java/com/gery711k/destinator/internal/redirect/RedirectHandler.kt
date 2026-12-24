package com.gery711k.destinator.internal.redirect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.navigation3.runtime.NavKey
import com.gery711k.destinator.Destinator
import com.gery711k.destinator.entry.RedirectingDestination
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer

@Composable
internal fun rememberRedirectHandler() =
    rememberSaveable(saver = RedirectHandler.saver()) {
        RedirectHandler()
    }

internal class RedirectHandler {

    internal var currentRedirection: RedirectingDestination? = null

    internal fun start(
        destination: RedirectingDestination,
        cleanStack: Boolean,
        navigator: Destinator,
    ) {
        currentRedirection = destination

        if (cleanStack) {
            navigator.resetTo(destination.initial)
        } else {
            navigator.push(destination.initial)
        }
    }

    internal fun redirect(navigator: Destinator): Boolean {
        currentRedirection?.let {
            navigator.replaceTop(it.redirectTo)
            currentRedirection = null

            return true
        }

        return false
    }

    companion object {
        fun saver() = listSaver<RedirectHandler, String>(
            save = { handler ->
                handler.currentRedirection?.let {
                    listOf(
                        it.initial.let { key ->
                            val clazz = key::class.qualifiedName ?: ""
                            val json = Json.encodeToString(serializer(key::class.java), key)
                            "$clazz::$json"
                        },
                        it.redirectTo.let { key ->
                            val clazz = key::class.qualifiedName ?: ""
                            val json = Json.encodeToString(serializer(key::class.java), key)
                            "$clazz::$json"
                        }
                    )
                } ?: emptyList()
            },
            restore = { state ->
                val restored = state.map { rawKey ->
                    val splitIndex = rawKey.indexOf("::")
                    val className = rawKey.substring(0, splitIndex)
                    val json = rawKey.substring(splitIndex + 2)
                    val clazz = Class.forName(className)
                    Json.decodeFromString(serializer(clazz), json) as NavKey
                }

                RedirectHandler().apply {
                    this.currentRedirection =
                        restored.getOrNull(0)?.let { initial ->
                            restored.getOrNull(1)?.let { redirectTo ->
                                RedirectingDestination(initial, redirectTo)
                            }
                        }
                }
            }
        )
    }
}
