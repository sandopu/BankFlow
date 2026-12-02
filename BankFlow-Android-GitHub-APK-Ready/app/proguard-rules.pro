# Keep Room database generated implementations and entities
-keep class com.bankflow.app.data.entity.** { *; }
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**
