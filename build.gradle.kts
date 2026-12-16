plugins {
    alias(libs.plugins.android.application) apply false
    // AGP compiles Kotlin itself; declaring the Kotlin plugin here pins the version it uses.
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.compose) apply false
}
