# Keep WebView profile/annotations (androidx.webkit) — library consumer rules handle it.
# Compose
-keep class androidx.compose.runtime.** { *; }
# Kotlin coroutines
-dontwarn kotlinx.coroutines.**
# Hilt / Dagger generated code is kept by its own rules.
# MockK in tests only — not packaged.
-dontwarn org.robolectric.**
