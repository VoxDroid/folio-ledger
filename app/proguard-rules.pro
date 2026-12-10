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

# Preserve line numbers and source file info for Play Console crash symbolication
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve Firebase Firestore data models and reflection constructors/fields
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepclassmembers class com.example.data.model.** { *; }
-keep class com.example.data.model.** { *; }

# Preserve Google Play Billing AIDL and response classes
-keep class com.android.vending.billing.** { *; }
-keep class com.android.billingclient.** { *; }

