buildscript {
    dependencies {
        classpath("com.google.gms:google-services:4.4.0")  // Fixed: Add quotes
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.android) apply false
}