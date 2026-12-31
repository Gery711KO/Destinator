package com.gery711k.destinator.di

import androidx.core.net.toUri
import androidx.navigation3.runtime.deeplink.DeepLinkRequest
import androidx.navigation3.runtime.deeplink.UriDeepLinkMatcher
import com.gery711k.destinator.Destinator
import com.gery711k.destinator.analytics.SampleAnalyticsObserver
import com.gery711k.destinator.deeplink.DeeplinkResolver
import com.gery711k.destinator.destination.CalculationLoadingDestination
import com.gery711k.destinator.destination.FirstDestination
import com.gery711k.destinator.destination.HeavyCalculationDestination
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
import com.gery711k.destinator.ui.screens.CalculationLoadingScreen
import com.gery711k.destinator.ui.screens.FirstScreen
import com.gery711k.destinator.ui.screens.HeavyCalculationScreen
import com.gery711k.destinator.ui.screens.ProtectedScreen
import com.gery711k.destinator.ui.screens.RandomScreen
import com.gery711k.destinator.ui.screens.RandomScreen2
import com.gery711k.destinator.ui.screens.SecondScreen
import com.gery711k.destinator.ui.screens.ThirdScreen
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
    private var isCalculationCompleted = false

    @Singleton
    fun provideNavigationRegistry(
        entries: List<NavEntryInstaller>,
        analyticsObserver: SampleAnalyticsObserver
    ) = Destinator.Registry(
        navEntryInstallers = entries,
        observers = listOf(analyticsObserver)
    )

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
        FirstScreen(
            isInterceptionInProgress = isNavigationInterceptionInProgress,
            onPushThird = {
                isUserLoggedIn = false
                destinator.push(ThirdDestination)
            },
            onPushHeavyCalculation = {
                isCalculationCompleted = false
                destinator.push(HeavyCalculationDestination(calculationName = "Advanced Matrix Factorization", inputNumber = 9987))
            },
            onResetSequence = {
                isUserLoggedIn = false
                destinator.resetTo(FirstDestination, ThirdDestination, ProtectedDestination, RandomDestination)
            },
            onSimulateDeepLink = {
                isUserLoggedIn = false
                val matcher = UriDeepLinkMatcher(
                    uriPattern = "destinator://screen/third".toUri(),
                    serializer = ThirdDestination.serializer()
                )
                val matchResult = matcher.match(
                    DeepLinkRequest("destinator://screen/third".toUri())
                )
                if (matchResult != null) {
                    destinator.processDeeplinkResult(matchResult, clearStack = false)
                }
            }
        )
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
        SecondScreen(
            isInterceptionInProgress = isNavigationInterceptionInProgress,
            onLogin = {
                isUserLoggedIn = true // Simulate successful login
                destinator.redirect()
            }
        )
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
        ThirdScreen(
            isInterceptionInProgress = isNavigationInterceptionInProgress,
            onPushProtected = { destinator.push(ProtectedDestination) },
            onPop = { destinator.pop() }
        )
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
        ProtectedScreen(
            onPopToHome = {
                if (!destinator.pop(toDestination = FirstDestination, inclusive = false)) {
                    destinator.resetTo(FirstDestination)
                }
            }
        )
    }

    @Singleton
    @Qualifier(RandomDestination::class)
    fun provideRandomDestinationInstaller() = Destinator.navEntryInstaller<RandomDestination>(
        metadata = { BottomSheetSceneStrategy.bottomSheet() }
    ) {
        RandomScreen(
            isInterceptionInProgress = isNavigationInterceptionInProgress,
            onPopToHome = {
                if (!destinator.pop(toDestination = FirstDestination, inclusive = false)) {
                    destinator.resetTo(FirstDestination)
                }
            },
            onPushProtected = {
                destinator.replaceTop(ProtectedDestination)
            }
        )
    }

    @Singleton
    @Qualifier(RandomDestination2::class)
    fun provideRandomDestination2Installer() = Destinator.navEntryInstaller<RandomDestination2>(
        metadata = { BottomSheetSceneStrategy.bottomSheet() }
    ) {
        RandomScreen2(
            onPopToHome = {
                if (!destinator.pop(toDestination = FirstDestination, inclusive = false)) {
                    destinator.resetTo(FirstDestination)
                }
            }
        )
    }

    @Singleton
    @Qualifier(CalculationLoadingDestination::class)
    fun provideCalculationLoadingDestinationInstaller() = Destinator.navEntryInstaller<CalculationLoadingDestination>(
        metadata = { Destinator.transition(SlideInOutTransition()) }
    ) { key ->
        CalculationLoadingScreen(
            calculationName = key.calculationName,
            inputNumber = key.inputNumber,
            onComplete = { computedResult ->
                isCalculationCompleted = true
                destinator.replaceTop(
                    HeavyCalculationDestination(
                        calculationName = key.calculationName,
                        inputNumber = key.inputNumber,
                        resultValue = computedResult
                    )
                )
            }
        )
    }

    @Singleton
    @Qualifier(HeavyCalculationDestination::class)
    fun provideHeavyCalculationDestinationInstaller() = Destinator.navEntryInstaller<HeavyCalculationDestination>(
        metadata = { Destinator.transition(SlideInOutTransition()) },
        intercept = {
            // Simulate interceptor checking or preparing dynamic calculation
            if (isCalculationCompleted) {
                InterceptorResult.Proceed
            } else {
                InterceptorResult.Redirect(
                    destination = CalculationLoadingDestination(
                        calculationName = "Advanced Matrix Factorization",
                        inputNumber = 9987
                    ),
                    removeFromBackstackAfterCompleted = true
                )
            }
        }
    ) { key ->
        HeavyCalculationScreen(
            calculationName = key.calculationName,
            inputNumber = key.inputNumber,
            resultValue = key.resultValue,
            onBackToHome = {
                isCalculationCompleted = false
                if (!destinator.pop(toDestination = FirstDestination, inclusive = false)) {
                    destinator.resetTo(FirstDestination)
                }
            }
        )
    }
}
