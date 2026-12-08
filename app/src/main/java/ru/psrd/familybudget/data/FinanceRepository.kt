package ru.psrd.familybudget.data

class FinanceRepository(private val dao: FinanceEntryDao) {
    val entries = dao.observeAll()
    val balance = dao.observeBalance()

    suspend fun add(title: String, amountMinor: Long, kind: String) {
        require(title.isNotBlank())
        require(amountMinor > 0)
        require(kind == "INCOME" || kind == "EXPENSE")
        val now = System.currentTimeMillis()
        dao.upsert(
            FinanceEntry(
                id = java.util.UUID.randomUUID().toString(),
                title = title.trim(),
                amountMinor = amountMinor,
                kind = kind,
                occurredAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun delete(id: String) = dao.softDelete(id, System.currentTimeMillis())
}
