# KLOK CHAT API — R8 rules
# Keep kotlinx.serialization generated serializers for @Serializable models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.klokchat.api.domain.model.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class com.klokchat.api.domain.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.klokchat.api.domain.model.**$$serializer { *; }

# OkHttp / Tink
-dontwarn okhttp3.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-keep class com.google.crypto.tink.** { *; }
# Tink hybrid HPKE paths reference platform classes that do not exist on minSdk 26
-dontwarn android.crypto.hpke.Hpke
-dontwarn android.crypto.hpke.Message
