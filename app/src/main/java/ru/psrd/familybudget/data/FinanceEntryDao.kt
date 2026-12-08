package ru.psrd.familybudget.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FinanceEntryDao {
    @Query("SELECT * FROM finance_entries WHERE deleted = 0 ORDER BY occurredAt DESC")
    fun observeAll(): Flow<List<FinanceEntry>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: FinanceEntry)

    @Query("SELECT * FROM finance_entries")
    suspend fun allForBackup(): List<FinanceEntry>

    @Query("DELETE FROM finance_entries")
    suspend fun clearForRestore()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<FinanceEntry>)

    @Query("SELECT COALESCE(SUM(CASE WHEN kind = 'INCOME' THEN amountMinor ELSE -amountMinor END), 0) FROM finance_entries WHERE deleted = 0")
    fun observeBalance(): Flow<Long>

    @Query("UPDATE finance_entries SET deleted = 1, updatedAt = :updatedAt WHERE id = :id")
    suspend fun softDelete(id: String, updatedAt: Long)

    @Query("SELECT COALESCE(SUM(CASE WHEN kind = 'INCOME' THEN amountMinor ELSE -amountMinor END), 0) FROM finance_entries WHERE deleted = 0 AND occurredAt >= :from AND occurredAt < :until")
    fun balanceForPeriod(from: Long, until: Long): Flow<Long>
}
