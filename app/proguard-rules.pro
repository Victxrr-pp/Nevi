# Nevi - regras ProGuard/R8 (Etapa A.5: release minificado)
# Modelos Gson (ChatRequest/ChatResponse/streaming) vivem em
# com.nevi.app e são preservados inteiros abaixo; sem isso o R8
# renomearia campos JSON (model/messages/stream/delta) e quebraria
# os provedores silenciosamente.
# Manter modelos Retrofit/Gson e entidades Room.
-keepattributes Signature, *Annotation*, Exceptions
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn com.google.crypto.tink.**
-dontwarn androidx.datastore.**
-keep class com.nevi.app.** { *; }
-keep class retrofit2.** { *; }
-keep interface retrofit2.** { *; }
-keep class com.google.gson.** { *; }
-keep class androidx.room.** { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao class * { *; }
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class androidx.datastore.** { *; }
-keep class com.google.crypto.tink.** { *; }
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
