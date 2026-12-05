# Keep Retrofit service interfaces and method parameter annotations
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement
-dontwarn javax.annotation.**

# Keep Gson serialized API DTOs and local SQLite Cart/Domain models
-keep class com.villagenova.app.data.remote.** { *; }
-keep class com.villagenova.app.data.model.** { *; }

# Keep OkHttp / Retrofit runtime reflection
-dontwarn okhttp3.**
-dontwarn okio.**
-keepclassmembers class * extends com.google.gson.TypeAdapter { <init>(...); }
