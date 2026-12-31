# Keep BagiRata model & data classes intact under R8
-keep class com.bagirata.app.model.** { *; }
-keep class com.bagirata.app.data.** { *; }

# Keep AndroidX Credential Manager & Google Identity
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# Keep ML Kit Text Recognition
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**

# Kotlin coroutines & serialization
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement
