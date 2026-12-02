package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

enum class LedgerCurrency(val code: String, val symbolAr: String, val labelAr: String) {
  IQD(code = "IQD", symbolAr = "د.ع", labelAr = "دينار عراقي"),
  USD(code = "USD", symbolAr = "$", labelAr = "دولار أمريكي");

  companion object {
    fun fromCode(code: String?): LedgerCurrency =
      entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: IQD
  }
}

enum class TransactionType(val labelAr: String) {
  DEBT("دين"),
  PAYMENT("تسديد");

  companion object {
    fun fromName(name: String?): TransactionType =
      entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: DEBT
  }
}

@Entity(tableName = "customers")
data class CustomerEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val phone: String,
  val notes: String = "",
  val preferredCurrency: String = LedgerCurrency.IQD.code,
  val lastReminderAt: Long? = null,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "transactions",
  foreignKeys =
    [
      ForeignKey(
        entity = CustomerEntity::class,
        parentColumns = ["id"],
        childColumns = ["customerId"],
        onDelete = ForeignKey.CASCADE,
      )
    ],
  indices = [Index("customerId"), Index("timestamp")],
)
data class TransactionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val customerId: Long,
  val type: String = TransactionType.DEBT.name,
  val amount: Double,
  val currency: String = LedgerCurrency.IQD.code,
  val note: String = "",
  val timestamp: Long = System.currentTimeMillis(),
)

data class CustomerWithTransactions(
  @Embedded val customer: CustomerEntity,
  @Relation(parentColumn = "id", entityColumn = "customerId")
  val transactions: List<TransactionEntity>,
)

data class CustomerWithBalance(
  val customer: CustomerEntity,
  val totalDebtIqd: Double,
  val totalPaidIqd: Double,
  val totalDebtUsd: Double,
  val totalPaidUsd: Double,
  val lastTransactionAt: Long?,
  val transactionCount: Int,
) {
  val balanceIqd: Double
    get() = totalDebtIqd - totalPaidIqd

  val balanceUsd: Double
    get() = totalDebtUsd - totalPaidUsd

  val hasOutstandingDebt: Boolean
    get() = balanceIqd > 0.0 || balanceUsd > 0.0

  fun primaryBalance(): Pair<Double, LedgerCurrency> {
    return when {
      balanceIqd > 0.0 -> balanceIqd to LedgerCurrency.IQD
      balanceUsd > 0.0 -> balanceUsd to LedgerCurrency.USD
      customer.preferredCurrency == LedgerCurrency.USD.code -> balanceUsd to LedgerCurrency.USD
      else -> balanceIqd to LedgerCurrency.IQD
    }
  }

  fun isOverdue(overdueDaysThreshold: Int, nowMillis: Long = System.currentTimeMillis()): Boolean {
    if (!hasOutstandingDebt) return false
    val referenceTime = lastTransactionAt ?: customer.createdAt
    val diffDays = (nowMillis - referenceTime) / (1000L * 60L * 60L * 24L)
    return diffDays >= overdueDaysThreshold
  }

  fun daysSinceLastActivity(nowMillis: Long = System.currentTimeMillis()): Int {
    val referenceTime = lastTransactionAt ?: customer.createdAt
    return ((nowMillis - referenceTime) / (1000L * 60L * 60L * 24L)).toInt().coerceAtLeast(0)
  }
}
