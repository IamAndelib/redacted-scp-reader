// Plugins are declared here once, so every module uses the same version.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.spotless)
    alias(libs.plugins.detekt)
}

// One formatter for the whole codebase: ktlint, with the style set in .editorconfig.
spotless {
    kotlin {
        target("app/src/**/*.kt", "core/*/src/**/*.kt", "gradle/**/*.kt")
        ktlint(libs.versions.ktlint.get())
    }
    kotlinGradle {
        target("*.gradle.kts", "app/*.gradle.kts", "core/*/*.gradle.kts", "gradle/*.gradle.kts")
        ktlint(libs.versions.ktlint.get())
    }
}

// Code checks for every module, from the root: long functions, deep nesting and the like.
detekt {
    source.setFrom(fileTree(".") { include("app/src/*/kotlin/**/*.kt", "core/*/src/*/kotlin/**/*.kt") })
    buildUponDefaultConfig = true
    parallel = true
    // What was there when detekt came, to be made simpler bit by bit; nothing new may join it.
    baseline = file("config/detekt/baseline.xml")
}

// Kotlin's extra checks (unused variables, redundant code and the like) in every module.
subprojects {
    tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask<*>>().configureEach {
        compilerOptions.extraWarnings.set(true)
    }
}
