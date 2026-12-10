# GameZone Android Kotlin SDK (`gamezone-android-sdk`)

A 100% native **Jetpack Compose** Android SDK for integrating the **GameZone Rewarded Offerwall** with a **PubScale-inspired UI**, **instant caching**, **real-time level/task progress tracking**, and **portrait-locked presentation**.

---

## 📦 Installation

Include the `:gamezone-sdk` module in your Android project:

**Step 1 — Add JitPack repository** in your root `settings.gradle.kts`:

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
    }
}
```

**Step 2 — Add dependency** in your app's `build.gradle.kts`:

```kotlin
dependencies {
    implementation("com.github.aslamSk301:gamezone_android_sdk:1.0.0")
}
```

**Source:** [github.com/aslamSk301/gamezone_android_sdk](https://github.com/aslamSk301/gamezone_android_sdk)

---

## 🚀 Quick Start (In 2 Lines)

### 1. Initialize once (in `Application.onCreate()` or `MainActivity.onCreate()`)
No `baseUrl` required—automatically connects to GameZone production!

```kotlin
import com.gamezone.sdk.GameZone
import com.gamezone.sdk.GameZoneConfig

GameZone.initialize(
    context = this,
    config = GameZoneConfig(
        appId = "YOUR_GAMEZONE_APP_ID", // From GameZone Dashboard
        appName = "My Rewards App",
    ),
)
```

### 2. Open the Offerwall
```kotlin
GameZone.showOfferwall(
    context = this,
    userId = "user_firebase_uid_123", // Your user's stable ID
    userTier = 1,                     // Country/reward tier (1 to 4)
)
```
