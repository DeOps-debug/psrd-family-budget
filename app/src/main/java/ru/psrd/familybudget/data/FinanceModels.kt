package ru.psrd.familybudget.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class FinanceCategory(
    @PrimaryKey val id: String,
    val name: String,
    val kind: String,
    val color: Long = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "accounts")
data class FinanceAccount(
    @PrimaryKey val id: String,
    val name: String,
    val openingBalanceMinor: Long = 0,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "debts")
data class FinanceDebt(
    @PrimaryKey val id: String,
    val name: String,
    val creditor: String,
    val initialAmountMinor: Long,
    val remainingAmountMinor: Long,
    val paymentDay: Int? = null,
    val note: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "goals")
data class FinanceGoal(
    @PrimaryKey val id: String,
    val name: String,
    val targetAmountMinor: Long,
    val savedAmountMinor: Long = 0,
    val targetDate: Long? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "planned_payments")
data class PlannedPayment(
    @PrimaryKey val id: String,
    val title: String,
    val amountMinor: Long,
    val kind: String,
    val dueAt: Long,
    val note: String = "",
    val paid: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)
