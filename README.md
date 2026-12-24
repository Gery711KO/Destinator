# Destinator 🚀
[![Release](https://jitpack.io/v/Gery711KO/Destinator.svg)](https://jitpack.io/#Gery711KO/Destinator)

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

---

## 🛠️ Core API & Architecture

### `Destinator` Interface
Manages the backstack and navigation operations:
```kotlin
@Stable
interface Destinator {
    val backStack: List<NavKey>
    val currentDestination: NavKey
    
    fun push(destination: NavKey, singleTop: Boolean = true, popOptions: PopOptions? = null)
    fun pop(): Boolean
    fun pop(toDestination: NavKey, inclusive: Boolean = false): Boolean
    fun replaceTop(with: NavKey)
    fun resetTo(vararg destination: NavKey)
    fun redirected(destination: RedirectingDestination, cleanStack: Boolean)
    fun redirect(): Boolean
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
```

### Extracting Arguments in ViewModel (`toNavKey()`)
Destinator automatically serializes the `NavKey` into `SavedStateHandle`. You can extract the strongly-typed destination directly in your `ViewModel` using `savedStateHandle.toNavKey<T>()`:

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
Render your navigation graph in Compose using `DestinatorHost`. You can supply custom `entryDecorators`, `sceneStrategies`, and transition specs (`transitionSpec`, `popTransitionSpec`, `predictivePopTransitionSpec`):
```kotlin
@Composable
fun MyNavHost(
    destinator: Destinator,
    registry: Destinator.Registry
) {
    MaterialTheme {
        DestinatorHost(
            destinator = destinator,
            registry = registry,
            sceneStrategies = emptyList(),
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator(),
                rememberViewModelStoreNavEntryDecorator(),
                rememberResultEventBusNavEntryDecorator()
            )
        )
    }
}
```

### Navigation Safety & Lifecycle Guarding
`Destinator` tracks the screen lifecycle of entries on the backstack. Navigation operations are only executed when the current screen's lifecycle is at least `RESUMED` (or during an active predictive back gesture).

You can observe whether navigation is allowed in Compose via:
```kotlin
val canNavigate by navigator.isNavigationAllowed()
```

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

### 2. Dependency Injection Setup (Koin Module)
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

### 3. Setting Up Activity, Process Death Restoration & Deep Links (`MainActivity`)
Use `rememberDestinator` for automatic backstack persistence across process death, and `deeplinkResolver.ResolvePendingDeeplinks(navigator)` to handle deep links seamlessly on launch and via `onNewIntent`:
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
            val destinator = rememberDestinator(startDestination = FirstDestination)

            // Automatically resolves and handles deep links (cold start & hot start)
            deeplinkResolver.ResolvePendingDeeplinks(destinator)

            MaterialTheme {
                DestinatorHost(
                    destinator = destinator,
                    registry = registry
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
```

### 3. Using Redirecting Navigation
Perform conditional or redirected navigation using `navigator.redirected` and `navigator.redirect()`. This is particularly useful for intercepting navigation flows, authentication gates, onboarding steps, or verification screens.

#### How It Works
- **`navigator.redirected(destination = RedirectingDestination(initial, redirectTo), cleanStack = false)`**: Initiates a redirection flow. It pushes (or resets) the stack to the `initial` destination while remembering the pending `redirectTo` destination.
- **`navigator.redirect()`**: Executed from the `initial` screen (e.g., after successful authentication or loading), it seamlessly replaces the current top entry with the `redirectTo` destination.

#### Real-World Use Cases

##### 1. Authentication / Login Gate
When a user attempts to access a protected screen (e.g., Checkout) while unauthenticated:
```kotlin
// Intercept navigation to checkout and redirect through Login first
navigator.redirected(
    destination = RedirectingDestination(
        initial = LoginDestination,
        redirectTo = CheckoutDestination
    ),
    cleanStack = false
)

// Inside LoginDestination ViewModel/UI after successful login:
Button(onClick = { 
    // Perform login, then complete the redirect to CheckoutDestination
    navigator.redirect() 
}) {
    Text("Login & Continue")
}
```

##### 2. Splash / Onboarding Flow
Routing users on app startup based on onboarding completion status:
```kotlin
navigator.redirected(
    destination = RedirectingDestination(
        initial = OnboardingDestination,
        redirectTo = HomeDestination
    ),
    cleanStack = true // Clears the stack so user cannot back into onboarding
)
```

##### 3. Verification & Interstitial Loading
Passing through a processing or loading screen before arriving at the final destination:
```kotlin
navigator.redirected(
    destination = RedirectingDestination(
        initial = LoadingSpinnerDestination,
        redirectTo = DashboardDestination
    ),
    cleanStack = false
)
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

---

## 🚀 Getting Started

### Prerequisites
- Android Studio Ladybug / Koala or newer
- JDK 17 or higher
- Jetpack Compose & Jetpack Navigation 3 (`androidx.navigation3`)

---

## 📥 Installation [![Release](https://jitpack.io/v/Gery711KO/Destinator.svg)](https://jitpack.io/Gery711KO/Destinator)


Destinator is hosted on **JitPack**. To include the `:destinator` library in your Android project:

### 1. Configure Repository
Add **[jitpack.io](https://jitpack.io)** to your `settings.gradle.kts` repositories:
```kotlin
dependencyResolutionManagement {
    repositories {
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
    }
}
```

### 2. Add Dependency
Add the dependency in your module's `build.gradle.kts`:
```kotlin
dependencies {
    implementation("com.github.gery711ko:destinator:<latest-version>")
}
```

---

## 📄 License

Destinator is open-source software licensed under the [Apache License 2.0](LICENSE).
