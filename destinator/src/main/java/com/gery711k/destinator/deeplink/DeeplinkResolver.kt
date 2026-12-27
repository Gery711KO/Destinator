package com.gery711k.destinator.deeplink

import android.content.Intent
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.deeplink.BackStackMatchResult
import androidx.navigation3.runtime.deeplink.DeepLinkMatcher
import androidx.navigation3.runtime.deeplink.DeepLinkRequest
import androidx.navigation3.runtime.deeplink.invoke
import com.gery711k.destinator.Destinator
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Resolver utility that parses incoming Android [Intent]s and resolves them to a [NavKey] destination
 * using the provided [DeeplinkRegistry].
 *
 * @property registry The [DeeplinkRegistry] containing registered deep link matchers.
 */
class DeeplinkResolver(
    val registry: DeeplinkRegistry
) {

    private val _pendingIntent = MutableStateFlow<PendingIntent?>(null)

    /**
     * Offers a new intent (from Activity `onCreate` or `onNewIntent`).
     *
     * @param intent Intent for deep link resolution.
     * @param replaceStack If `true`, the pending deep link will replace the current navigation stack
     * with the resolved destination using [Destinator.resetTo]; otherwise it will be pushed via [Destinator.push].
     */
    fun offerIntent(intent: Intent?, replaceStack: Boolean = false) {
        _pendingIntent.value = intent?.let {
            PendingIntent(
                intent = intent,
                replaceStack = replaceStack
            )
        }
    }

    /**
     * Resolves an incoming intent to a [DeepLinkMatcher.MatchResult], or `null` if no match is found.
     *
     * @param intent The incoming Android [Intent] to resolve.
     * @return The matched [DeepLinkMatcher.MatchResult] or `null` if no registered matcher matched
     * the intent data.
     */
    fun resolve(intent: Intent): DeepLinkMatcher.MatchResult<NavKey>? = registry.find(DeepLinkRequest(intent))

    /**
     * Composable utility that automatically observes and resolves pending deep links
     * using the given [navigator].
     *
     * @param navigator The [Destinator] navigation manager instance to update upon deep link resolution.
     */
    @Composable
    fun ResolvePendingDeeplink(navigator: Destinator) {
        val pending by _pendingIntent.collectAsStateWithLifecycle()
        val activity = LocalActivity.current

        LaunchedEffect(pending) {
            pending?.let { pending ->
                if (pending.intent.data != null) {
                    resolve(pending.intent)?.let { resolved ->
                        navigator.processDeeplinkResult(
                            matchResult = resolved,
                            clearStack = pending.replaceStack
                        )
                    }
                }

                offerIntent(null)
                activity?.intent?.data = null
                activity?.intent?.action = null
            }
        }
    }

    private data class PendingIntent(
        val intent: Intent,
        val replaceStack: Boolean
    )
}
