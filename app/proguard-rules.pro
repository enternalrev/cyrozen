-keepattributes *Annotation*
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
-keep,includedescriptorclasses class com.enternalrev.cyrozen.**$$serializer { *; }
-keepclassmembers class com.enternalrev.cyrozen.** {
    *** Companion;
}
-dontwarn org.jsoup.**
-dontwarn okhttp3.**
