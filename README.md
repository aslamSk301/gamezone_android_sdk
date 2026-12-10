# GameZone Android Kotlin SDK (`gamezone-android-sdk`)

A 100% native **Jetpack Compose** Android SDK for integrating the **GameZone Rewarded Offerwall** with a **PubScale-inspired UI**, **instant caching**, **real-time level/task progress tracking**, and **portrait-locked presentation**.

---

## 📦 Installation

Include the `:gamezone-sdk` module in your Android project (`settings.gradle.kts` / JitPack):

```kotlin
// app/build.gradle.kts
dependencies {
    implementation(project(":gamezone-sdk"))
}
```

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
