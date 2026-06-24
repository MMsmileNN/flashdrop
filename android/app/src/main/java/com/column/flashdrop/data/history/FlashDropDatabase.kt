package com.column.flashdrop.data.history

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [TransferHistoryEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class FlashDropDatabase : RoomDatabase() {
    abstract fun transferHistoryDao(): TransferHistoryDao

    companion object {
        @Volatile
        private var instance: FlashDropDatabase? = null

        fun getInstance(context: Context): FlashDropDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    FlashDropDatabase::class.java,
                    "flashdrop.db",
                ).build().also { instance = it }
            }
        }
    }
}
