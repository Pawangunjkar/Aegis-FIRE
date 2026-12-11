# R8 / ProGuard keep rules for Aegis FIRE release builds

-keepattributes SourceFile,LineNumberTable
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault

# Kotlin metadata & Moshi codegen models / generated JsonAdapters
-keep class kotlin.Metadata { *; }
-keep @com.squareup.moshi.JsonClass class * { *; }
-keepclassmembers @com.squareup.moshi.JsonClass class * {
    <init>(...);
}
-keep class com.example.models.** { *; }
-keep class * extends com.squareup.moshi.JsonAdapter {
    public <init>(com.squareup.moshi.Moshi);
    public <init>(com.squareup.moshi.Moshi, java.lang.reflect.Type[]);
}
-keepnames class com.squareup.moshi.** { *; }

# Google Play Billing Library
-keep class com.android.billingclient.api.** { *; }
-keep class com.google.android.gms.internal.play_billing.** { *; }
-dontwarn com.android.billingclient.api.**

# Google Mobile Ads & UMP GDPR Consent SDK
-keep class com.google.android.gms.ads.** { *; }
-keep class com.google.android.ump.** { *; }
-keepclassmembers class * {
    @com.google.android.gms.ads.mediation.MediationAdapter *;
}
-dontwarn com.google.android.gms.ads.**
-dontwarn com.google.android.ump.**

# Google Play In-App Review
-keep class com.google.android.play.core.review.** { *; }
-dontwarn com.google.android.play.core.review.**
