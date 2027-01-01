// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.hiltAndroid) apply false
    alias(libs.plugins.serialization) apply false
    alias(libs.plugins.kotlin.kapt) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.jetbrains.kotlin.jvm) apply false
    alias(libs.plugins.dependency.analysis)
}

buildscript {
    repositories {
        google()
    }
    dependencies {
        classpath(libs.navigation.safe.args.gradle.plugin)
        // AGP still requests older parsers and certificate libraries. Keep the
        // patched versions on the build classpath without adding them to the APK.
        constraints {
            classpath(libs.bcpkix)
            classpath(libs.commons.lang3)
            classpath(libs.jdom)
            classpath(libs.jose4j)
        }
    }
}

subprojects {
    val constraints = dependencies.constraints
    configurations.configureEach {
        when (name) {
            "implementation" -> {
                // Standalone modules can resolve older versions through Retrofit,
                // Coil or DataStore even when the app already uses patched ones.
                constraints.add(name, libs.okhttp.get())
                constraints.add(name, libs.kotlinx.serialization.json.get())
            }
            "kapt", "kaptTest", "kaptAndroidTest" -> {
                // Hilt needs a reader for the compiler's metadata version and
                // still requests Guava from before its deserialization fix.
                constraints.add(name, libs.kotlin.metadata.get())
                constraints.add(name, libs.guava.get())
            }
        }
    }
}
