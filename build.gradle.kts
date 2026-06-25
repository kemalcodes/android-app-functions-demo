// Top-level build file where you can add configuration options common to all sub-projects.
// Note: 'kotlin.android' plugin is no longer required since AGP 9.0 — Kotlin support is built in.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.ksp) apply false
}
