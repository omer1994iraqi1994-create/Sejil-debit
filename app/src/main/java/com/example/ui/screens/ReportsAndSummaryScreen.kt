package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AppPreferences
import com.example.data.local.CustomerWithBalance
import com.example.data.local.LedgerCurrency
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.data.repository.SmartSummaryResult
import com.example.ui.components.AiNoticeBanner
import com.example.ui.components.CustomerBalanceSummaryText
import com.example.ui.components.OverdueBadge
import com.example.ui.theme.DebtRed
import com.example.ui.theme.PaidGreen
import com.example.util.CsvExporter
import com.example.util.NumberFormatter
import com.example.util.PdfReportGenerator
import com.example.util.WhatsAppHelper
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun ReportsAndSummaryScreen(
  customers: List<CustomerWithBalance>,
  transactions: List<TransactionEntity>,
  prefs: AppPreferences,
  smartSummary: SmartSummaryResult?,
  onRefreshSummary: () -> Unit,
  onCustomerClick: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current

  LaunchedEffect(customers.size, transactions.size) {
    onRefreshSummary()
  }

  val monthStart = remember {
    Calendar.getInstance().apply {
      set(Calendar.DAY_OF_MONTH, 1)
      set(Calendar.HOUR_OF_DAY, 0)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 0)
    }.timeInMillis
  }
  val monthLabel = remember {
    SimpleDateFormat("MMMM yyyy", Locale("ar")).format(Date())
  }

  val monthTx = remember(transactions, monthStart) {
    transactions.filter { it.timestamp >= monthStart }
  }
  val monthDebtIqd =
    monthTx
      .filter { it.type == TransactionType.DEBT.name && it.currency == LedgerCurrency.IQD.code }
      .sumOf { it.amount }
  val monthPaidIqd =
    monthTx
      .filter { it.type == TransactionType.PAYMENT.name && it.currency == LedgerCurrency.IQD.code }
      .sumOf { it.amount }
  val monthDebtUsd =
    monthTx
      .filter { it.type == TransactionType.DEBT.name && it.currency == LedgerCurrency.USD.code }
      .sumOf { it.amount }
  val monthPaidUsd =
    monthTx
      .filter { it.type == TransactionType.PAYMENT.name && it.currency == LedgerCurrency.USD.code }
      .sumOf { it.amount }

  val overdueCustomers =
    remember(customers, prefs.overdueDaysThreshold) {
      customers
        .filter { it.isOverdue(prefs.overdueDaysThreshold) }
        .sortedByDescending { it.daysSinceLastActivity() }
    }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Text(
        text = "التقارير والملخص الذكي",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
      )
    }

    // Weekly Smart Summary Card (with explicit Firebase AI notice)
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors =
          CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
          ),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Icon(
                Icons.Filled.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
              )
              Text(
                text = "الملخص الذكي الأسبوعي",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
            }
            IconButton(onClick = onRefreshSummary, modifier = Modifier.testTag("refresh_summary_button")) {
              Icon(Icons.Filled.Refresh, contentDescription = "تحديث الملخص")
            }
          }

          if (smartSummary != null) {
            AiNoticeBanner(noticeText = smartSummary.notice)
            Text(
              text = smartSummary.summaryText,
              style = MaterialTheme.typography.bodyMedium,
            )
          }
        }
      }
    }

    // Monthly Report Card + PDF/CSV Export
    item {
      Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Text(
            text = "التقرير الشهري ($monthLabel)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("الديون المسجلة", style = MaterialTheme.typography.labelMedium)
              Text(
                text = NumberFormatter.formatAmount(monthDebtIqd, LedgerCurrency.IQD),
                style = MaterialTheme.typography.titleMedium,
                color = DebtRed,
                fontWeight = FontWeight.Bold,
              )
              if (monthDebtUsd > 0.0) {
                Text(
                  text = NumberFormatter.formatAmount(monthDebtUsd, LedgerCurrency.USD),
                  style = MaterialTheme.typography.bodySmall,
                  color = DebtRed,
                )
              }
            }
            Column(modifier = Modifier.weight(1f)) {
              Text("التحصيل والتسديد", style = MaterialTheme.typography.labelMedium)
              Text(
                text = NumberFormatter.formatAmount(monthPaidIqd, LedgerCurrency.IQD),
                style = MaterialTheme.typography.titleMedium,
                color = PaidGreen,
                fontWeight = FontWeight.Bold,
              )
              if (monthPaidUsd > 0.0) {
                Text(
                  text = NumberFormatter.formatAmount(monthPaidUsd, LedgerCurrency.USD),
                  style = MaterialTheme.typography.bodySmall,
                  color = PaidGreen,
                )
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Button(
              onClick = {
                val pdf =
                  PdfReportGenerator.generateMonthlySummaryPdf(
                    context = context,
                    shopName = prefs.shopName,
                    monthLabel = monthLabel,
                    customers = customers,
                    monthTransactions = monthTx,
                  )
                WhatsAppHelper.shareFile(context, pdf, "application/pdf", "مشاركة التقرير الشهري PDF")
              },
              modifier = Modifier.weight(1f).height(48.dp).testTag("export_monthly_pdf_button"),
            ) {
              Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("تقرير PDF")
            }

            OutlinedButton(
              onClick = {
                val csv = CsvExporter.exportTransactionsCsv(context, customers, transactions)
                WhatsAppHelper.shareFile(context, csv, "text/csv", "تصدير ملف Excel (CSV)")
              },
              modifier = Modifier.weight(1f).height(48.dp).testTag("export_monthly_csv_button"),
            ) {
              Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("تصدير Excel")
            }
          }
        }
      }
    }

    // Overdue Customers Section
    item {
      Text(
        text = "الزبائن المتأخرين (+${prefs.overdueDaysThreshold} يوم) (${overdueCustomers.size})",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
      )
    }

    if (overdueCustomers.isEmpty()) {
      item {
        Card(
          modifier = Modifier.fillMaxWidth(),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
        ) {
          Text(
            text = "ممتاز! لا يوجد زبائن متأخرون أكثر من ${prefs.overdueDaysThreshold} يوم.",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(16.dp),
          )
        }
      }
    } else {
      items(overdueCustomers, key = { "overdue_${it.customer.id}" }) { item ->
        Card(
          modifier = Modifier.fillMaxWidth().clickable { onCustomerClick(item.customer.id) },
          shape = RoundedCornerShape(14.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text(
                text = item.customer.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
              OverdueBadge(days = item.daysSinceLastActivity())
            }
            CustomerBalanceSummaryText(customer = item)
          }
        }
      }
    }
  }
}
