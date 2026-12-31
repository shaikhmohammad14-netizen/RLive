-keepattributes *Annotation*
-keepclassmembers class * {
    @kotlinx.serialization.Serializable *;
}
-keep class app.rlive.mumbai.core.model.** { *; }
-keep class app.rlive.mumbai.data.local.** { *; }
-dontwarn org.maplibre.**
