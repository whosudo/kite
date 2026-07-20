# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

# ============================================================
#  Project keep rules (R8 full mode enabled)
# ============================================================

# --- Keep line numbers for readable crash traces ---
-keepattributes SourceFile,LineNumberTable
-keepattributes Signature,Exceptions,InnerClasses,EnclosingMethod
-keepattributes *Annotation*,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations

# --- Kotlin ---
-dontwarn kotlin.**
-keepclassmembers class **$WhenMappings { <fields>; }
-keep class kotlin.Metadata { *; }

# --- App classes (models are (de)serialized by Gson via reflection) ---
# Keeping the whole app package guarantees JSON field names survive R8
# and avoids reflection-based crashes; app code is tiny vs libraries.
-keep class com.example.myapp.** { *; }

# --- Gson ---
-keep class com.google.gson.** { *; }
-keep,allowobfuscation,allowshrinking class * extends com.google.gson.reflect.TypeToken
-keep,allowobfuscation,allowshrinking class com.google.gson.reflect.TypeToken
-keepclassmembers,allowobfuscation class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
-dontwarn com.google.gson.**

# --- OkHttp / Okio ---
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-keepnames class okhttp3.internal.publicsuffix.PublicSuffixDatabase

# --- jsoup ---
-keep class org.jsoup.** { *; }
-dontwarn org.jsoup.**

# --- Markwon + JLatexMath (LaTeX rendering) ---
-keep class io.noties.** { *; }
-keep class org.commonmark.** { *; }
-keep class org.scilab.forge.jlatexmath.** { *; }
-dontwarn io.noties.**
-dontwarn ru.noties.**
-dontwarn org.commonmark.**
-dontwarn org.scilab.forge.jlatexmath.**

# --- Apache POI (docx/xlsx/pptx via reflection + XmlBeans) ---
-keep class org.apache.poi.** { *; }
-keep class org.openxmlformats.** { *; }
-keep class com.microsoft.schemas.** { *; }
-keep class org.apache.xmlbeans.** { *; }
-keep class schemaorg_apache_xmlbeans.** { *; }
-dontwarn org.apache.poi.**
-dontwarn org.openxmlformats.**
-dontwarn com.microsoft.schemas.**
-dontwarn org.apache.xmlbeans.**
-dontwarn org.apache.commons.**
-dontwarn org.apache.logging.**
-dontwarn org.etsi.**
-dontwarn org.w3c.dom.**
-dontwarn javax.xml.**
-dontwarn com.graphbuilder.**
-dontwarn java.awt.**
-dontwarn javax.imageio.**
-dontwarn org.osgi.**
-dontwarn aQute.**