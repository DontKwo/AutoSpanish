-dontobfuscate
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*

-keep class com.autospanish.app.grammar.** { *; }
-keep class com.autospanish.app.data.** { *; }
-keep class com.autospanish.app.export.** { *; }

-keepclassmembers,allowobfuscation class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

-dontwarn retrofit2.**
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response

-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement
