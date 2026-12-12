# Keep Navigation Compose @Serializable routes
-keep class com.sudutcorp.sudutbulat.navigation.** { *; }

# Keep data models and local serialization classes
-keep class com.sudutcorp.sudutbulat.data.model.** { *; }
-keep class com.sudutcorp.sudutbulat.data.local.** { *; }

# Keep RoomDatabase generated *_Impl classes (used internally by WorkManager) and Initializers/Workers
-keep class * extends androidx.room.RoomDatabase {
    public <init>();
}
-keep class androidx.work.impl.WorkDatabase_Impl { *; }
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class * implements androidx.startup.Initializer {
    public <init>();
}

# Keep MapLibre JNI / runtime reflection hooks safely
-keep class org.maplibre.android.** { *; }
-dontwarn org.maplibre.android.**

# Keep Cloudinary SDK reflection hooks safely
-keep class com.cloudinary.** { *; }
-dontwarn com.cloudinary.**
