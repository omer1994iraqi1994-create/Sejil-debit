package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.local.AppPreferences
import com.example.data.local.CustomerWithBalance
import com.example.data.local.LedgerCurrency
import com.example.data.local.ReminderTemplateType
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import java.io.File
import java.net.URLEncoder

object WhatsAppHelper {

  fun buildReminderMessage(
    customerWithBalance: CustomerWithBalance,
    templateType: ReminderTemplateType,
    prefs: AppPreferences,
  ): String {
    val (amount, currency) = customerWithBalance.primaryBalance()
    val formattedAmount = NumberFormatter.formatAmountNumberOnly(amount, currency)
    val dateStr =
      customerWithBalance.lastTransactionAt?.let { NumberFormatter.formatDate(it) }
        ?: NumberFormatter.formatDate(customerWithBalance.customer.createdAt)

    return prefs
      .templateFor(templateType)
      .replace("{اسم_الزبون}", customerWithBalance.customer.name)
      .replace("{المبلغ}", formattedAmount)
      .replace("{العملة}", currency.symbolAr)
      .replace("{التاريخ}", dateStr)
      .replace("{اسم_المحل}", prefs.shopName)
  }

  fun buildDetailedStatementText(
    customerWithBalance: CustomerWithBalance,
    transactions: List<TransactionEntity>,
    shopName: String,
  ): String {
    val sb = StringBuilder()
    sb.appendLine("📄 كشف حساب - $shopName")
    sb.appendLine("الزبون: ${customerWithBalance.customer.name}")
    if (customerWithBalance.customer.phone.isNotBlank()) {
      sb.appendLine("الهاتف: ${customerWithBalance.customer.phone}")
    }
    sb.appendLine("-------------------------")
    if (customerWithBalance.balanceIqd != 0.0 || customerWithBalance.totalDebtIqd > 0.0) {
      sb.appendLine(
        "الرصيد المتبقي (دينار): ${NumberFormatter.formatAmount(customerWithBalance.balanceIqd, LedgerCurrency.IQD)}"
      )
    }
    if (customerWithBalance.balanceUsd != 0.0 || customerWithBalance.totalDebtUsd > 0.0) {
      sb.appendLine(
        "الرصيد المتبقي (دولار): ${NumberFormatter.formatAmount(customerWithBalance.balanceUsd, LedgerCurrency.USD)}"
      )
    }
    sb.appendLine("-------------------------")
    sb.appendLine("تفاصيل العمليات:")
    if (transactions.isEmpty()) {
      sb.appendLine("لا توجد عمليات مسجلة.")
    } else {
      transactions.take(30).forEach { tx ->
        val type = TransactionType.fromName(tx.type).labelAr
        val curr = LedgerCurrency.fromCode(tx.currency)
        val amt = NumberFormatter.formatAmount(tx.amount, curr)
        val dt = NumberFormatter.formatDate(tx.timestamp)
        val noteSuffix = if (tx.note.isNotBlank()) " (${tx.note})" else ""
        sb.appendLine("• $dt | $type: $amt$noteSuffix")
      }
    }
    return sb.toString()
  }

  fun openWhatsApp(context: Context, phone: String, message: String): Boolean {
    val digitsOnly = normalizeWaDigits(phone)
    if (digitsOnly.isBlank()) {
      Toast.makeText(context, "يرجى إضافة رقم هاتف صالح للزبون أولاً", Toast.LENGTH_SHORT).show()
      return false
    }
    val encoded = URLEncoder.encode(message, "UTF-8")
    val url = "https://wa.me/$digitsOnly?text=$encoded"
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return try {
      context.startActivity(intent)
      true
    } catch (_: Exception) {
      Toast.makeText(context, "تعذر فتح واتساب على هذا الجهاز", Toast.LENGTH_SHORT).show()
      false
    }
  }

  fun shareText(context: Context, text: String, chooserTitle: String) {
    val intent =
      Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
      }
    context.startActivity(Intent.createChooser(intent, chooserTitle))
  }

  fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
    val uri =
      FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent =
      Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
      }
    context.startActivity(Intent.createChooser(intent, chooserTitle))
  }

  private fun normalizeWaDigits(rawPhone: String): String {
    var digits = NumberFormatter.normalizeDigits(rawPhone).filter { it.isDigit() }
    if (digits.startsWith("00")) digits = digits.drop(2)
    if (digits.startsWith("07") && digits.length == 11) {
      digits = "964" + digits.drop(1)
    }
    return digits
  }
}
