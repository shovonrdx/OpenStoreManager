# Keep Shizuku UserService and AIDL classes
-keep class com.openstore.manager.shizuku.** { *; }
-keep class rikka.shizuku.** { *; }

# Keep Kotlinx Serialization models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.openstore.manager.data.remote.**$$serializer { *; }
-keepclassmembers class com.openstore.manager.data.remote.** {
    *** Companion;
}
