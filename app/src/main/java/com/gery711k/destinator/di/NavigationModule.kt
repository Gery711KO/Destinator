package com.gery711k.destinator.di

import androidx.compose.animation.CapturedAnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.navigation3.runtime.deeplink.UriDeepLinkMatcher
import com.gery711k.destinator.Destinator
import com.gery711k.destinator.deeplink.DeeplinkResolver
import com.gery711k.destinator.destination.FirstDestination
import com.gery711k.destinator.destination.SecondDestination
import com.gery711k.destinator.destination.ThirdDestination
import com.gery711k.destinator.entry.NavEntryInstaller
import com.gery711k.destinator.interceptor.InterceptorResult
import com.gery711k.destinator.navEntryInstaller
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
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = it::class.java.simpleName)

            Button(
                onClick = {
                    navigator.push(ThirdDestination)
                }
            ) {
                Text("Navigate to Third")
                CapturedAnimatedVisibility(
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
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = it::class.java.simpleName)

            Button(
                onClick = { navigator.redirect() }
            ) {
                Text("Redirect")
            }
        }
    }

    @Singleton
    @Qualifier(ThirdDestination::class)
    fun provideThirdDestinationInstaller() = Destinator.navEntryInstaller<ThirdDestination>(
        metadata = { Destinator.transition(SlideInOutTransition()) },
        intercept = {
            delay(2.seconds) // simulate calculations
            InterceptorResult.Redirect(destination = SecondDestination)
        },
        deeplinkMatcher = arrayOf(
            UriDeepLinkMatcher(
                uriPattern = "destinator://screen/third".toUri(),
                serializer = ThirdDestination.serializer()
            )
        )
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = it::class.java.simpleName)

            Button(
                onClick = { navigator.pop() }
            ) {
                Text("Back")
            }
        }
    }
}
