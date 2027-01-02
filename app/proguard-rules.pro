-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod, SourceFile, LineNumberTable
-keep class com.creamini.core.model.** { *; }
-keep class com.creamini.core.data.crash.** { *; }
-keep class com.creamini.core.data.db.** { *; }
-keep class com.creamini.core.data.reminder.** { *; }
-keep class com.creamini.core.data.sync.** { *; }
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep,includedescriptorclasses class com.creamini.**$$serializer { *; }
-keepclassmembers class com.creamini.** {
    *** Companion;
}
-keepclasseswithmembers class com.creamini.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-dontwarn kotlinx.serialization.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn com.google.errorprone.annotations.**
