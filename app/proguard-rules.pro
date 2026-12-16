# Keep HyperIsland-ToolKit serialization models
-keep class io.github.d4viddf.hyperisland_kit.** { *; }
-keep class com.renxing.hyperotp.data.** { *; }

# Keep kotlinx.serialization serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.renxing.hyperotp.**$$serializer { *; }
-keepclassmembers class com.renxing.hyperotp.** {
    *** Companion;
}
-keepclasseswithmembers class com.renxing.hyperotp.** {
    kotlinx.serialization.KSerializer serializer(...);
}
