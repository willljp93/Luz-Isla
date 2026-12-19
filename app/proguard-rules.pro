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

# Preserve kotlinx.serialization metadata for JSON config, sync DTOs, version catalog & navigation routes
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.SerializationKt
-keep,includedescriptorclasses class com.example.domain.model.**$$serializer { *; }
-keep,includedescriptorclasses class com.example.domain.version.**$$serializer { *; }
-keep,includedescriptorclasses class com.example.sync.**$$serializer { *; }
-keep,includedescriptorclasses class com.example.transfer.**$$serializer { *; }
-if @kotlinx.serialization.Serializable class com.example.**
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class com.example.**
-keepclasseswithmembers class <1>$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}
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

# Preserve enum constant names persisted or parsed via valueOf()/.name (Room, DataStore, JSON, Intent extras)
-keep enum com.example.domain.model.ScheduleType { *; }
-keep enum com.example.domain.model.RelationType { *; }
-keep enum com.example.domain.model.IntervalKind { *; }
-keep enum com.example.domain.model.ThemeMode { *; }
-keep enum com.example.domain.model.HomeViewMode { *; }
-keep enum com.example.domain.model.WidgetTheme { *; }
-keep enum com.example.domain.model.WidgetBackdrop { *; }
-keep enum com.example.domain.model.WidgetCardStyle { *; }
-keep enum com.example.domain.model.BottomBarBehavior { *; }
-keep enum com.example.domain.engine.CalendarWeekStart { *; }
-keep enum com.example.data.local.RecordOrigin { *; }
-keep enum com.example.widget.WidgetKind { *; }

# Preserve Room database, generated implementations, entities & DAOs
-keep class com.example.data.local.AppDatabase { *; }
-keep class com.example.data.local.*_Impl { *; }
-keep @androidx.room.Entity class com.example.data.local.** { *; }
-keep @androidx.room.Dao interface com.example.data.local.** { *; }

# Preserve WorkManager CoroutineWorkers instantiated by reflection
-keep class com.example.widget.WidgetRefreshWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class com.example.sync.AppUpdateWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class com.example.sync.SolarSyncWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class com.example.sync.ForecastSyncWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class com.example.sync.SyncRetryWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class com.example.notifications.NotificationMaintenanceWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Preserve manifest-declared widget providers & broadcast receivers (also compared by ::class.java.name)
-keep class com.example.widget.PrimaryFavoriteWidgetProvider { *; }
-keep class com.example.widget.ConfigurableCircuitWidgetProvider { *; }
-keep class com.example.widget.FavoritesSummaryWidgetProvider { *; }
-keep class com.example.notifications.ScheduleNotificationReceiver { *; }
-keep class com.example.notifications.BootAndTimeChangeReceiver { *; }

