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

# Preserve kotlinx.serialization metadata for JSON config, sync DTOs & navigation routes
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.SerializationKt
-keep,includedescriptorclasses class com.example.domain.model.**$$serializer { *; }
-keep,includedescriptorclasses class com.example.domain.version.**$$serializer { *; }
-keep,includedescriptorclasses class com.example.sync.**$$serializer { *; }
-keep,includedescriptorclasses class com.example.transfer.**$$serializer { *; }
-keep class com.example.HomeRoute { *; }
-keep class com.example.CalendarRoute { *; }
-keep class com.example.CircuitsRoute { *; }
-keep class com.example.SettingsRoute { *; }
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
