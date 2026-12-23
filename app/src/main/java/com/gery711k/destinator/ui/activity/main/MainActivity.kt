package com.gery711k.destinator.ui.activity.main

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withCompositionLocal
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.gery711k.destinator.Destinator
import com.gery711k.destinator.DestinatorHost
import com.gery711k.destinator.deeplink.DeeplinkResolver
import org.koin.android.ext.android.inject
import timber.log.Timber

class MainActivity : AppCompatActivity() {

    private val navigator: Destinator by inject()
    private val registry: Destinator.Registry by inject()
    private val deeplinkResolver: DeeplinkResolver by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        splashScreen.setOnExitAnimationListener { it.remove() }
        super.onCreate(savedInstanceState)

        val startDestination = deeplinkResolver.resolve(intent)
        startDestination?.let {
            navigator.resetTo(startDestination)
        }

        setContent {
            NonContentExtras()
            MainContent()
        }
    }

    @Composable
    private fun NonContentExtras() {
        LaunchedEffect(navigator.currentDestination) {
            Timber.tag("Navigation").d("BackStack: ${navigator.backStack.toList()}")
        }
    }

    @Composable
    private fun MainContent() {
        MaterialTheme {
            withCompositionLocal(LocalContentColor provides MaterialTheme.colorScheme.onPrimary) {
                DestinatorHost(
                    destinator = navigator,
                    registry = registry
                )
            }
        }
    }
}
