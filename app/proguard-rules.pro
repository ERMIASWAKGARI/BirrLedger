# Project-specific ProGuard / R8 rules for BirrLedger.
# Safe to keep even while isMinifyEnabled is false; protects release builds if shrinking is enabled later.

# Preserve useful stack traces for crash diagnostics without leaking local paths.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-keepattributes Signature,InnerClasses,EnclosingMethod

# Keep Room database schema metadata and generated implementations.
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keepclassmembers class com.example.data.local.entity.** { *; }

# Keep domain enums referenced by name in Room converters and JSON backups.
-keepclassmembers enum com.example.domain.model.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep Firebase App Check & AI Logic service registrars.
-keep class com.google.firebase.components.ComponentRegistrar { *; }
-keep class * implements com.google.firebase.components.ComponentRegistrar { *; }
-dontwarn com.google.errorprone.annotations.**
