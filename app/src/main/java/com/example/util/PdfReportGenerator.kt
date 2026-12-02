package com.example.util

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.local.CustomerWithBalance
import com.example.data.local.LedgerCurrency
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import java.io.File
import java.io.FileOutputStream

object PdfReportGenerator {

  fun generateCustomerStatementPdf(
    context: Context,
    shopName: String,
    customerWithBalance: CustomerWithBalance,
    transactions: List<TransactionEntity>,
  ): File {
    val lines = buildList {
      add("كشف حساب الزبون: ${customerWithBalance.customer.name}")
      if (customerWithBalance.customer.phone.isNotBlank()) {
        add("رقم الهاتف: ${customerWithBalance.customer.phone}")
      }
      add(
        "الرصيد المتبقي (دينار عراقي): ${NumberFormatter.formatAmount(customerWithBalance.balanceIqd, LedgerCurrency.IQD)}"
      )
      if (customerWithBalance.totalDebtUsd > 0.0 || customerWithBalance.balanceUsd != 0.0) {
        add(
          "الرصيد المتبقي (دولار): ${NumberFormatter.formatAmount(customerWithBalance.balanceUsd, LedgerCurrency.USD)}"
        )
      }
      add("----------------------------------------")
      add("سجل العمليات:")
      if (transactions.isEmpty()) {
        add("لا توجد عمليات مسجلة.")
      } else {
        transactions.forEach { tx ->
          val type = TransactionType.fromName(tx.type).labelAr
          val curr = LedgerCurrency.fromCode(tx.currency)
          val amt = NumberFormatter.formatAmount(tx.amount, curr)
          val dt = NumberFormatter.formatDate(tx.timestamp)
          val note = if (tx.note.isNotBlank()) " — ${tx.note}" else ""
          add("• $dt | $type | $amt$note")
        }
      }
    }
    return renderLinesToPdf(
      context = context,
      fileName = "statement_${customerWithBalance.customer.id}_${System.currentTimeMillis()}.pdf",
      title = "$shopName — كشف حساب",
      lines = lines,
    )
  }

  fun generateMonthlySummaryPdf(
    context: Context,
    shopName: String,
    monthLabel: String,
    customers: List<CustomerWithBalance>,
    monthTransactions: List<TransactionEntity>,
  ): File {
    val debtIqd =
      monthTransactions
        .filter { it.type == TransactionType.DEBT.name && it.currency == LedgerCurrency.IQD.code }
        .sumOf { it.amount }
    val paidIqd =
      monthTransactions
        .filter { it.type == TransactionType.PAYMENT.name && it.currency == LedgerCurrency.IQD.code }
        .sumOf { it.amount }
    val debtUsd =
      monthTransactions
        .filter { it.type == TransactionType.DEBT.name && it.currency == LedgerCurrency.USD.code }
        .sumOf { it.amount }
    val paidUsd =
      monthTransactions
        .filter { it.type == TransactionType.PAYMENT.name && it.currency == LedgerCurrency.USD.code }
        .sumOf { it.amount }

    val lines = buildList {
      add("التقرير الشهري: $monthLabel")
      add("إجمالي الديون المسجلة (د.ع): ${NumberFormatter.formatAmount(debtIqd, LedgerCurrency.IQD)}")
      add("إجمالي التحصيل (د.ع): ${NumberFormatter.formatAmount(paidIqd, LedgerCurrency.IQD)}")
      if (debtUsd > 0.0 || paidUsd > 0.0) {
        add("إجمالي الديون (دولار): ${NumberFormatter.formatAmount(debtUsd, LedgerCurrency.USD)}")
        add("إجمالي التحصيل (دولار): ${NumberFormatter.formatAmount(paidUsd, LedgerCurrency.USD)}")
      }
      add("----------------------------------------")
      add("قائمة المدينين الحاليين:")
      val debtors = customers.filter { it.hasOutstandingDebt }.sortedByDescending { it.balanceIqd }
      if (debtors.isEmpty()) {
        add("لا يوجد مدينون حالياً.")
      } else {
        debtors.forEach { d ->
          val balIqd = NumberFormatter.formatAmount(d.balanceIqd, LedgerCurrency.IQD)
          val usdPart =
            if (d.balanceUsd > 0.0)
              " | ${NumberFormatter.formatAmount(d.balanceUsd, LedgerCurrency.USD)}"
            else ""
          add("• ${d.customer.name}: $balIqd$usdPart")
        }
      }
    }
    return renderLinesToPdf(
      context = context,
      fileName = "monthly_report_${System.currentTimeMillis()}.pdf",
      title = "$shopName — التقرير الشهري للديون",
      lines = lines,
    )
  }

  private fun renderLinesToPdf(
    context: Context,
    fileName: String,
    title: String,
    lines: List<String>,
  ): File {
    val reportsDir = File(context.cacheDir, "reports").apply { mkdirs() }
    val outFile = File(reportsDir, fileName)

    val pageWidth = 595
    val pageHeight = 842
    val margin = 40
    val contentWidth = pageWidth - margin * 2

    val cairoTypeface = runCatching { ResourcesCompat.getFont(context, R.font.cairo) }.getOrNull()
    val tajawalTypeface = runCatching { ResourcesCompat.getFont(context, R.font.tajawal) }.getOrNull()

    val titlePaint =
      TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0F766E")
        textSize = 18f
        typeface = cairoTypeface
      }
    val bodyPaint =
      TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1E293B")
        textSize = 12f
        typeface = tajawalTypeface
      }

    val pdf = PdfDocument()
    var pageNumber = 1
    var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
    var canvas = page.canvas
    var currentY = margin.toFloat()

    // Draw header
    val titleLayout =
      StaticLayout.Builder.obtain(title, 0, title.length, titlePaint, contentWidth)
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setTextDirection(TextDirectionHeuristics.RTL)
        .build()
    canvas.save()
    canvas.translate(margin.toFloat(), currentY)
    titleLayout.draw(canvas)
    canvas.restore()
    currentY += titleLayout.height + 16f

    for (line in lines) {
      val layout =
        StaticLayout.Builder.obtain(line, 0, line.length, bodyPaint, contentWidth)
          .setAlignment(Layout.Alignment.ALIGN_NORMAL)
          .setTextDirection(TextDirectionHeuristics.RTL)
          .build()
      if (currentY + layout.height > pageHeight - margin) {
        pdf.finishPage(page)
        pageNumber++
        page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        canvas = page.canvas
        currentY = margin.toFloat()
      }
      canvas.save()
      canvas.translate(margin.toFloat(), currentY)
      layout.draw(canvas)
      canvas.restore()
      currentY += layout.height + 8f
    }

    pdf.finishPage(page)
    FileOutputStream(outFile).use { pdf.writeTo(it) }
    pdf.close()
    return outFile
  }
}
