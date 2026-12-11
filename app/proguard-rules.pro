# Nevi - regras ProGuard/R8 (estabilizacao P0)
# Manter modelos Retrofit/Gson e entidades Room.
-keepattributes Signature, *Annotation*, Exceptions
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-keep class com.nevi.app.** { *; }
-keep class retrofit2.** { *; }
-keep interface retrofit2.** { *; }
-keep class com.google.gson.** { *; }
-keep class androidx.room.** { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao class * { *; }
-keep class * extends androidx.room.RoomDatabase { *; }
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
