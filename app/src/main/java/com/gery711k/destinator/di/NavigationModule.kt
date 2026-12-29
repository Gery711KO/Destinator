package com.gery711k.destinator.di

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.deeplink.DeepLinkRequest
import androidx.navigation3.runtime.deeplink.UriDeepLinkMatcher
import com.gery711k.destinator.Destinator
import com.gery711k.destinator.deeplink.DeeplinkResolver
import com.gery711k.destinator.destination.FirstDestination
import com.gery711k.destinator.destination.ProtectedDestination
import com.gery711k.destinator.destination.RandomDestination
import com.gery711k.destinator.destination.RandomDestination2
import com.gery711k.destinator.destination.SecondDestination
import com.gery711k.destinator.destination.ThirdDestination
import com.gery711k.destinator.entry.NavEntryInstaller
import com.gery711k.destinator.interceptor.InterceptorResult
import com.gery711k.destinator.navEntryInstaller
import com.gery711k.destinator.strategy.BottomSheetSceneStrategy
import com.gery711k.destinator.transition
import com.gery711k.destinator.transition.SlideInOutTransition
import kotlinx.coroutines.delay
import org.koin.core.annotation.Configuration
import org.koin.core.annotation.Module
import org.koin.core.annotation.Qualifier
import org.koin.core.annotation.Singleton
import kotlin.time.Duration.Companion.seconds

@Module
@Configuration
class NavigationModule {

    private var isUserLoggedIn = false

    @Singleton
    fun provideNavigationRegistry(
        entries: List<NavEntryInstaller>,
    ) = Destinator.Registry(navEntryInstallers = entries)

    @Singleton
    fun provideDeeplinkResolver(registry: Destinator.Registry) =
        DeeplinkResolver(registry.deeplinkRegistry)

    @Singleton
    @Qualifier(FirstDestination::class)
    fun provideFirstDestinationInstaller() = Destinator.navEntryInstaller<FirstDestination>(
        deeplinkMatcher = arrayOf(
            UriDeepLinkMatcher(
                uriPattern = "destinator://screen/first".toUri(),
                serializer = FirstDestination.serializer()
            )
        )
    ) {
        ScreenContainer(
            title = "First Destination (Root)",
            backStack = navigator.backStack
        ) {
            Button(
                onClick = {
                    isUserLoggedIn = false
                    navigator.push(ThirdDestination)
                }
            ) {
                Text("Push ThirdDestination (Intercepted)")
                AnimatedVisibility(
                    modifier = Modifier.padding(start = 8.dp),
                    visible = isNavigationInterceptionInProgress
                ) {
                    CircularProgressIndicator(
                        color = LocalContentColor.current,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = {
                    isUserLoggedIn = false
                    navigator.resetTo(FirstDestination, ThirdDestination, RandomDestination)
                }
            ) {
                Text("Test Sequence: Reset [First, Third, Protected, Random]")
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = {
                    isUserLoggedIn = false
                    val matcher = UriDeepLinkMatcher(
                        uriPattern = "destinator://screen/third".toUri(),
                        serializer = ThirdDestination.serializer()
                    )
                    val matchResult = matcher.match(
                        DeepLinkRequest("destinator://screen/third".toUri())
                    )
                    if (matchResult != null) {
                        navigator.processDeeplinkResult(matchResult, clearStack = false)
                    }
                }
            ) {
                Text("Simulate Deep Link (destinator://screen/third)")
            }
        }
    }

    @Singleton
    @Qualifier(SecondDestination::class)
    fun provideSecondDestinationInstaller() = Destinator.navEntryInstaller<SecondDestination>(
        metadata = { Destinator.transition(SlideInOutTransition()) },
        deeplinkMatcher = arrayOf(
            UriDeepLinkMatcher(
                uriPattern = "destinator://screen/second".toUri(),
                serializer = SecondDestination.serializer()
            )
        )
    ) {
        ScreenContainer(
            title = "Second Destination (Login / Intercept Target)",
            backStack = navigator.backStack
        ) {
            Text(
                text = "Interception Redirected Here (Please Login)",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            Button(
                enabled = !isNavigationInterceptionInProgress,
                onClick = {
                    isUserLoggedIn = true // Simulate successful login
                    navigator.redirect()
                }
            ) {
                Text("Login & Resume Sequence (navigator.redirect())")
                AnimatedVisibility(
                    modifier = Modifier.padding(start = 8.dp),
                    visible = isNavigationInterceptionInProgress
                ) {
                    CircularProgressIndicator(
                        color = LocalContentColor.current,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }

    @Singleton
    @Qualifier(ThirdDestination::class)
    fun provideThirdDestinationInstaller() = Destinator.navEntryInstaller<ThirdDestination>(
        metadata = { Destinator.transition(SlideInOutTransition()) },
        intercept = {
            delay(1.0.seconds) // simulate authentication check
            if (isUserLoggedIn) {
                InterceptorResult.Proceed
            } else {
                InterceptorResult.Redirect(
                    destination = SecondDestination,
                    removeFromBackstackAfterCompleted = true
                )
            }
        },
        deeplinkMatcher = arrayOf(
            UriDeepLinkMatcher(
                uriPattern = "destinator://screen/third".toUri(),
                serializer = ThirdDestination.serializer()
            )
        )
    ) {
        ScreenContainer(
            title = "Third Destination",
            backStack = navigator.backStack
        ) {
            Button(
                onClick = { navigator.push(ProtectedDestination) }
            ) {
                Text("Push ProtectedDestination")
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = { navigator.pop() }
            ) {
                Text("Pop Back")
            }
        }
    }

    @Singleton
    @Qualifier(ProtectedDestination::class)
    fun provideProtectedDestinationInstaller() = Destinator.navEntryInstaller<ProtectedDestination>(
        metadata = { Destinator.transition(SlideInOutTransition()) },
        intercept = {
            delay(1.0.seconds)
            if (isUserLoggedIn) {
                InterceptorResult.Proceed
            } else {
                InterceptorResult.Redirect(
                    destination = SecondDestination,
                    removeFromBackstackAfterCompleted = true
                )
            }
        },
        deeplinkMatcher = arrayOf(
            UriDeepLinkMatcher(
                uriPattern = "destinator://screen/protected".toUri(),
                serializer = ProtectedDestination.serializer()
            )
        )
    ) {
        ScreenContainer(
            title = "Protected Destination (End of Sequence)",
            backStack = navigator.backStack
        ) {
            Text(
                text = "Successfully Reached Protected Destination!",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            Button(
                onClick = {
                    if (!navigator.pop(toDestination = FirstDestination, inclusive = false)) {
                        navigator.resetTo(FirstDestination)
                    }
                }
            ) {
                Text("Pop Back to Home")
            }
        }
    }

    @Singleton
    @Qualifier(RandomDestination::class)
    fun provideRandomDestinationInstaller() = Destinator.navEntryInstaller<RandomDestination>(
        metadata = { BottomSheetSceneStrategy.bottomSheet() }
    ) {
        ScreenContainer(
            title = "Random Destination",
            backStack = navigator.backStack
        ) {
            Text(
                text = "Successfully Reached Random Destination!",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            Button(
                onClick = {
                    if (!navigator.pop(toDestination = FirstDestination, inclusive = false)) {
                        navigator.resetTo(FirstDestination)
                    }
                }
            ) {
                Text("Pop Back to Home")
            }

            Button(
                onClick = {
                    navigator.replaceTop(ProtectedDestination)
                }
            ) {
                Text("Push ProtectedDestination")
            }
        }
    }


    @Singleton
    @Qualifier(RandomDestination2::class)
    fun provideRandomDestination2Installer() = Destinator.navEntryInstaller<RandomDestination2>(
        metadata = { BottomSheetSceneStrategy.bottomSheet() }
    ) {
        ScreenContainer(
            title = "Random Destination 2",
            backStack = navigator.backStack
        ) {
            Text(
                text = "Successfully Reached Random Destination 2!",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            Button(
                onClick = {
                    if (!navigator.pop(toDestination = FirstDestination, inclusive = false)) {
                        navigator.resetTo(FirstDestination)
                    }
                }
            ) {
                Text("Pop Back to Home")
            }
        }
    }
}

@Composable
private fun ScreenContainer(
    title: String,
    backStack: List<NavKey>,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.padding(bottom = 24.dp)
            )

            content()
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.medium
                )
                .padding(12.dp)
        ) {
            Text(
                text = "BackStack: ${backStack.map { it::class.java.simpleName }}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
