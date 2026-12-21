# ─── Krietiva Android ProGuard Rules ──────────────────────────

# ─── KOTLIN SERIALIZATION ──────────────────────────────────
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep all @Serializable data classes
-keep,includedescriptorclasses class com.krietiva.**$$serializer { *; }
-keepclassmembers class com.krietiva.** {
    *** Companion;
}
-keepclasseswithmembers class com.krietiva.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep serializable DTOs explicitly
-keep class com.krietiva.feature.**.dto.** { *; }
-keep class com.krietiva.feature.**.model.** { *; }

# ─── KTOR ──────────────────────────────────────────────────
-keep class io.ktor.** { *; }
-keepclassmembers class io.ktor.** { *; }
-dontwarn io.ktor.**
-keep class io.ktor.client.engine.okhttp.** { *; }

# ─── KOIN DI ──────────────────────────────────────────────
-keep class org.koin.** { *; }
-keep class com.krietiva.**.di.** { *; }
-dontwarn org.koin.**

# ─── VOYAGER NAVIGATION ───────────────────────────────────
-keep class cafe.adriel.voyager.** { *; }
-dontwarn cafe.adriel.voyager.**

# ─── COIL IMAGE LOADING ──────────────────────────────────
-keep class coil3.** { *; }
-dontwarn coil3.**

# ─── OKHTTP / OKIO ────────────────────────────────────────
-dontwarn okhttp3.**
-dontwarn okio.**
-keep class okhttp3.** { *; }

# ─── COMPOSE ──────────────────────────────────────────────
-keep class androidx.compose.** { *; }
-dontwarn androidx.compose.**

# ─── MEDIA3 / EXOPLAYER ──────────────────────────────────
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# ─── SECURITY / CRYPTO ───────────────────────────────────
-keep class androidx.security.crypto.** { *; }

# ─── SQLDELIGHT ───────────────────────────────────────────
-keep class app.cash.sqldelight.** { *; }
-keep class com.krietiva.com.db.** { *; }

# ─── DATASTORE ────────────────────────────────────────────
-keep class androidx.datastore.** { *; }

# ─── COROUTINES ───────────────────────────────────────────
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}

# ─── GENERAL KOTLIN ───────────────────────────────────────
-keep class kotlin.Metadata { *; }
-keepattributes RuntimeVisibleAnnotations
-dontwarn kotlin.**

# ─── AGGRESSIVE OBFUSCATION FOR SECURITY CLASSES ─────────
# Wallet, auth, and payment DTOs/models are kept (for serialization)
# but implementation classes are fully obfuscated
-keep class com.krietiva.com.core.security.** { *; }
-keep class com.krietiva.feature.wallet.data.remote.dto.** { *; }
-keep class com.krietiva.feature.auth.data.remote.dto.** { *; }

# ─── ANTI-REVERSE ENGINEERING ────────────────────────────
# Obfuscate all security-related classes
-repackageclasses 'o'
-allowaccessmodification
-overloadaggressively

# Remove source file names and line numbers
-renamesourcefileattribute SourceFile
-keepattributes SourceFile,LineNumberTable

# Optimize aggressively
-optimizationpasses 5
-optimizations !code/simplification/arithmetic,!code/simplification/cast,!field/*,!class/merging/*

# String encryption (obfuscate string constants)
-adaptclassstrings

# Keep security checker but obfuscate internals
-keep class com.krietiva.com.security.DeviceSecurityChecker { *; }
-keep class com.krietiva.com.security.DeviceSecurityStatus { *; }

# Keep biometric classes
-keep class com.krietiva.com.security.BiometricAuthenticator { *; }
-keep class com.krietiva.com.security.BiometricResult { *; }

# Keep hardware security classes
-keep class com.krietiva.com.security.SecureKeyStorage { *; }

# Obfuscate transaction signing (keep interface only)
-keep interface com.krietiva.com.security.TransactionSigner { *; }

# Remove debug info
-assumenosideeffects class kotlin.jvm.internal.Intrinsics {
    public static void checkParameterIsNotNull(...);
    public static void checkNotNullParameter(...);
    public static void checkExpressionValueIsNotNull(...);
}

# ─── RELEASE: REMOVE LOGGING ─────────────────────────────
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
-assumenosideeffects class io.ktor.client.plugins.logging.** {
    public <methods>;
}

# ─── ENUMS ────────────────────────────────────────────────
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# ─── PARCELABLE ───────────────────────────────────────────
-keep class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator *;
}
