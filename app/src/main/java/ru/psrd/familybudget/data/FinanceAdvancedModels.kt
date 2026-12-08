package ru.psrd.familybudget.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "budget_limits")
data class BudgetLimit(
    @PrimaryKey val id: String,
    val name: String,
    val categoryId: String?,
    val amountMinor: Long,
    val period: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "recurring_rules")
data class RecurringRule(
    @PrimaryKey val id: String,
    val title: String,
    val amountMinor: Long,
    val kind: String,
    val interval: String,
    val intervalCount: Int,
    val nextRunAt: Long,
    val categoryId: String? = null,
    val accountId: String? = null,
    val note: String = "",
    val active: Boolean = true,
    val updatedAt: Long = System.currentTimeMillis()
)
