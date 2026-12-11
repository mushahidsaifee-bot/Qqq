# ProGuard / R8 rules for Ahle Baith production release builds

# Preserve source file and line numbers for Play Console crash deobfuscation
-keepattributes SourceFile,LineNumberTable,Signature,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile

# Keep all WebView @JavascriptInterface bridges and methods
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keepattributes JavascriptInterface

# Keep Room database, entities, and DAOs
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-dontwarn androidx.room.paging.**

# Keep Android entrypoints referenced by Manifest / WorkManager / AlarmManager
-keep class com.example.AhleBaitApplication { *; }
-keep class com.example.MainActivity { *; }
-keep class com.example.notifications.MasjidFirebaseMessagingService { *; }
-keep class com.example.adhan.AdhanPlaybackService { *; }
-keep class com.example.adhan.AdhanAlarmReceiver { *; }
-keep class com.example.adhan.AdhanBootReceiver { *; }
-keep class com.example.adhan.PrayerSyncWorker { *; }

# Strip verbose and debug logs in release builds
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
}
