plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions.jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
}

dependencies {
    api(project(":core:model"))
    implementation(libs.jsoup)
    testImplementation(libs.junit)
}

// Without this, Gradle reuses an old result when only CORPUS changes, and CorpusTest silently doesn't run.
tasks.test {
    inputs.property("corpus", providers.environmentVariable("CORPUS").orElse(""))
}
