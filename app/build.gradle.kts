plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "com.example.incash_proyecto"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.incash_proyecto"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            // Sin packageScope: optimizar solo las librerías dejaba clases de la app sin acceso
            // a clases renombradas de Kotlin y el APK de release se cerraba al abrir (IllegalAccessError).
            optimization {
                enable = true
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.0")
}