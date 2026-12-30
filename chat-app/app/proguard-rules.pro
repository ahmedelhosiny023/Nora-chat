# R8 is on for release. These keeps are the ones this app cannot survive without.

# Firebase Auth / Messaging are reached through reflection and their own registries.
-keep class com.google.firebase.** { *; }
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**

# Kotlin coroutines service loader entries.
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** { volatile <fields>; }

# Compose keeps its own runtime; only the reflection entry points matter.
-keep class androidx.compose.runtime.** { *; }

# The app's own model classes are serialised to and from storage by name.
-keep class com.manzouma.app.data.** { *; }
-keep class com.manzouma.app.ui.ManzoomaUiState { *; }
-keep class com.manzouma.app.ui.**$* { *; }

# Keep line numbers so a crash report still names a line.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# R8 keeps shrinking and obfuscation; the optimizer passes are skipped so the build fits
# the machine it runs on.
