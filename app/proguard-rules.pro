# Keep entry points referenced only through the manifest.
-keep class com.ademesma.powershade.services.** { *; }
-keep class com.ademesma.powershade.PowerShadeApp { *; }
-keep class com.ademesma.powershade.ui.MainActivity { *; }

# Gson serialises theme models reflectively.
-keep class com.ademesma.powershade.theming.model.** { *; }
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
-keepattributes Signature
-keepattributes *Annotation*
-keepattributes InnerClasses
-keepattributes EnclosingMethod

# Compose
-dontwarn androidx.compose.**
