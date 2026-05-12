# MedAI Assist 🏥

**Your Intelligent Health Companion** — an Android application that integrates AI-powered skin disease detection, symptom analysis, and a medical chatbot into a single, cohesive healthcare tool.

---

## 📱 Features

| Module | Description |
|---|---|
| **Skin Disease AI** | Upload or capture a skin image and get a preliminary diagnosis powered by a CNN trained on HAM10000 |
| **Symptom Checker** | Select or type symptoms to receive AI-ranked possible conditions with specialist recommendations |
| **Medical Chatbot** | Conversational AI for health questions, first aid guidance, and doctor referrals |
| **Find Doctors** | Browse specialists by category, filter by rating/availability, and book appointments |
| **Appointments** | Manage upcoming, completed, and cancelled appointments with reschedule/cancel flows |
| **Profile** | User account management, settings, medical history, and saved doctors |

---

## 🛠️ Tech Stack

### Mobile (this project)
- **Language**: Kotlin
- **Build system**: Gradle Kotlin DSL (`build.gradle.kts`)
- **UI**: Jetpack Compose + Material 3
- **Architecture**: MVVM + Hilt DI
- **Navigation**: Jetpack Navigation Compose
- **Local DB**: Room
- **Networking**: Retrofit + OkHttp
- **Image loading**: Coil
- **AI inference**: TensorFlow Lite (HAM10000 model)
- **Async**: Kotlin Coroutines + Flow

### Backend (separate repo)
- Python + FastAPI
- TensorFlow / Keras CNN (trained on HAM10000)
- PostgreSQL / Firebase

---

## 🗂️ Project Structure

```
MedAIAssist/
├── build.gradle.kts                       # Root build file (KTS)
├── settings.gradle.kts                    # Project settings (KTS)
├── gradle/
│   ├── libs.versions.toml                 # Version catalog
│   └── wrapper/gradle-wrapper.properties
└── app/
    ├── build.gradle.kts                   # App module build (KTS)
    ├── proguard-rules.pro
    └── src/main/
        ├── AndroidManifest.xml
        ├── java/com/medai/assist/
        │   ├── MedAIApplication.kt         # Hilt application
        │   ├── MainActivity.kt
        │   ├── navigation/
        │   │   ├── MedAINavGraph.kt        # Navigation routes
        │   │   └── AuthScreens.kt          # Splash, Onboarding, Login, Register
        │   ├── ui/
        │   │   ├── theme/                  # Material3 theme
        │   │   ├── components/             # Shared components (BottomNavBar)
        │   │   ├── home/HomeScreen.kt
        │   │   ├── skin/SkinDiseaseScreen.kt
        │   │   ├── symptom/SymptomCheckerScreen.kt
        │   │   ├── chat/MedicalChatScreen.kt
        │   │   ├── doctors/DoctorsScreen.kt
        │   │   ├── appointments/AppointmentsScreen.kt
        │   │   └── profile/ProfileScreen.kt
        │   ├── data/
        │   │   ├── model/Models.kt         # Domain + Room entities
        │   │   └── repository/
        │   │       ├── Database.kt         # Room DB + DAOs
        │   │       └── ApiService.kt       # Retrofit interface
        │   ├── ml/
        │   │   └── SkinDiseaseClassifier.kt # TFLite wrapper
        │   └── di/
        │       └── AppModule.kt            # Hilt module
        └── res/
            ├── values/strings.xml
            ├── values/themes.xml
            ├── values/colors.xml
            └── xml/file_paths.xml
```

---

## 🚀 Getting Started

### Prerequisites
- Android Studio Hedgehog (2023.1.1) or newer
- JDK 17
- Android SDK 35
- Minimum device: Android 8.0 (API 26)

### Clone & Open
```bash
git clone https://github.com/yourname/MedAIAssist.git
cd MedAIAssist
# Open in Android Studio
```

### Add TFLite Model
1. Train or download a HAM10000 skin disease model
2. Convert to `.tflite` format
3. Place `skin_disease_model.tflite` in `app/src/main/assets/`

The `SkinDiseaseClassifier` automatically falls back to mock inference if the model file is absent (useful during development).

### Configure Backend URL
Edit `app/src/main/java/com/medai/assist/di/AppModule.kt`:
```kotlin
private const val BASE_URL = "http://10.0.2.2:8000/" // emulator → localhost
// Change to your deployed API URL for production
```

### Build
```bash
./gradlew assembleDebug
```

---

## 🧠 AI Dataset

| Dataset | Usage |
|---|---|
| **HAM10000** (10,015 images, 7 classes) | Skin disease CNN training |
| `hmnist_8_8_L.csv` | 8×8 grayscale pixel features (10,015 rows) |
| `hmnist_8_8_RGB.csv` | 8×8 RGB pixel features |
| `hmnist_28_28_L.csv` | 28×28 grayscale features |
| `HAM10000_metadata.csv` | Labels: lesion_id, dx, age, sex, localization |

**Disease Classes (HAM10000)**:
0. Actinic Keratoses (`akiec`)
1. Basal Cell Carcinoma (`bcc`)
2. Benign Keratosis (`bkl`)
3. Dermatofibroma (`df`)
4. Melanoma (`mel`)
5. Melanocytic Nevi (`nv`)
6. Vascular Lesions (`vasc`)

---

## 📐 Architecture

```
UI Layer (Compose)
    ↕ StateFlow/events
ViewModel Layer (Hilt)
    ↕ suspend functions
Repository Layer
    ↕               ↕
Room DB       Retrofit API
(local)       (FastAPI backend)
```

---

## ⚠️ Medical Disclaimer

MedAI Assist is designed for **preliminary informational purposes only**. It does **not** replace professional medical advice, diagnosis, or treatment. Always seek the guidance of a qualified healthcare provider with any questions regarding a medical condition.

---

## 📄 License

MIT License — see [LICENSE](LICENSE) for details.
