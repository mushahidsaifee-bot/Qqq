package com.example.adhan.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.notifications.data.PushNotificationDao
import com.example.notifications.data.PushNotificationEntity

@Database(
  entities =
    [
      PrayerEntity::class,
      LeadershipEntity::class,
      SiteSettingsEntity::class,
      PushNotificationEntity::class,
    ],
  version = 3,
  exportSchema = false,
)
abstract class MasjidLocalDatabase : RoomDatabase() {
  abstract fun prayerDao(): PrayerDao

  abstract fun leadershipDao(): LeadershipDao

  abstract fun siteSettingsDao(): SiteSettingsDao

  abstract fun pushNotificationDao(): PushNotificationDao

  companion object {
    @Volatile private var instance: MasjidLocalDatabase? = null

    fun getInstance(context: Context): MasjidLocalDatabase {
      return instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                MasjidLocalDatabase::class.java,
                "masjid_adhan_db",
              )
              .fallbackToDestructiveMigration(dropAllTables = true)
              .build()
              .also { instance = it }
        }
    }
  }
}
