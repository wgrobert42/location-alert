# Mi Parada — R8 rules. Libraries (Compose, MapLibre, OkHttp, kotlinx.serialization)
# ship their own consumer rules; these cover our serialized models and optional deps.

# Data file models (kotlinx.serialization)
-keepclassmembers @kotlinx.serialization.Serializable class com.miparada.core.** {
    *** Companion;
    *** INSTANCE;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.miparada.core.**$$serializer { *; }
-keepattributes *Annotation*, InnerClasses, Signature

# Optional TLS providers and annotation-only references used by OkHttp and friends
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**
-dontwarn com.google.errorprone.annotations.**
