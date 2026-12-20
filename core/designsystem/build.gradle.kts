plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "app.redacted.reader.designsystem"
    compileSdk {
        version = release(libs.versions.compileSdk.get().toInt()) {
            minorApiLevel = libs.versions.compileSdkMinor.get().toInt()
        }
    }
    defaultConfig.minSdk = libs.versions.minSdk.get().toInt()
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures.compose = true
    testOptions.unitTests.isIncludeAndroidResources = true
}

apply(from = rootProject.file("gradle/screenshots.gradle.kts"))
androidComponents.onVariants { variant ->
    variant.hostTests.values.forEach { it.sources.kotlin?.addStaticSourceDirectory(rootProject.file("gradle/screenshots").path) }
}

dependencies {
    api(project(":core:model"))
    api(platform(libs.compose.bom))
    api(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)
    testImplementation(libs.junit)
    "androidForTests"(libs.robolectric.android)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi.compose)
}
