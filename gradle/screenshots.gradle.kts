// Tests that draw screens without a phone and compare them with the pictures in src/test/screenshots.
//   ./gradlew testDebugUnitTest            fails when a screen looks different; build/outputs/roborazzi shows where
//   ./gradlew testDebugUnitTest -Precord   writes new pictures to build/screenshots: look at them, then copy them over

// Otherwise Robolectric downloads Android by itself, past Gradle's cache and checks.
val androidForTests = configurations.create("androidForTests") { isTransitive = false }
val android = tasks.register<Sync>("androidForTests") {
    from(androidForTests)
    into(layout.buildDirectory.dir("android-for-tests"))
}
val record = providers.gradleProperty("record").isPresent

tasks.withType<Test>().configureEach {
    dependsOn(android)
    systemProperty("robolectric.offline", "true")
    // Robolectric can't find files in a folder with spaces or brackets in its name, so it gets there by a link.
    val folder = layout.buildDirectory.dir("android-for-tests").get().asFile.toPath()
    doFirst {
        val link = java.nio.file.Files.createTempDirectory("robolectric").resolve("android")
        java.nio.file.Files.createSymbolicLink(link, folder)
        (this as Test).systemProperty("robolectric.dependency.dir", link.toString())
    }
    systemProperty("roborazzi.test.${if (record) "record" else "verify"}", "true")
    systemProperty("screenshots", if (record) "build/screenshots" else "src/test/screenshots")
    inputs.dir(layout.projectDirectory.dir("src/test/screenshots")).optional().withPropertyName("screenshots")
    if (record) outputs.upToDateWhen { false }
}
