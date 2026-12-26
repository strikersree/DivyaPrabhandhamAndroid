plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.srinivaskannan.divyaprabhandham"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.srinivaskannan.divyaprabhandham"
        minSdk = 26
        targetSdk = 36
        versionCode = 24
        versionName = "2.1"
        vectorDrawables { useSupportLibrary = true }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        debug {
            applicationIdSuffix = ".debug"
        }
    }

    // Play Billing calls TextUtils when it reads a product; SuiteOfferTest needs one.
    testOptions { unitTests.isReturnDefaultValues = true }

    // The bundled corpus is ~5.7 MB of JSON. Leaving it uncompressed costs
    // download size but removes the inflate step from cold start, which is
    // the slowest part of loading 3,884 verses. Compressed is the better
    // trade here: the inflate is cheap next to parsing, and it happens once
    // on a background thread behind the splash screen.
    androidResources {
        noCompress += listOf()
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = false
    }

    kotlinOptions {
        jvmTarget = "17"

        // Material 3's newer surfaces — the adaptive navigation suite, the
        // time picker, the search bar — sit behind opt-in markers, and which
        // ones are experimental moves between releases. Declaring them here
        // rather than sprinkling @OptIn through the screens means a marker that
        // graduates, or that is named differently in the resolved version,
        // costs a warning instead of a build failure.
        //
        // ExperimentalMaterial3ExpressiveApi is deliberately absent: in 1.4.0
        // that marker is itself `internal`, so opting in is not possible. See
        // ui/theme/Theme.kt.
        freeCompilerArgs += listOf(
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi",
            "-opt-in=androidx.compose.material3.adaptive.navigationsuite.ExperimentalMaterial3AdaptiveNavigationSuiteApi",
            "-opt-in=androidx.compose.foundation.ExperimentalFoundationApi",
            "-opt-in=kotlinx.coroutines.FlowPreview",
            "-opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi",
        )
    }

    buildFeatures {
        compose = true
        // Needed for BuildConfig.DEBUG, which gates real vs. test AdMob ad
        // unit IDs (ads/AdConfig.kt) — AGP disables BuildConfig generation
        // by default since 8.0, so this must be explicit.
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.ui.text.google.fonts)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material3.window.size)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.material3.adaptive)
    implementation(libs.androidx.compose.material3.adaptive.layout)
    implementation(libs.androidx.compose.material3.adaptive.navigation)
    implementation(libs.androidx.compose.material3.adaptive.suite)

    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)

    implementation(libs.androidx.work.runtime.ktx)

    // Recitation playback hands off to YouTube Music / YouTube rather than
    // playing audio in-process, so no Media3 dependency is needed. See
    // media/RecitationLauncher.kt for why.

    // Google account sync, replacing the iOS build's iCloud key-value store.
    implementation(libs.play.services.auth)
    implementation(libs.play.app.update)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services)
    implementation(libs.google.id)

    // Tip jar. Google Play Billing replaces StoreKit.
    implementation(libs.billing.ktx)
    implementation(libs.play.services.ads)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    // The android.jar stub throws on every org.json call, so unit tests
    // that read the bundled corpus need a real implementation.
    testImplementation(libs.org.json)
    androidTestImplementation(libs.androidx.junit)
}
