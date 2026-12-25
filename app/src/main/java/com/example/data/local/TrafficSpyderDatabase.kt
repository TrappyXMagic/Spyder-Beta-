package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        TrafficLogEntity::class,
        DomainAggregateEntity::class,
        IpAggregateEntity::class,
        VirusTotalCacheEntity::class,
        HourlyTrafficBucketEntity::class,
        FirewallRuleEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class TrafficSpyderDatabase : RoomDatabase() {
    abstract fun trafficDao(): TrafficDao
    abstract fun virusTotalCacheDao(): VirusTotalCacheDao
    abstract fun firewallRuleDao(): FirewallRuleDao

    companion object {
        @Volatile
        private var INSTANCE: TrafficSpyderDatabase? = null

        fun getInstance(context: Context): TrafficSpyderDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    TrafficSpyderDatabase::class.java,
                    "trafficspyder.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
