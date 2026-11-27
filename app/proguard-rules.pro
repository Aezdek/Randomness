# kotlinx.serialization: keep generated serializers for the sync and storage models.
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class xyz.aezdek.lockin.** {
    *** Companion;
}
-keepclasseswithmembers class xyz.aezdek.lockin.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
