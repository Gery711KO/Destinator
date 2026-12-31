# Destinator 🚀
![Maven Central Version](https://img.shields.io/maven-central/v/io.github.gery711ko/destinator)

**Destinator** is a modern, type-safe navigation library for Android Jetpack Compose, built on top of Jetpack Navigation 3 (`androidx.navigation3`). 

It provides a robust, extensible architecture for managing navigation state, deep links, animated screen transitions, custom scene strategies (such as modal bottom sheets), and lifecycle-aware entry decorators in Jetpack Compose applications.

---

## ✨ Key Features

### 1. Type-Safe Navigation (`NavKey`)
- Define destinations safely using Kotlin serialization and serializable `NavKey` implementations.
- Full type safety for navigation parameters and arguments via `SavedStateHandle` and `SavedStateHandle.toNavKey()`.

### 2. Powerful `DestinatorHost` & `NavDisplay` Integration
- Built on Jetpack Navigation 3 (`androidx.navigation3`).
- Built-in `LocalSharedTransitionScope` for seamless shared element transitions across screens.
- Predictive back gesture support (`NavigationEvent`) with smooth spring-physics animations.
- Built-in lifecycle guards preventing rapid double-tap or mid-animation navigation issues.
- Full customizability over `NavDisplay` transition specs (`transitionSpec`, `popTransitionSpec`, `predictivePopTransitionSpec`), `sizeTransform`, and `sceneStrategies`.

### 3. Flexible Scene Strategies
- Out-of-the-box support for standard screens and modal bottom sheets (`BottomSheetSceneStrategy`).
- Customizable bottom sheet properties (`ModalBottomSheetProperties`).

### 4. Comprehensive NavEntry Decorators
- **SavedStateHandle Arguments Decorator**: Automatic argument injection into ViewModels and screens.
- **Screen Lifecycle State Decorator**: Tracks screen lifecycle state (`RESUMED`, `STARTED`) to safely guard navigation calls.
- **Saveable State Holder Decorator**: Preserves UI state across navigation transitions.
- **ViewModel Store Decorator**: Scopes ViewModels cleanly to navigation entries.
- **Result Event Bus Decorator**: Type-safe result passing between destinations.
- **Extensible**: Easily supply custom `NavEntryDecorator`s to `DestinatorHost`.

### 5. Deep Link Resolution
- Centralized `DeeplinkRegistry` and `DeeplinkResolver` to parse and handle incoming deep link intents directly into specific navigation stacks (`resetTo`).

### 6. Modular Entry Installation
- Declarative entry installation via `NavEntryInstaller` and `NavEntryScope` to cleanly organize your navigation graph across feature modules using dependency injection (e.g., Koin).

### 7. Direct Backstack Mutations (`mutate`)
- Perform atomic batch additions, removals, and replacements directly on the backstack using the `BackStackMutationScope` DSL without triggering navigation interceptors.

### 8. Navigation Observers (`DestinatorObserver`)
- Centralized event callbacks registered on `Destinator.Registry` for screen view analytics, logging, and debugging (`onPushed`, `onPopped`, `onReplaced`, `onReset`, `onIntercepted`, `onBlocked`).

---

## 🚀 Installation ![Maven Central Version](https://img.shields.io/maven-central/v/io.github.gery711ko/destinator)

Destinator is hosted on **MavenCentral**.

### Prerequisites
- **Android `compileSdk 37`** or higher (Android 16 / Baklava)
- **Android `minSdk 26`** or higher
- Android Studio Ladybug / Koala or newer
- JDK 11 or higher
- Kotlin 2.0.21 or higher
- Jetpack Compose & Jetpack Navigation 3 (`androidx.navigation3`)

> [!NOTE]
> Destinator requires **`compileSdk = 37`** in your consumer app's `build.gradle.kts` because underlying AndroidX Compose and Navigation 3 dependencies target API 37. You can safely keep your app's **`targetSdk`** at 36 (or lower) without altering runtime behavior.

---

### 1. Configure Repository
Add **mavenCentral** to your `settings.gradle.kts`:

```kotlin
dependencyResolutionManagement {
    repositories {
        mavenCentral()
    }
}
```

### 2. Add Dependency

#### Option A: Version Catalog (`gradle/libs.versions.toml`) — Recommended
In `gradle/libs.versions.toml`:
```toml
[versions]
destinator = "<latest-version>"

[libraries]
destinator = { group = "io.github.gery711ko", name = "destinator", version.ref = "destinator" }
```

Then in your module's `build.gradle.kts`:
```kotlin
dependencies {
    implementation(libs.destinator)
}
```

#### Option B: Direct Gradle Dependency (`build.gradle.kts`)
In your module's `build.gradle.kts`:
```kotlin
dependencies {
    implementation("io.github.gery711ko:destinator:<latest-version>")
}
```

---

## 🛠️ Core API & Architecture

### `Destinator` Interface
Manages the backstack and navigation operations:
```kotlin
@Stable
interface Destinator {
    val backStack: List<NavKey>
    val currentDestination: NavKey

    fun push(destination: NavKey, singleTop: Boolean = true, popOptions: PopOptions? = null): Boolean
    fun pop(): Boolean
    fun pop(toDestination: NavKey, inclusive: Boolean = false): Boolean
    fun replaceTop(with: NavKey): Boolean
    fun resetTo(vararg destination: NavKey)
    fun redirect(): Boolean
    fun mutate(block: BackStackMutationScope.() -> Unit)
    fun processDeeplinkResult(matchResult: DeepLinkMatcher.MatchResult<NavKey>, clearStack: Boolean)
    fun isNavigationAllowed(): State<Boolean>
}
```

#### Navigation Operations Overview
```kotlin
// Push a destination (singleTop by default)
navigator.push(ProfileDestination(userId = "123"))

// Push with automatic popTo behavior when popped
navigator.push(
    destination = DetailDestination(id = "456"),
    popOptions = PopOptions(popTo = HomeDestination, inclusive = false)
)

// Pop the top screen
navigator.pop()

// Pop back to a specific destination
navigator.pop(toDestination = HomeDestination, inclusive = false)

// Replace the current top screen
navigator.replaceTop(with = DashboardDestination)

// Reset the entire backstack
navigator.resetTo(HomeDestination, ProfileDestination(userId = "123"))

// Perform atomic batch modifications directly on the backstack
destinator.mutate {
    add(ProfileDestination(userId = "123"))
    remove(OldDestination)
    replace(ScreenA, ScreenB)
}

// Resolves a deeplink result, and clears the backstack before applying the result
navigator.processDeeplinkResult(deeplinkResolver.resolve(intent), clearStack = true)
```

### Extracting Arguments in ViewModel (`toNavKey()`)
Destinator automatically serializes the `NavKey` into `SavedStateHandle`. You can extract the strongly-typed destination directly in your `ViewModel` using `savedStateHandle.toNavKey<T>()`:

> [!IMPORTANT]
> All `NavKey` types **must** be annotated with `@kotlinx.serialization.Serializable`. Destinator uses Kotlin Serialization to encode parameters into `SavedStateHandle` and preserve backstack state across process death.

```kotlin
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.gery711k.destinator.utils.toNavKey

class ProfileViewModel(
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    // Retrieve the serializable NavKey
    private val destination: ProfileDestination = savedStateHandle.toNavKey()
    
    val userId: String = destination.userId
}
```

### Shared Element Transitions (`LocalSharedTransitionScope`)
`DestinatorHost` wraps the navigation hierarchy inside a `SharedTransitionLayout` and exposes `LocalSharedTransitionScope`. You can use it in your composables to build shared element transitions:

```kotlin
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import com.gery711k.destinator.LocalSharedTransitionScope

@Single
@Qualifier(ProfileDestination::class)
fun profileScreen() = Destinator.navEntryInstaller<ProfileDestination> { key ->
    Image(
        painter = painterResource(id = R.drawable.avatar),
        contentDescription = "Profile Picture",
        // Access to the SharedTransitionScope
        modifier = with(LocalSharedTransitionScope.current) {
            Modifier.sharedElement(
                rememberSharedContentState(key = "profile_avatar_${key.userId}"),
                // Access to the AnimatedVisibilityScope
                animatedVisibilityScope = LocalNavAnimatedContentScope.current
            )
        }
    )
}
```

### Declaring Entries (`NavEntryInstaller`)
Define navigation entries using `Destinator.navEntryInstaller` combined with dependency injection (e.g., Koin):
```kotlin
@Serializable
data object ProfileDestination : NavKey

@Single
@Qualifier(ProfileDestination::class)
fun profileScreen() = Destinator.navEntryInstaller<ProfileDestination> { key ->
    // 'this' is NavEntryScope, providing access to 'navigator'
    Text("Profile Screen for key: $key")
}
```

### Hosting Navigation (`DestinatorHost`)
Render your navigation graph in Compose using `DestinatorHost`. Built-in decorators (`SaveableStateHolder`, `ViewModelStore`, `ResultEventBus`, `SavedStateHandleArgs`, `ScreenLifecycleState`) and `BottomSheetSceneStrategy` are automatically provided by default:

> [!TIP]
> `DestinatorHost` handles all common Navigation 3 decorators and modal bottom sheet rendering out-of-the-box. You only need to pass custom `entryDecorators` or `sceneStrategies` if you are extending the navigation system with custom features.

```kotlin
@Composable
fun MyNavHost(
    destinator: Destinator,
    registry: Destinator.Registry
) {
    MaterialTheme {
        DestinatorHost(
            destinator = destinator,
            registry = registry
        )
    }
}
```

### Navigation Safety & Lifecycle Guarding
`Destinator` tracks the screen lifecycle of entries on the backstack. Navigation operations are only executed when the current screen's lifecycle is at least `RESUMED` (or during an active predictive back gesture).

> [!NOTE]
> Lifecycle guarding automatically prevents rapid double-tap navigation bugs and mid-animation state corruptions. You can observe whether navigation is currently allowed in Compose via `val canNavigate by navigator.isNavigationAllowed()`.

---

## 💡 Examples & Integration

### 1. Defining Type-Safe Destinations (`NavKey`)
Create serializable navigation keys representing your screens and arguments:
```kotlin
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable
data object FirstDestination : NavKey

@Serializable
data class ProfileDestination(val userId: String) : NavKey
```

### 2. Setting Up Navigation Entries & Registry

#### 2a. Dependency Injection with Koin
Register registry, deeplink resolver, and installers in a Koin module (note that `Destinator` is managed at the Compose state level to support automatic process death restoration):
```kotlin
@Module
@Configuration
class NavigationModule {

    @Singleton
    fun provideNavigationRegistry(entries: List<NavEntryInstaller>) =
        Destinator.Registry(entries)

    @Singleton
    fun provideDeeplinkResolver(registry: Destinator.Registry) =
        DeeplinkResolver(registry.deeplinkRegistry)

    @Singleton
    @Qualifier(FirstDestination::class)
    fun provideFirstDestinationInstaller() = Destinator.navEntryInstaller<FirstDestination> {
        FirstScreen(onNavigate = { navigator.push(SecondDestination) })
    }
}
```

#### 2b. Dependency Injection with Hilt
Provide `Destinator.Registry`, `DeeplinkResolver`, and bind entry installers using Hilt multibindings (`@IntoSet`):
```kotlin
@Module
@InstallIn(SingletonComponent::class)
object NavigationModule {

    @Provides
    @IntoSet
    fun provideFirstDestinationInstaller(): NavEntryInstaller =
        Destinator.navEntryInstaller<FirstDestination> {
            FirstScreen(onNavigate = { navigator.push(SecondDestination) })
        }

    @Provides
    @IntoSet
    fun provideSecondDestinationInstaller(): NavEntryInstaller =
        Destinator.navEntryInstaller<SecondDestination> {
            SecondScreen(onBack = { navigator.pop() })
        }

    @Provides
    @Singleton
    fun provideNavigationRegistry(
        installers: Set<@JvmSuppressWildcards NavEntryInstaller>
    ): Destinator.Registry = Destinator.Registry(
        navEntryInstallers = installers.toList()
    )

    @Provides
    @Singleton
    fun provideDeeplinkResolver(registry: Destinator.Registry): DeeplinkResolver =
        DeeplinkResolver(registry.deeplinkRegistry)
}
```

#### 2c. Manual Setup (Without Dependency Injection)
If you are not using a DI framework, instantiate installers, `Destinator.Registry`, and `DeeplinkResolver` manually:
```kotlin
// Define navigation installers as top-level properties or factory functions
val firstDestinationInstaller = Destinator.navEntryInstaller<FirstDestination> {
    FirstScreen(onNavigate = { navigator.push(SecondDestination) })
}

val secondDestinationInstaller = Destinator.navEntryInstaller<SecondDestination> {
    SecondScreen(onBack = { navigator.pop() })
}

// Instantiate central registry & deeplink resolver
val navigationRegistry = Destinator.Registry(
    navEntryInstallers = listOf(
        firstDestinationInstaller,
        secondDestinationInstaller
    )
)

val deeplinkResolver = DeeplinkResolver(navigationRegistry.deeplinkRegistry)
```

### 3. Setting Up Activity, Process Death Restoration & Deep Links (`MainActivity`)
Use `rememberDestinator` for automatic backstack persistence across process death, and `deeplinkResolver.ResolvePendingDeeplink(navigator)` to handle deep links seamlessly on launch and via `onNewIntent`:

> [!NOTE]
> `rememberDestinator` automatically preserves the full backstack across configuration changes and process death using Compose `rememberSaveable`.

```kotlin
class MainActivity : AppCompatActivity() {

    private val registry: Destinator.Registry by inject()
    private val deeplinkResolver: DeeplinkResolver by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Offer incoming deeplink intent for later start destination resolution
        deeplinkResolver.offerIntent(intent)

        setContent {
            // Automatically preserves backstack state across process death & config changes
            // Optional: Pass `onRootPop = { finish() }` to override default root pop action
            val destinator = rememberDestinator(
                startDestination = FirstDestination, 
                registry = registry
            )

            // Automatically resolves and handles deep links (cold start & hot start)
            deeplinkResolver.ResolvePendingDeeplink(destinator)

            MaterialTheme {
                DestinatorHost(
                    destinator = destinator,
                    registry = registry,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent, caller: ComponentCaller) {
        super.onNewIntent(intent, caller)
        setIntent(intent)

        // Offer incoming new deeplink intent for processing
        deeplinkResolver.offerIntent(intent = intent, replaceStack = false)
    }
}
```

### 4. Deep Link Manifest Configuration (`AndroidManifest.xml`)
Configure intent filters in your manifest to catch deep link URIs:
```xml
<activity
    android:name=".ui.activity.main.MainActivity"
    android:exported="true"
    android:launchMode="singleTop">
    <intent-filter>
        <action android:name="android.intent.action.VIEW" />
        <category android:name="android.intent.category.DEFAULT" />
        <category android:name="android.intent.category.BROWSABLE" />
        <data android:scheme="destinator" />
        <data android:host="screen" />
    </intent-filter>
</activity>
```

---

## 🎨 Advanced Examples: Custom Transitions & Deep Link Matching

### 1. Implementing Custom Transitions (`Transition`)
Create custom enter, exit, pop, and predictive back animations by implementing the `Transition` interface:
```kotlin
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.Scene
import androidx.navigationevent.NavigationEvent
import com.gery711k.destinator.transition.Transition

class SlideInOutTransition : Transition {
    override fun transition(scope: AnimatedContentTransitionScope<Scene<NavKey>>): ContentTransform {
        return ContentTransform(
            targetContentEnter = slideInHorizontally { it },
            initialContentExit = slideOutHorizontally { -it }
        )
    }

    override fun popTransition(scope: AnimatedContentTransitionScope<Scene<NavKey>>): ContentTransform {
        return ContentTransform(
            targetContentEnter = slideInHorizontally { -it },
            initialContentExit = slideOutHorizontally { it }
        )
    }

    override fun predictivePopTransition(
        navigationEvent: @NavigationEvent.SwipeEdge Int,
        scope: AnimatedContentTransitionScope<Scene<NavKey>>
    ): ContentTransform = ContentTransform(
        targetContentEnter = slideInHorizontally { -it },
        initialContentExit = slideOutHorizontally { it }
    )
}
```

### 2. Registering Deep Link Matchers & Custom Transitions in DI
Combine deep link matchers (`UriDeepLinkMatcher`) and custom transitions (`Destinator.transition`) directly within your installer declarations:
```kotlin
val deeplinkDestinationInstaller = Destinator.navEntryInstaller<DeeplinkDestination>(
    metadata = { Destinator.transition(SlideInOutTransition()) },
    deeplinkMatcher = UriDeepLinkMatcher(
        uriPattern = "destinator://screen/deeplink".toUri(),
        serializer = serializer<DeeplinkDestination>()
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
```

### 3. Using Automatic Navigation Interceptors (`NavigationInterceptor`)
Perform conditional, asynchronous, or redirected navigation by passing an `intercept` parameter directly to `navEntryInstaller`. Interceptors evaluate automatically whenever navigation to that destination occurs.

> [!NOTE]
> Observe `isNavigationInterceptionInProgress` inside `NavEntryScope` to automatically show loading spinners or skeletons while asynchronous interceptors (such as auth token verification or profile loading) are executing in the background.

#### How It Works
- **`intercept` in `navEntryInstaller`**: Implement a `NavigationInterceptor` returning an `InterceptorResult`.
- **`InterceptorResult.Proceed`**: Allows navigation to proceed normally.
- **`InterceptorResult.Redirect(destination = LoginScreen, removeFromBackstackAfterCompleted = true)`**: Automatically redirects to `destination` (e.g. `LoginScreen`). `Destinator` remembers the original target so calling `navigator.redirect()` from the redirected screen completes the flow and resumes navigation.
- **`InterceptorResult.Block`**: Cancels navigation, leaving the backstack unchanged.
- **`navigator.redirect()`**: Executed from the redirected screen (e.g. after successful auth/processing), it completes the redirection flow back to the target screen. The interceptor is evaluated again; if it still redirects to the same screen or blocks, the redirected screen stays open.
- **`isNavigationInterceptionInProgress`**: Observable boolean state available in `NavEntryScope` indicating when an asynchronous interceptor check is actively running (useful for showing loading spinners in UI).

#### Example: Interceptor with Async Delay & Loading State
```kotlin
@Singleton
@Qualifier(CheckoutDestination::class)
fun checkoutScreen(
    isLoggedInUseCase: IsLoggedInUseCase
) = Destinator.navEntryInstaller<CheckoutDestination>(
    metadata = { Destinator.transition(SlideInOutTransition()) },
    intercept = {
        // Suspend login check
        val isLoggedIn = isLoggedInUseCase()
        if (isLoggedIn) {
            InterceptorResult.Proceed
        } else {
            /** 
              * Navigate to LoginDestination
              * Removes LoginDestination from the backstack after calling `Navigator.redirect()`
              * on the login screen and completes the redirection.
              */
            InterceptorResult.Redirect(
                destination = LoginDestination,
                removeFromBackstackAfterCompleted = true
            )
        }
    }
) { key ->
    // Screen Content
}

// Inside your UI screen, observe isNavigationInterceptionInProgress to show a loading indicator:
Button(onClick = { navigator.push(CheckoutDestination) }) {
    Text("Navigate to Checkout")
    CapturedAnimatedVisibility(visible = isNavigationInterceptionInProgress) {
        Spacer(Modifier.width(8.dp))
        CircularProgressIndicator(
            color = LocalContentColor.current,
            modifier = Modifier.size(16.dp)
        )
    }
}
```

### 4. Modal Bottom Sheet Destinations (`BottomSheetSceneStrategy`)
You can render any destination as a Material 3 `ModalBottomSheet` by attaching `BottomSheetSceneStrategy.bottomSheet()` to the entry's metadata.

#### Defining & Registering a Bottom Sheet Destination
```kotlin
@Serializable
data class SettingsBottomSheetDestination(val settingId: String) : NavKey

@Single
@Qualifier(SettingsBottomSheetDestination::class)
fun provideSettingsBottomSheet() = Destinator.navEntryInstaller<SettingsBottomSheetDestination>(
    metadata = { 
        BottomSheetSceneStrategy.bottomSheet(
            properties = ModalBottomSheetProperties(skipPartiallyExpanded = true)
        ) 
    }
) { key ->
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Settings (ID: ${key.settingId})", style = MaterialTheme.typography.titleLarge)
        Button(onClick = { navigator.pop() }) {
            Text("Close")
        }
    }
}
```

#### Pushing a Bottom Sheet
From any screen, push the bottom sheet key just like a standard navigation destination:
```kotlin
navigator.push(SettingsBottomSheetDestination(settingId = "notifications"))
```

#### Checking if a Destination is a Bottom Sheet
You can check if a destination key is registered as a modal bottom sheet using the extension function on `Destinator.Registry`:
```kotlin
val isSheet = registry.isBottomSheet(SettingsBottomSheetDestination("notifications")) // true
```

#### Important Safety Rule: Bottom Sheets on Backstack Reset
> [!WARNING]
> When calling `navigator.resetTo(...)`, Destinator automatically validates modal bottom sheet positioning. Bottom sheets **must** be placed at the very top of the backstack and require at least one underlying screen destination beneath them. Attempting to place a bottom sheet in the middle or resetting to a standalone bottom sheet will throw an `IllegalArgumentException`.

When calling `navigator.resetTo(...)`, Destinator automatically validates that modal bottom sheets:
1. **Can only be placed at the very end (top)** of the backstack.
2. **Require at least one underlying screen** to display on top of (at least 2 destinations when the top is a bottom sheet).

If a bottom sheet is placed in the middle or reset as a single destination, an `IllegalArgumentException` is thrown:
```kotlin
// Throws IllegalArgumentException: Bottom sheet is not at the end
navigator.resetTo(SettingsBottomSheetDestination("notifications"), HomeDestination)

// Throws IllegalArgumentException: Bottom sheet needs an underlying screen to display over
navigator.resetTo(SettingsBottomSheetDestination("notifications"))

// Valid: Home screen with bottom sheet on top
navigator.resetTo(HomeDestination, SettingsBottomSheetDestination("notifications"))
```

When calling `navigator.push(AnotherBottomSheetDestination)` the previous bottomsheet is gonna get replaced.

1. Multiple bottomsheets cannot be on the backstack.
2. Bottomsheet can be pushed from a bottomsheet.
3. Navigating from a bottomsheet to a normal screen will close the bottomsheet and remove the bottomsheet from the backstack.

```kotlin
// Current backstack: [Home, BottomSheet]
navigator.push(AnotherBottomSheet)
// Backstack after push: [Home, AnotherBottomSheet]

// Current backstack: [Home, BottomSheet]
navigator.push(Checkout)
// Backstack after push: [Home, Checkout]
```

When calling `navigator.replaceTop(AnyDestination)` it acts as it should, no different behavior is needed for bottomsheets.

### 5. Direct Backstack Mutations (`mutate`)
The `mutate` function provides an atomic DSL (`BackStackMutationScope`) for directly manipulating the navigation stack (`add`, `remove`, `replace`) without evaluating navigation interceptors:

```kotlin
// Perform batch mutations directly on the backstack
destinator.mutate {
    // Add screens to the backstack
    add(ProfileDestination(userId = "123"))

    // Remove a specific screen from the backstack
    remove(LoginDestination)

    // Replace a screen with another destination
    replace(OldScreenDestination, NewScreenDestination)
}
```

### 6. Navigation Observers (`DestinatorObserver`)
Register navigation observers on `Destinator.Registry` to track screen view analytics, logging, and debugging events without cluttering your UI code:

```kotlin
import com.gery711k.destinator.observer.DestinatorObserver

val analyticsObserver = object : DestinatorObserver {
    override fun onPushed(destination: NavKey) {
        println("Screen view: $destination")
    }

    override fun onPopped(destination: NavKey, popped: NavKey) {
        println("Popped $popped, active screen: $destination")
    }

    override fun onIntercepted(target: NavKey, redirectedTo: NavKey) {
        println("Intercepted $target -> Redirected to $redirectedTo")
    }
}

// Attach observers to Destinator.Registry
val registry = Destinator.Registry(
    navEntryInstallers = listOf(firstDestinationInstaller, secondDestinationInstaller),
    observers = listOf(analyticsObserver)
)
```

---

## 📄 License

Destinator is open-source software licensed under the [Apache License 2.0](LICENSE).
