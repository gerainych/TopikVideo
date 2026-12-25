# TopikVideo — правила ProGuard/R8 (заготовка на будущее: release пока без минификации).

# libtorrent4j: нативные методы и JNI-обёртки
-keep class org.libtorrent4j.** { *; }
-keep class org.libtorrent4j.swig.** { *; }
-keepclassmembers class org.libtorrent4j.** {
    native <methods>;
}

# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keep,includedescriptorclasses class com.topikvideo.app.**$$serializer { *; }
-keepclassmembers class com.topikvideo.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.topikvideo.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# OkHttp / Retrofit
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.slf4j.**
