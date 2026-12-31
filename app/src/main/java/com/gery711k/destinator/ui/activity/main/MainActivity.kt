package com.gery711k.destinator.ui.activity.main

import android.app.ComponentCaller
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withCompositionLocal
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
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
        val isDarkTheme = isSystemInDarkTheme()

        val lightColorScheme = lightColorScheme()
        val darkColorScheme = darkColorScheme()

        MaterialTheme(
            colorScheme = if (isDarkTheme) darkColorScheme else lightColorScheme
        ) {
            withCompositionLocal(
                LocalContentColor provides if (isSystemInDarkTheme()) Color.White else Color.Black
            ) {
                Scaffold(
                    bottomBar = {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(12.dp)
                        ) {
                            Text(
                                text = "Active BackStack (${navigator.backStack.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                LazyRow {
                                    items(navigator.backStack) { key ->
                                        AssistChip(
                                            onClick = { },
                                            label = {
                                                Text(
                                                    key::class.java.simpleName
                                                        .replaceAfter("Dest", "")
                                                        .removeSuffix("Dest")
                                                )
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                ) { padding ->
                    Box(modifier = Modifier.padding(bottom = padding.calculateBottomPadding())) {
                        DestinatorHost(
                            destinator = navigator,
                            registry = registry,
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent, caller: ComponentCaller) {
        super.onNewIntent(intent, caller)
        setIntent(intent)
        deeplinkResolver.offerIntent(intent)
    }
}
