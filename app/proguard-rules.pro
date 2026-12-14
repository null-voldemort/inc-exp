# R8 / ProGuard rules for Income & Expense

-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Kotlinx Serialization & API Models
-keepattributes *Annotation*,InnerClasses
-keepclassmembers class com.example.data.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.data.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class com.example.domain.update.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.domain.update.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class com.example.ui.shell.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.ui.shell.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Retrofit API interfaces & generic return signatures
-keepattributes Signature,Exceptions
-keep interface com.example.data.remote.LedgerApi { *; }
-dontwarn retrofit2.**
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}

# Room Database
-keep class com.example.data.local.OfflineCacheDatabase { *; }
-keep class com.example.data.local.OfflineCacheDatabase_Impl { *; }
-keep class com.example.data.local.OfflineCacheDao { *; }
-keep @androidx.room.Entity class com.example.data.local.** { *; }

# App metadata & Android components
-keep class com.example.BuildConfig { *; }
-keep class com.example.core.update.UpdateCheckWorker { *; }

# Third-party library warnings safely ignored in R8
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_snuff.IgnoreJRERequirement
