package com.gery711k.destinator.di

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.core.net.toUri
import androidx.navigation3.runtime.deeplink.UriDeepLinkMatcher
import com.gery711k.destinator.destination.FirstDestination
import com.gery711k.destinator.destination.SecondDestination
import com.gery711k.destinator.destination.ThirdDestination
import com.gery711k.destinator.transition.SlideInOutTransition
import com.gery711k.destinator.Destinator
import com.gery711k.destinator.deeplink.DeeplinkResolver
import com.gery711k.destinator.entry.NavEntryInstaller
import com.gery711k.destinator.entry.RedirectingDestination
import com.gery711k.destinator.transition.Transition
import org.koin.core.annotation.Configuration
import org.koin.core.annotation.Module
import org.koin.core.annotation.Qualifier
import org.koin.core.annotation.Singleton

@Module
@Configuration
class NavigationModule {

    @Singleton
    fun provideNavigationRegistry(entries: List<NavEntryInstaller>) =
        Destinator.Registry(entries)

    @Singleton
    fun provideDestinator() =
        Destinator.create(startDestination = FirstDestination)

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
                    navigator.redirected(
                        destination = RedirectingDestination(
                            initial = SecondDestination,
                            redirectTo = ThirdDestination
                        ),
                        cleanStack = false
                    )
                }
            ) {
                Text("Navigate")
            }
        }
    }

    @Singleton
    @Qualifier(SecondDestination::class)
    fun provideSecondDestinationInstaller() = Destinator.navEntryInstaller<SecondDestination>(
        metadata = { Transition.transition(SlideInOutTransition()) },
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
        metadata = { Transition.transition(SlideInOutTransition()) },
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
