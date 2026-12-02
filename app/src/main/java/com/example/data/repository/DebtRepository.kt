package com.example.data.repository

import com.example.data.local.CustomerEntity
import com.example.data.local.CustomerWithBalance
import com.example.data.local.DebtDao
import com.example.data.local.LedgerCurrency
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

class DebtRepository(private val dao: DebtDao) {

  val customersWithBalances: Flow<List<CustomerWithBalance>> =
    dao.observeCustomersWithTransactions().map { relations ->
      relations.map { rel -> computeCustomerBalance(rel.customer, rel.transactions) }
    }

  val allTransactions: Flow<List<TransactionEntity>> = dao.observeAllTransactions()

  fun observeCustomerDetail(customerId: Long): Flow<CustomerWithBalance?> {
    return combine(
      dao.observeCustomerById(customerId),
      dao.observeTransactionsForCustomer(customerId),
    ) { customer, transactions ->
      customer?.let { computeCustomerBalance(it, transactions) }
    }
  }

  fun observeCustomerTransactions(customerId: Long): Flow<List<TransactionEntity>> =
    dao.observeTransactionsForCustomer(customerId)

  suspend fun addCustomer(
    name: String,
    phone: String,
    notes: String,
    preferredCurrency: LedgerCurrency,
  ): Long {
    val cleanPhone = normalizeInternationalPhone(phone)
    return dao.insertCustomer(
      CustomerEntity(
        name = name.trim(),
        phone = cleanPhone,
        notes = notes.trim(),
        preferredCurrency = preferredCurrency.code,
      )
    )
  }

  suspend fun updateCustomer(customer: CustomerEntity) {
    dao.updateCustomer(
      customer.copy(
        name = customer.name.trim(),
        phone = normalizeInternationalPhone(customer.phone),
        notes = customer.notes.trim(),
      )
    )
  }

  suspend fun deleteCustomer(customerId: Long) {
    dao.deleteCustomerById(customerId)
  }

  suspend fun addTransaction(
    customerId: Long,
    type: TransactionType,
    amount: Double,
    currency: LedgerCurrency,
    note: String,
    timestamp: Long = System.currentTimeMillis(),
  ): Long {
    return dao.insertTransaction(
      TransactionEntity(
        customerId = customerId,
        type = type.name,
        amount = amount,
        currency = currency.code,
        note = note.trim(),
        timestamp = timestamp,
      )
    )
  }

  suspend fun deleteTransaction(transactionId: Long) {
    dao.deleteTransactionById(transactionId)
  }

  suspend fun markReminderSent(customerId: Long, timestamp: Long = System.currentTimeMillis()) {
    dao.updateLastReminderAt(customerId, timestamp)
  }

  suspend fun exportBackupJson(): String {
    val customers = dao.getAllCustomersOnce()
    val transactions = dao.getAllTransactionsOnce()

    val root = JSONObject()
    root.put("version", 1)
    root.put("exportedAt", System.currentTimeMillis())

    val customersArr = JSONArray()
    customers.forEach { c ->
      customersArr.put(
        JSONObject().apply {
          put("id", c.id)
          put("name", c.name)
          put("phone", c.phone)
          put("notes", c.notes)
          put("preferredCurrency", c.preferredCurrency)
          if (c.lastReminderAt != null) put("lastReminderAt", c.lastReminderAt)
          put("createdAt", c.createdAt)
        }
      )
    }
    root.put("customers", customersArr)

    val txArr = JSONArray()
    transactions.forEach { t ->
      txArr.put(
        JSONObject().apply {
          put("id", t.id)
          put("customerId", t.customerId)
          put("type", t.type)
          put("amount", t.amount)
          put("currency", t.currency)
          put("note", t.note)
          put("timestamp", t.timestamp)
        }
      )
    }
    root.put("transactions", txArr)
    return root.toString(2)
  }

  suspend fun importBackupJson(jsonString: String): Result<Pair<Int, Int>> {
    return try {
      val root = JSONObject(jsonString)
      val customersArr = root.getJSONArray("customers")
      val txArr = root.getJSONArray("transactions")

      val customers =
        (0 until customersArr.length()).map { idx ->
          val obj = customersArr.getJSONObject(idx)
          CustomerEntity(
            id = obj.getLong("id"),
            name = obj.getString("name"),
            phone = obj.optString("phone", ""),
            notes = obj.optString("notes", ""),
            preferredCurrency = obj.optString("preferredCurrency", LedgerCurrency.IQD.code),
            lastReminderAt = if (obj.has("lastReminderAt")) obj.getLong("lastReminderAt") else null,
            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
          )
        }

      val transactions =
        (0 until txArr.length()).map { idx ->
          val obj = txArr.getJSONObject(idx)
          TransactionEntity(
            id = obj.getLong("id"),
            customerId = obj.getLong("customerId"),
            type = obj.optString("type", TransactionType.DEBT.name),
            amount = obj.getDouble("amount"),
            currency = obj.optString("currency", LedgerCurrency.IQD.code),
            note = obj.optString("note", ""),
            timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
          )
        }

      dao.replaceAllData(customers, transactions)
      Result.success(customers.size to transactions.size)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  private fun computeCustomerBalance(
    customer: CustomerEntity,
    transactions: List<TransactionEntity>,
  ): CustomerWithBalance {
    var debtIqd = 0.0
    var paidIqd = 0.0
    var debtUsd = 0.0
    var paidUsd = 0.0
    var latestTs: Long? = null

    for (tx in transactions) {
      if (latestTs == null || tx.timestamp > latestTs) {
        latestTs = tx.timestamp
      }
      val isDebt = tx.type == TransactionType.DEBT.name
      if (tx.currency == LedgerCurrency.USD.code) {
        if (isDebt) debtUsd += tx.amount else paidUsd += tx.amount
      } else {
        if (isDebt) debtIqd += tx.amount else paidIqd += tx.amount
      }
    }

    return CustomerWithBalance(
      customer = customer,
      totalDebtIqd = debtIqd,
      totalPaidIqd = paidIqd,
      totalDebtUsd = debtUsd,
      totalPaidUsd = paidUsd,
      lastTransactionAt = latestTs,
      transactionCount = transactions.size,
    )
  }

  companion object {
    fun normalizeInternationalPhone(raw: String): String {
      val trimmed = raw.trim().replace(" ", "").replace("-", "")
      if (trimmed.isEmpty()) return ""
      return when {
        trimmed.startsWith("+") -> trimmed
        trimmed.startsWith("00") -> "+" + trimmed.drop(2)
        trimmed.startsWith("07") && trimmed.length == 11 -> "+964" + trimmed.drop(1)
        trimmed.startsWith("7") && trimmed.length == 10 -> "+964$trimmed"
        else -> trimmed
      }
    }
  }
}
