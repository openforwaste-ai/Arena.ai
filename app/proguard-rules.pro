# Keep serializable models used by kotlinx.serialization.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keep,includedescriptorclasses class ai.arena.app.data.remote.** { *; }
-keep class kotlinx.serialization.** { *; }

# OkHttp is used directly; no Retrofit runtime is required.
-dontwarn okhttp3.**
