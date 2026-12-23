# Destinator 🚀

**Destinator** is a modern, type-safe navigation library for Android Jetpack Compose, built on top of Jetpack Navigation 3 (`androidx.navigation3`). 

It provides a robust, extensible architecture for managing navigation state, deep links, animated screen transitions, custom scene strategies (such as modal bottom sheets), and lifecycle-aware entry decorators in Jetpack Compose applications.

---

## ✨ Key Features

### 1. Type-Safe Navigation (`NavKey`)
- Define destinations safely using Kotlin serialization and serializable `NavKey` implementations.
- Full type safety for navigation parameters and arguments via `SavedStateHandle`.

### 2. Powerful `DestinatorHost` & `NavDisplay` Integration
- Built on Jetpack Navigation 3 (`androidx.navigation3`).
- Supports `SharedTransitionLayout` for seamless shared element transitions across screens.
- Predictive back gesture support (`NavigationEvent`) with smooth spring-physics animations.

### 3. Flexible Scene Strategies
- Out-of-the-box support for standard screens and modal bottom sheets (`BottomSheetSceneStrategy`).

### 4. Comprehensive NavEntry Decorators
- **SavedStateHandle Arguments Decorator**: Automatic argument injection into ViewModels and screens.
- **Screen Lifecycle State Decorator**: Tracks and manages screen lifecycle events.
- **Saveable State Holder Decorator**: Preserves UI state across navigation transitions.
- **ViewModel Store Decorator**: Scopes ViewModels cleanly to navigation entries.
- **Result Event Bus Decorator**: Type-safe result passing between destinations.

### 5. Deep Link Resolution
- Centralized `DeeplinkRegistry` and `DeeplinkResolver` to parse and handle incoming deep link intents directly into specific navigation stacks (`resetTo`).

### 6. Modular Entry Installation
- Declarative entry installation via `NavEntryInstaller` and `NavEntryScope` to cleanly organize your navigation graph across features.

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

### Declaring Entries (`NavEntryInstaller`)
Define navigation entries using `Destinator.navEntryInstaller` combined with Koin dependency injection:
```kotlin
@Serializable
data object ProfileDestination : NavKey

@Single
@Qualifier(ProfileDestination::class)
fun profileScreen() = Destinator.navEntryInstaller<ProfileDestination> { key ->
    // 'this' is NavEntryScope
    Text("Profile Screen for key: $key")
}
```

### Hosting Navigation (`DestinatorHost`)
Render your navigation graph in Compose using `DestinatorHost`:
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

### 2. Setting Up Activity & Deep Link Resolution (`MainActivity`)
Integrate Destinator in your Activity, resolve incoming deep links, and host the navigation graph:
```kotlin
class MainActivity : AppCompatActivity() {

    private val navigator: Destinator by inject()
    private val registry: Destinator.Registry by inject()
    private val deeplinkResolver: DeeplinkResolver by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Resolve incoming deep link intent to start destination
        val startDestination = deeplinkResolver.resolve(intent)
        startDestination?.let {
            navigator.resetTo(startDestination)
        }

        setContent {
            MaterialTheme {
                DestinatorHost(
                    destinator = navigator,
                    registry = registry
                )
            }
        }
    }
}
```

### 3. Deep Link Manifest Configuration (`AndroidManifest.xml`)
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
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.Scene
import androidx.navigationevent.NavigationEvent
import com.gery711k.navigation.transition.Transition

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
Combine deep link matchers (`UriDeepLinkMatcher`) and custom transitions (`Transition.transition`) directly within your Koin installer modules:
```kotlin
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
        // Mark this destination to be displayed inside a ModalBottomSheet
        BottomSheetSceneStrategy.bottomSheet() 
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

## 📥 Installation

Destinator is hosted as a **public package on GitHub Packages**. To include the `:navigation` library in your Android project:

### 1. Configure Repository
Add the GitHub Packages repository to your project's `settings.gradle.kts` (`dependencyResolutionManagement`) or root `build.gradle.kts`:
```kotlin
repositories {
    maven {
        name = "GitHubPackages"
        url = uri("https://maven.pkg.github.com/gery711k/Destinator")
    }
}
```

### 2. Add Dependency
Add the dependency in your module's `build.gradle.kts`:
```kotlin
dependencies {
    implementation("com.gery711k:destinator:0.9.0")
}
```

---

## 🚀 Getting Started

### Prerequisites
- Android Studio Ladybug / Koala or newer
- JDK 17 or higher
- Jetpack Compose & Jetpack Navigation 3 (`androidx.navigation3`)

### Build & Test
To build the library and project from the command line:
```bash
./gradlew build
```

To run unit tests:
```bash
./gradlew test
```

---

## 📄 License

Destinator is open-source software licensed under the [Apache License 2.0](LICENSE).
