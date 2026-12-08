package ru.psrd.familybudget.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [FinanceEntry::class, FinanceCategory::class, FinanceAccount::class, FinanceDebt::class, FinanceGoal::class, PlannedPayment::class, BudgetLimit::class, RecurringRule::class],
    version = 4,
    exportSchema = false
)
abstract class PsrdDatabase : RoomDatabase() {
    abstract fun financeEntryDao(): FinanceEntryDao
    abstract fun referenceDao(): FinanceReferenceDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE finance_entries ADD COLUMN categoryId TEXT")
                db.execSQL("ALTER TABLE finance_entries ADD COLUMN accountId TEXT")
                db.execSQL("ALTER TABLE finance_entries ADD COLUMN note TEXT NOT NULL DEFAULT ''")
                db.execSQL("CREATE TABLE IF NOT EXISTS categories (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, kind TEXT NOT NULL, color INTEGER NOT NULL, createdAt INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS accounts (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, openingBalanceMinor INTEGER NOT NULL, createdAt INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS debts (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, creditor TEXT NOT NULL, initialAmountMinor INTEGER NOT NULL, remainingAmountMinor INTEGER NOT NULL, paymentDay INTEGER, note TEXT NOT NULL, updatedAt INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS goals (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, targetAmountMinor INTEGER NOT NULL, savedAmountMinor INTEGER NOT NULL, targetDate INTEGER, updatedAt INTEGER NOT NULL)")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS planned_payments (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, amountMinor INTEGER NOT NULL, kind TEXT NOT NULL, dueAt INTEGER NOT NULL, note TEXT NOT NULL, paid INTEGER NOT NULL, updatedAt INTEGER NOT NULL)")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS budget_limits (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, categoryId TEXT, amountMinor INTEGER NOT NULL, period TEXT NOT NULL, createdAt INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS recurring_rules (id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, amountMinor INTEGER NOT NULL, kind TEXT NOT NULL, interval TEXT NOT NULL, intervalCount INTEGER NOT NULL, nextRunAt INTEGER NOT NULL, categoryId TEXT, accountId TEXT, note TEXT NOT NULL, active INTEGER NOT NULL, updatedAt INTEGER NOT NULL)")
            }
        }

        @Volatile private var INSTANCE: PsrdDatabase? = null

        fun get(context: Context): PsrdDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PsrdDatabase::class.java,
                    "psrd-local.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build().also { INSTANCE = it }
            }
    }
}
