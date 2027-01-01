plugins {
    id("com.android.application") version "8.5.2" apply false
    id("com.android.library") version "8.5.2" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
}

subprojects {
    configurations.all {
        resolutionStrategy {
            force("androidx.annotation:annotation:1.8.2")
            force("androidx.annotation:annotation-jvm:1.8.2")
            force("androidx.slidingpanelayout:slidingpanelayout:1.2.0")
            force("androidx.window:window:1.2.0")
            force("androidx.tracing:tracing:1.2.0")
            force("androidx.activity:activity:1.8.1")
            force("androidx.activity:activity-ktx:1.8.1")
            force("androidx.fragment:fragment:1.7.1")
            force("androidx.fragment:fragment-ktx:1.7.1")
            force("androidx.savedstate:savedstate:1.2.1")
            force("androidx.savedstate:savedstate-ktx:1.2.1")
            force("androidx.collection:collection:1.2.0")
            force("androidx.collection:collection-jvm:1.4.2")
            force("androidx.lifecycle:lifecycle-common:2.7.0")
            force("androidx.lifecycle:lifecycle-runtime:2.7.0")
            force("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
            force("androidx.lifecycle:lifecycle-viewmodel:2.7.0")
            force("androidx.lifecycle:lifecycle-viewmodel-ktx:2.7.0")
            force("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
            force("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.7.3")
            force("org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm:1.7.3")
        }
    }

    tasks.matching { it.name.contains("Annotations") }.configureEach {
        enabled = false
    }

    afterEvaluate {
        tasks.matching { it.name.contains("LibJars") }.configureEach {
            doFirst {
                val typedefDir = file("${layout.buildDirectory.get().asFile}/intermediates/annotations_typedef_file/debug/extractDebugAnnotations")
                typedefDir.mkdirs()
                val typedefFile = file("${typedefDir.absolutePath}/typedefs.txt")
                if (!typedefFile.exists()) {
                    typedefFile.writeText("")
                }
            }
        }
    }
}
