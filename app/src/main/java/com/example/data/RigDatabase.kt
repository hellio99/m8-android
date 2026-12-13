package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        FmPatchEntity::class,
        M8ProjectEntity::class,
        SmkPresetEntity::class,
        RigRoutingEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class RigDatabase : RoomDatabase() {
    abstract fun rigDao(): RigDao

    companion object {
        @Volatile
        private var INSTANCE: RigDatabase? = null

        fun getInstance(context: Context): RigDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    RigDatabase::class.java,
                    "fm8_rig_console.db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
