package com.gery711k.destinator.ui.activity.main

import android.app.ComponentCaller
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withCompositionLocal
import androidx.compose.ui.graphics.Color
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.gery711k.destinator.Destinator
import com.gery711k.destinator.DestinatorHost
import com.gery711k.destinator.deeplink.DeeplinkResolver
import com.gery711k.destinator.destination.FirstDestination
import com.gery711k.destinator.rememberDestinator
import org.koin.android.ext.android.inject
import timber.log.Timber

class MainActivity : AppCompatActivity() {

    private val registry: Destinator.Registry by inject()
    private val deeplinkResolver: DeeplinkResolver by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        splashScreen.setOnExitAnimationListener { it.remove() }
        super.onCreate(savedInstanceState)

        deeplinkResolver.offerIntent(intent)

        setContent {
            val navigator = rememberDestinator(
                startDestination = FirstDestination,
                registry = registry
            )
            deeplinkResolver.ResolvePendingDeeplink(navigator)

            NonContentExtras(navigator)
            MainContent(navigator)
        }
    }

    @Composable
    private fun NonContentExtras(navigator: Destinator) {
        LaunchedEffect(navigator.currentDestination) {
            Timber.tag("Navigation").d("BackStack: ${navigator.backStack.toList()}")
        }
    }

    @Composable
    private fun MainContent(navigator: Destinator) {
        MaterialTheme {
            withCompositionLocal(
                LocalContentColor provides if (isSystemInDarkTheme()) Color.White else Color.Black
            ) {
                DestinatorHost(
                    destinator = navigator,
                    registry = registry,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent, caller: ComponentCaller) {
        super.onNewIntent(intent, caller)
        setIntent(intent)
        deeplinkResolver.offerIntent(intent)
    }
}
