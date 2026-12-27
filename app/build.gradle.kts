plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.googleServices)
}

android {
    namespace = "com.baithakcafe.app"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.baithakcafe.app"
        minSdk = 24
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        buildConfigField("boolean", "USE_LOCAL_BACKEND", "false")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        // Debuggable builds run uncompiled on Android and open about three times slower.
        // Set this to true while you need breakpoints or the Layout Inspector.
        debug {
            isDebuggable = false
        }
        // Separate app that talks to Firebase emulators on this PC (see tools/README.md), never to live data.
        create("localtest") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".localtest"
            matchingFallbacks += "debug"
            buildConfigField("boolean", "USE_LOCAL_BACKEND", "true")
        }
        release {
            optimization {
                enable = false
            }
        }
    }
    lint {
        checkReleaseBuilds = false // run `gradlew lint` yourself; it no longer slows every build
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.firebase.analytics)

    implementation(libs.androidx.navigation.fragment)
    implementation(libs.androidx.navigation.ui)
    implementation(libs.androidx.lifecycle.viewmodel)
    implementation(libs.androidx.lifecycle.livedata)

    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)
    implementation(libs.mpandroidchart)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}
