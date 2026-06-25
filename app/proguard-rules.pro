# Add project specific ProGuard rules here.
# By default, the flags in this file are appended to flags specified in the Android SDK.

# App Functions: keep generated schemas and serializable classes
-keep class androidx.appfunctions.** { *; }
-keep @androidx.appfunctions.AppFunctionSerializable class * { *; }
