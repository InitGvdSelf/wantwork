import java.util.Properties
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose") // <-- ВАЖНО
}

// Read BASE_URL from local.properties or use default
val baseUrl = run {
    val defaultUrl = "http://10.0.2.2:8080/"
    val envUrl = System.getenv("WANTWORK_BASE_URL")
    if (envUrl != null) {
        envUrl
    } else {
        val localPropertiesFile = rootProject.file("local.properties")
        if (localPropertiesFile.exists()) {
            val props = Properties()
            localPropertiesFile.inputStream().use { stream ->
                props.load(stream)
            }
            props.getProperty("WANTWORK_BASE_URL") ?: defaultUrl
        } else {
            defaultUrl
        }
    }
}

android {
    namespace = "com.example.wantwork"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.wantwork"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
        
        buildConfigField("String", "BASE_URL", "\"$baseUrl\"")
    }

    buildFeatures { 
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.01.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")
    // Retrofit + Gson
    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    implementation("com.squareup.retrofit2:converter-gson:2.9.0")
// OkHttp + логирование
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
// viewModelScope (если ещё не подключен)
    implementation ("androidx.lifecycle:lifecycle-viewmodel-ktx:2.6.2")
// корутины (если ещё не подключены)
    implementation ("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.navigation:navigation-compose:2.8.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.6")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("io.coil-kt:coil-compose:2.7.0")
}