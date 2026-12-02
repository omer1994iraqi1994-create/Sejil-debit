package com.example.util

import android.content.Context
import com.example.data.local.CustomerWithBalance
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import java.io.File

object CsvExporter {

  fun exportTransactionsCsv(
    context: Context,
    customers: List<CustomerWithBalance>,
    transactions: List<TransactionEntity>,
  ): File {
    val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
    val file = File(reportsDir, "debt_report_${System.currentTimeMillis()}.csv")
    val customerNames = customers.associate { it.customer.id to it.customer.name }

    val sb = StringBuilder()
    // UTF-8 BOM so Microsoft Excel renders Arabic columns cleanly
    sb.append('\uFEFF')
    sb.appendLine("التاريخ,الزبون,نوع العملية,المبلغ,العملة,الملاحظة")
    transactions.forEach { tx ->
      val date = NumberFormatter.formatDate(tx.timestamp)
      val name = escapeCsv(customerNames[tx.customerId] ?: "غير معروف")
      val type = TransactionType.fromName(tx.type).labelAr
      val amount = tx.amount.toString()
      val currency = tx.currency
      val note = escapeCsv(tx.note)
      sb.appendLine("$date,$name,$type,$amount,$currency,$note")
    }
    file.writeText(sb.toString(), Charsets.UTF_8)
    return file
  }

  private fun escapeCsv(value: String): String {
    val sanitized = value.replace("\"", "\"\"")
    return "\"$sanitized\""
  }
}
