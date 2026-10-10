// Top-level build file.
plugins {
    alias(libs.plugins.android.application) apply false
    // Never applied (AGP 9 has built-in Kotlin); declared here only to pin the KGP version.
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}
