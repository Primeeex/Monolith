# Monolith Release ProGuard / R8 Rules

# Keep Room database, DAOs, and entity data classes
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class com.example.data.** { *; }

# OkHttp & Okio optional platform classes
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Preserve line numbers for readable crash reports without exposing original file names
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
