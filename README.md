# Nimons360
<p align="center">
    <img src="https://github.com/user-attachments/assets/5bc7d85d-9703-4ed3-adc7-a623004ec6c9" width="300">
</p>

## About <a name="about"></a>

<p align="justify"> 

Nimons360 is an Android application designed to help users stay connected within family groups. It provides features for authentication, profile management, family discovery and joining, and a map-based interface for viewing location-related family information.

The application is built using a hybrid UI approach combining Jetpack Compose and XML, and follows a modern Android architecture with dependency injection, local data storage, network integration, and testing support.


## How to Run 

### Prerequisites
- Android Studio
- Android SDK
- JDK 
- An Android emulator or physical device


### Setup
1. Clone this repository:
   ```bash
   https://github.com/Labpro-22/ms1-k02-tbi.git
    ````

2. Navigate to the project directory:

   ```bash
   cd ms1-k02-tbi
   ```
### Run from Android Studio

1. Open the project folder in Android Studio.
2. Wait for Gradle sync to complete.
3. Select the `app` run configuration.
4. Choose an emulator or connected device, then click **Run**.

### Run from Command Line

#### **Windows (PowerShell / CMD)**

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:installDebug
```

#### **Linux / macOS**

```bash
./gradlew :app:assembleDebug
./gradlew :app:installDebug
```

## Libraries Used

### Core Android and UI
- AndroidX Core KTX
- AndroidX Lifecycle (runtime, ViewModel, Compose integration)
- Jetpack Compose (BOM, UI, Material 3)
- AndroidX RecyclerView and SwipeRefreshLayout
- Google Material Components

### Dependency Injection
- Hilt (with KSP compiler)

### Network and Serialization
- Retrofit
- Moshi (with Kotlin codegen via KSP)
- OkHttp + Logging Interceptor

### Local Data and Security
- Room (runtime, KTX, compiler)
- SQLCipher for encrypted database support
- AndroidX Security Crypto
- DataStore Preferences
- Google Tink (Android)

### Media, Maps, and Device Services
- Coil 3 (core, Compose, OkHttp integration)
- osmdroid
- Google Play Services Location

### Utilities
- Timber

### Testing
- JUnit 4
- Kotlin Coroutines Test
- AndroidX JUnit
- Compose UI Test libraries</p>


## Snapshots

### Login Page
<p align="center">
  <img src="screenshot/login_page.jpg" height="500"/>
</p>

### Home Page
<p align="center">
  <img src="screenshot/home_page.jpg" height="500"/>
</p>

### Map Page
<p align="center">
  <img src="screenshot/map_page.jpg" height="500"/>
</p>

### Family Page
<p align="center">
  <img src="screenshot/family_page.jpg" height="500"/>
</p>

### Create Family Page
<p align="center">
  <img src="screenshot/create_family_page.jpg" height="500"/>
</p>

### Family Detail Page
<p align="center">
  <img src="screenshot/family_detail.jpg" height="500"/>
</p>

### Join Family
<p align="center">
  <img src="screenshot/join_family.jpg" height="500"/>
</p>

### Profile Page
<p align="center">
  <img src="screenshot/profile_page.jpg" height="500"/>
</p>

### Disconnected
<p align="center">
  <img src="screenshot/disconnected.jpg" height="500"/>
</p>

## Accessibility

### Suggestions
<p align="center">
  <img src="screenshot/touch_target_suggestion.jpg" width="200"/>
  <img src="screenshot/text_scaling_suggestion.jpg" width="200"/>
  <img src="screenshot/text_contrast_suggestion.jpg" width="200"/>
  <img src="screenshot/item_descriptions_suggestion.jpg" width="200"/>
  <img src="screenshot/image_contrast_suggestion.jpg" width="200"/>
</p>

### Fixes

- **Touch Targets**  
  Ensure interactive elements are at least **48dp × 48dp**. Expand tappable areas using padding or assign click actions to parent containers if needed.

- **Accessibility Labels**  
  Provide meaningful descriptions only for important or interactive elements. Avoid redundant or duplicate announcements, and make actions descriptive (e.g., “Join Family A”).

- **Text & Layout Scaling**  
  Use flexible layouts (`wrap_content`, minimum sizes) to prevent clipping. Ensure UI adapts well to larger font sizes with sufficient spacing and padding.

- **Text Contrast**  
  Maintain readable contrast between text and background (≈4.5:1). Prefer clear, high-contrast color combinations and avoid low-opacity text.

- **Image & Icon Visibility**  
  Ensure icons and images are clearly visible against their background. Keep contrast consistent and avoid excessive tinting.

### Result
<p align="center">
  <img src="screenshot/no_suggestion.jpg" height="300"/>
</p>

## Contributors

| Name | NIM | Responsibilities | Estimated Hours |
|------|-----|------------------|-----------------|
| Sabilul Huda | 13523072 | Map, Location & permissions, WebSocket, Sensors, Favorite location | 45–50 hours |
| Athian Nugraha Muarajuang | 13523106 | Home, Create&Detail Family, Pin Family, Search & Filter Family | 45–50 hours |
| Henry Filberto Shenelo | 13523108 | Authentication flow, MainActivity (navbar, header, FAB), Profile page, Network sensing  | 45–50 hours |
