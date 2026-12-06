package com.zulfiqaresports.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        Player::class, Tournament::class, Slot::class, MatchResult::class,
        Contribution::class, Prize::class, ActivityLog::class, SyncItem::class, Setting::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ZfqDatabase : RoomDatabase() {
    abstract fun players(): PlayerDao
    abstract fun tournaments(): TournamentDao
    abstract fun slots(): SlotDao
    abstract fun results(): ResultDao
    abstract fun accounting(): AccountingDao
    abstract fun logs(): LogDao
    abstract fun sync(): SyncDao
    abstract fun settings(): SettingDao

    companion object {
        @Volatile private var instance: ZfqDatabase? = null
        fun get(context: Context): ZfqDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, ZfqDatabase::class.java, "zfq_main.db")
                .fallbackToDestructiveMigration()
                .build()
                .also { instance = it }
        }
    }
}
