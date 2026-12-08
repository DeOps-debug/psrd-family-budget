package ru.psrd.familybudget.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.ColumnInfo

@Entity(tableName = "finance_entries")
data class FinanceEntry(
    @PrimaryKey val id: String,
    val title: String,
    val amountMinor: Long,
    val kind: String,
    val occurredAt: Long,
    val updatedAt: Long,
    val deleted: Boolean = false,
    val categoryId: String? = null,
    val accountId: String? = null,
    @ColumnInfo(defaultValue = "''") val note: String = ""
)
