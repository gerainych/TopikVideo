# TopikVideo — правила R8 для релизной (обфусцированной) сборки.

# --- Общие атрибуты (нужны Retrofit/Gson/Serialization) ---
-keepattributes Signature, *Annotation*, InnerClasses, EnclosingMethod
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations
-keepattributes MethodParameters
-renamesourcefileattribute SourceFile
-keepattributes SourceFile, LineNumberTable

# --- BuildConfig (анти-тампер сверяет вшитый отпечаток подписи) ---
-keep class com.topikvideo.app.BuildConfig { *; }

# --- libtorrent4j: нативные методы и JNI-обёртки ---
-keep class org.libtorrent4j.** { *; }
-keep class org.libtorrent4j.swig.** { *; }
-keepclassmembers class org.libtorrent4j.** {
    native <methods>;
}

# --- Kotlinx Serialization ---
-dontnote kotlinx.serialization.**
-keep,includedescriptorclasses class com.topikvideo.app.**$$serializer { *; }
-keepclassmembers class com.topikvideo.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.topikvideo.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}

# --- Модели данных (JSON / API-ответы) ---
-keep class com.topikvideo.app.domain.model.** { *; }
-keep class com.topikvideo.app.data.torznab.** { *; }
-keep class com.topikvideo.app.data.update.** { *; }
-keep class com.topikvideo.app.data.tmdb.** { *; }
-keep class com.topikvideo.app.data.settings.** { *; }
-keepclassmembers class com.topikvideo.app.domain.model.** {
    <fields>;
    <init>(...);
}

# --- Retrofit ---
-keepattributes Exceptions
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-keepclasseswithmembers class * {
    @retrofit2.http.* <methods>;
}
-keep interface com.topikvideo.app.data.** { *; }
-dontwarn retrofit2.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.slf4j.**
-dontwarn kotlinx.serialization.**

# --- Room: Entity / DAO / Database ---
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep @androidx.room.Database class * { *; }
-keepclassmembers class * extends androidx.room.RoomDatabase {
    public static ** INSTANCE;
    <init>();
}
-dontwarn androidx.room.paging.**

# --- Media3 / ExoPlayer (встроенный плеер) ---
-keep class androidx.media3.** { *; }
-keep interface androidx.media3.** { *; }
-keepclassmembers class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# --- Coil (постеры) ---
-dontwarn coil.**

# --- AndroidX / Compose ---
-dontwarn androidx.**
