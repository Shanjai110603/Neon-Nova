import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

/** Release key, from the git-ignored keystore.properties or from environment variables. See docs/RELEASE.md. */
val signing = Properties().apply {
    rootProject.file("keystore.properties").takeIf { it.exists() }?.inputStream()?.use(::load)
    for (name in listOf("storeFile", "storePassword", "keyAlias", "keyPassword")) {
        System.getenv("RELEASE_" + name.replace(Regex("([A-Z])"), "_$1").uppercase())?.let { setProperty(name, it) }
    }
}

android {
    namespace = "org.nextgen.launcher"
    compileSdk = 36

    defaultConfig {
        applicationId = "org.nextgen.launcher"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (signing.containsKey("storeFile")) create("release") {
            storeFile = rootProject.file(signing.getProperty("storeFile"))
            storePassword = signing.getProperty("storePassword")
            keyAlias = signing.getProperty("keyAlias")
            keyPassword = signing.getProperty("keyPassword")
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.findByName("release") // unsigned without a key
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        // Views are only created in code, and the app is English only for now.
        disable += setOf("ViewConstructor", "SetTextI18n")
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        // ./gradlew :launcher-app:testDebugUnitTest -Pscreenshots=<dir> also writes screenshots
        unitTests.all { test ->
            (project.findProperty("screenshots") as String?)?.let { test.systemProperty("screenshots", it) }
        }
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(project(":launcher-features"))
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.activity:activity-ktx:1.8.1")
    implementation("androidx.fragment:fragment-ktx:1.7.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
}
