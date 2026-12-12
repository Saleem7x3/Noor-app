# Noor Prayer R8 / ProGuard Rules (com.creationers.noorprayer)

# Preserve source file & line numbers for readable stack traces in release crash reports
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# ==============================================================================
# 1. Android Entry Points, BroadcastReceivers & Dynamic Launcher Activity Aliases
# ==============================================================================
-keep public class com.creationers.noorprayer.MainActivity { *; }
-keep public class com.creationers.noorprayer.notification.PrayerAlarmReceiver { *; }
-keep public class com.creationers.noorprayer.notification.ExactPrayerAlarmScheduler { *; }
-keep public class com.creationers.noorprayer.notification.PrayerNotificationHelper { *; }
-keep public class com.creationers.noorprayer.domain.LauncherIconManager { *; }

# ==============================================================================
# 2. Room Database, Entities, DAOs & KSP-Generated Implementations
# ==============================================================================
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**
-keep @androidx.room.Entity class com.creationers.noorprayer.data.** { *; }
-keep @androidx.room.Dao interface com.creationers.noorprayer.data.** { *; }
-keep class com.creationers.noorprayer.data.*_Impl { *; }
-keep class com.creationers.noorprayer.data.AppDatabase* { *; }

# ==============================================================================
# 3. Jetpack DataStore Preferences
# ==============================================================================
-keep class androidx.datastore.preferences.** { *; }
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}

# ==============================================================================
# 4. Persisted Enums & Domain Models (Keep Enum Names for DataStore / Intent Extras)
# ==============================================================================
-keepclassmembers enum com.creationers.noorprayer.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-keep enum com.creationers.noorprayer.domain.** { *; }
-keep enum com.creationers.noorprayer.ui.theme.** { *; }
-keep enum com.creationers.noorprayer.notification.** { *; }
-keep class com.creationers.noorprayer.data.AlarmLoopRuntimeState { *; }
-keep class com.creationers.noorprayer.data.PrayerItemUiModel { *; }

# ==============================================================================
# 5. Kotlin Metadata, Coroutines & Play Services Location
# ==============================================================================
-keep class kotlin.Metadata { *; }
-dontwarn kotlinx.coroutines.debug.**
-dontwarn com.google.android.gms.**
