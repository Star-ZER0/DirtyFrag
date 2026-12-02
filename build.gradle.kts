plugins {
    id("com.android.application") version "9.4.1" apply false
    // Built-in Kotlin: AGP 9 compiles Kotlin sources itself. Pinning the
    // compose compiler plugin also aligns KGP to 2.4.21 (>= AGP's 2.2.10
    // runtime minimum) - no org.jetbrains.kotlin.android declaration.
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
}
