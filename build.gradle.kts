plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt.android) apply false
}

// Keep Gradle intermediates outside OneDrive to avoid file-locking failures on Windows.
if (rootDir.absolutePath.contains("OneDrive", ignoreCase = true)) {
    val externalBuildBase = System.getenv("LOCALAPPDATA")
        ?.let { file("$it/Android/builds/peekly") }
        ?: file("${System.getProperty("java.io.tmpdir")}/peekly-build")

    subprojects {
        layout.buildDirectory.set(file("$externalBuildBase/${project.name}"))
    }
}
