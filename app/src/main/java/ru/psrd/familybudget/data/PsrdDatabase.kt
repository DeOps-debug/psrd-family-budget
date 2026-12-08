package ru.psrd.familybudget.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [FinanceEntry::class], version = 1, exportSchema = false)
abstract class PsrdDatabase : RoomDatabase() {
    abstract fun financeEntryDao(): FinanceEntryDao

    companion object {
        @Volatile private var INSTANCE: PsrdDatabase? = null

        fun get(context: Context): PsrdDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PsrdDatabase::class.java,
                    "psrd-local.db"
                ).build().also { INSTANCE = it }
            }
    }
}
