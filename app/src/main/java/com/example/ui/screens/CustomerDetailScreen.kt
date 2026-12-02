package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.RemoveCircle
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.AppPreferences
import com.example.data.local.CustomerWithBalance
import com.example.data.local.LedgerCurrency
import com.example.data.local.ReminderTemplateType
import com.example.data.local.TransactionEntity
import com.example.data.local.TransactionType
import com.example.ui.LedgerViewModel
import com.example.ui.components.OverdueBadge
import com.example.ui.components.VoiceFloatingButton
import com.example.ui.theme.DebtRed
import com.example.ui.theme.PaidGreen
import com.example.ui.theme.WhatsAppGreen
import com.example.util.NumberFormatter
import com.example.util.PdfReportGenerator
import com.example.util.WhatsAppHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerDetailScreen(
  customerId: Long,
  viewModel: LedgerViewModel,
  prefs: AppPreferences,
  onBack: () -> Unit,
  onOpenVoice: () -> Unit,
) {
  val context = LocalContext.current
  val customerState by
    viewModel.observeCustomer(customerId).collectAsStateWithLifecycle(initialValue = null)
  val transactions by
    viewModel.observeCustomerTransactions(customerId).collectAsStateWithLifecycle(initialValue = emptyList())

  var showEditDialog by remember { mutableStateOf(false) }
  var showDeleteDialog by remember { mutableStateOf(false) }
  var transactionSheetType by remember { mutableStateOf<TransactionType?>(null) }
  var showWhatsAppDialog by remember { mutableStateOf(false) }
  var txToDelete by remember { mutableStateOf<TransactionEntity?>(null) }

  val customerWithBalance = customerState

  Scaffold(
    topBar = {
      TopAppBar(
        title = {
          Text(
            text = customerWithBalance?.customer?.name ?: "تفاصيل الزبون",
            fontWeight = FontWeight.Bold,
          )
        },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "رجوع")
          }
        },
        actions = {
          if (customerWithBalance != null) {
            IconButton(
              onClick = { showEditDialog = true },
              modifier = Modifier.testTag("detail_edit_button"),
            ) {
              Icon(Icons.Filled.Edit, contentDescription = "تعديل الزبون")
            }
            IconButton(
              onClick = { showDeleteDialog = true },
              modifier = Modifier.testTag("detail_delete_button"),
            ) {
              Icon(
                Icons.Filled.Delete,
                contentDescription = "حذف الزبون",
                tint = MaterialTheme.colorScheme.error,
              )
            }
          }
        },
      )
    },
    floatingActionButton = { VoiceFloatingButton(onClick = onOpenVoice) },
  ) { innerPadding ->
    if (customerWithBalance == null) {
      Column(
        modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
      ) {
        Text("جاري تحميل بيانات الزبون...")
      }
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Balance Summary Card
        item {
          CustomerDetailBalanceCard(
            item = customerWithBalance,
            overdueDaysThreshold = prefs.overdueDaysThreshold,
          )
        }

        // Big 3 Action Buttons: Debt, Payment, WhatsApp
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Button(
              onClick = { transactionSheetType = TransactionType.DEBT },
              colors = ButtonDefaults.buttonColors(containerColor = DebtRed),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f).height(54.dp).testTag("detail_add_debt_button"),
            ) {
              Icon(Icons.Filled.AddCircle, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("دين", fontWeight = FontWeight.Bold)
            }
            Button(
              onClick = { transactionSheetType = TransactionType.PAYMENT },
              colors = ButtonDefaults.buttonColors(containerColor = PaidGreen),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1f).height(54.dp).testTag("detail_add_payment_button"),
            ) {
              Icon(Icons.Filled.RemoveCircle, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("تسديد", fontWeight = FontWeight.Bold)
            }
            Button(
              onClick = { showWhatsAppDialog = true },
              colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.weight(1.15f).height(54.dp).testTag("detail_whatsapp_button"),
            ) {
              Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(4.dp))
              Text("واتساب", fontWeight = FontWeight.Bold)
            }
          }
        }

        // Statement export bar (Text & PDF)
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            OutlinedButton(
              onClick = {
                val txt =
                  WhatsAppHelper.buildDetailedStatementText(
                    customerWithBalance = customerWithBalance,
                    transactions = transactions,
                    shopName = prefs.shopName,
                  )
                WhatsAppHelper.shareText(context, txt, "مشاركة كشف الحساب")
              },
              modifier = Modifier.weight(1f).height(48.dp).testTag("share_statement_text_button"),
            ) {
              Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("مشاركة كشف نصي")
            }
            OutlinedButton(
              onClick = {
                val pdfFile =
                  PdfReportGenerator.generateCustomerStatementPdf(
                    context = context,
                    shopName = prefs.shopName,
                    customerWithBalance = customerWithBalance,
                    transactions = transactions,
                  )
                WhatsAppHelper.shareFile(
                  context = context,
                  file = pdfFile,
                  mimeType = "application/pdf",
                  chooserTitle = "إرسال كشف حساب PDF",
                )
              },
              modifier = Modifier.weight(1f).height(48.dp).testTag("share_statement_pdf_button"),
            ) {
              Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("تصدير كشف PDF")
            }
          }
        }

        // Statement List Header
        item {
          Text(
            text = "كشف الحساب الكامل (${transactions.size})",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
        }

        if (transactions.isEmpty()) {
          item {
            Card(
              modifier = Modifier.fillMaxWidth(),
              colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
            ) {
              Text(
                text = "لا توجد عمليات مسجلة لهذا الزبون بعد. اضغط على (دين) أو (تسديد) أعلاه.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(16.dp),
              )
            }
          }
        } else {
          items(transactions, key = { it.id }) { tx ->
            TransactionTimelineRow(
              tx = tx,
              onDeleteClick = { txToDelete = tx },
            )
          }
        }
      }
    }
  }

  if (showEditDialog && customerWithBalance != null) {
    AddEditCustomerDialog(
      initialCustomer = customerWithBalance.customer,
      defaultCurrency = prefs.defaultCurrency,
      onDismiss = { showEditDialog = false },
      onConfirm = { name, phone, notes, curr ->
        viewModel.updateCustomer(
          customerWithBalance.customer.copy(
            name = name,
            phone = phone,
            notes = notes,
            preferredCurrency = curr.code,
          )
        )
        showEditDialog = false
      },
    )
  }

  if (showDeleteDialog && customerWithBalance != null) {
    AlertDialog(
      onDismissRequest = { showDeleteDialog = false },
      title = { Text("حذف الزبون") },
      text = {
        Text("هل أنت متأكد من حذف (${customerWithBalance.customer.name}) وجميع عملياته؟ لا يمكن التراجع عن هذا الإجراء.")
      },
      confirmButton = {
        Button(
          onClick = {
            showDeleteDialog = false
            viewModel.deleteCustomer(customerId, onDeleted = onBack)
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
          modifier = Modifier.testTag("confirm_delete_customer_button"),
        ) {
          Text("نعم، احذف")
        }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteDialog = false }) { Text("إلغاء") }
      },
    )
  }

  if (transactionSheetType != null && customerWithBalance != null) {
    AddTransactionSheet(
      customerName = customerWithBalance.customer.name,
      initialType = transactionSheetType!!,
      defaultCurrency = LedgerCurrency.fromCode(customerWithBalance.customer.preferredCurrency),
      onDismiss = { transactionSheetType = null },
      onSave = { type, amount, currency, note ->
        viewModel.addTransaction(customerId, type, amount, currency, note)
        transactionSheetType = null
      },
    )
  }

  if (showWhatsAppDialog && customerWithBalance != null) {
    WhatsAppReminderDialog(
      customerWithBalance = customerWithBalance,
      prefs = prefs,
      onDismiss = { showWhatsAppDialog = false },
      onSend = { message ->
        val opened =
          WhatsAppHelper.openWhatsApp(context, customerWithBalance.customer.phone, message)
        if (opened) {
          viewModel.markReminderSent(customerId)
          showWhatsAppDialog = false
        }
      },
    )
  }

  if (txToDelete != null) {
    AlertDialog(
      onDismissRequest = { txToDelete = null },
      title = { Text("حذف العملية") },
      text = { Text("هل تريد حذف هذه العملية من كشف الحساب؟") },
      confirmButton = {
        Button(
          onClick = {
            viewModel.deleteTransaction(txToDelete!!.id)
            txToDelete = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        ) {
          Text("حذف")
        }
      },
      dismissButton = {
        TextButton(onClick = { txToDelete = null }) { Text("إلغاء") }
      },
    )
  }
}

@Composable
private fun CustomerDetailBalanceCard(
  item: CustomerWithBalance,
  overdueDaysThreshold: Int,
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "الرصيد الحالي",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (item.isOverdue(overdueDaysThreshold)) {
          OverdueBadge(days = item.daysSinceLastActivity())
        }
      }

      Text(
        text = NumberFormatter.formatAmount(item.balanceIqd, LedgerCurrency.IQD),
        style = MaterialTheme.typography.displaySmall,
        fontWeight = FontWeight.Bold,
        color = if (item.balanceIqd > 0.0) DebtRed else PaidGreen,
      )
      Text(
        text =
          "إجمالي الدين: ${NumberFormatter.formatAmount(item.totalDebtIqd, LedgerCurrency.IQD)}  |  التسديد: ${NumberFormatter.formatAmount(item.totalPaidIqd, LedgerCurrency.IQD)}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      if (item.totalDebtUsd > 0.0 || item.totalPaidUsd > 0.0) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(10.dp)) {
            Text(
              text =
                "رصيد الدولار: ${NumberFormatter.formatAmount(item.balanceUsd, LedgerCurrency.USD)}",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = if (item.balanceUsd > 0.0) DebtRed else PaidGreen,
            )
            Text(
              text =
                "دين: ${NumberFormatter.formatAmount(item.totalDebtUsd, LedgerCurrency.USD)} | تسديد: ${NumberFormatter.formatAmount(item.totalPaidUsd, LedgerCurrency.USD)}",
              style = MaterialTheme.typography.bodySmall,
            )
          }
        }
      }

      if (item.customer.phone.isNotBlank()) {
        Text("الهاتف: ${item.customer.phone}", style = MaterialTheme.typography.bodyMedium)
      }
      if (item.customer.notes.isNotBlank()) {
        Text(
          "ملاحظات: ${item.customer.notes}",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      if (item.customer.lastReminderAt != null) {
        Text(
          text = "آخر تذكير واتساب مرسل: ${NumberFormatter.formatDateTime(item.customer.lastReminderAt)}",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
      }
    }
  }
}

@Composable
private fun TransactionTimelineRow(
  tx: TransactionEntity,
  onDeleteClick: () -> Unit,
) {
  val isDebt = tx.type == TransactionType.DEBT.name
  val currency = LedgerCurrency.fromCode(tx.currency)
  val tint = if (isDebt) DebtRed else PaidGreen

  Card(
    modifier = Modifier.fillMaxWidth().testTag("tx_row_${tx.id}"),
    shape = RoundedCornerShape(14.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        imageVector = if (isDebt) Icons.Filled.AddCircle else Icons.Filled.RemoveCircle,
        contentDescription = if (isDebt) "دين" else "تسديد",
        tint = tint,
        modifier = Modifier.size(28.dp),
      )

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = if (isDebt) "تسجيل دين" else "تسديد دفعة",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = NumberFormatter.formatDateTime(tx.timestamp),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (tx.note.isNotBlank()) {
          Text(
            text = tx.note,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }

      Text(
        text = (if (isDebt) "+ " else "- ") + NumberFormatter.formatAmount(tx.amount, currency),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = tint,
      )

      IconButton(onClick = onDeleteClick, modifier = Modifier.size(48.dp)) {
        Icon(
          Icons.Filled.Delete,
          contentDescription = "حذف العملية",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
fun WhatsAppReminderDialog(
  customerWithBalance: CustomerWithBalance,
  prefs: AppPreferences,
  onDismiss: () -> Unit,
  onSend: (String) -> Unit,
) {
  var selectedTemplate by remember { mutableStateOf(ReminderTemplateType.FRIENDLY) }
  var messageText by remember(selectedTemplate) {
    mutableStateOf(
      WhatsAppHelper.buildReminderMessage(customerWithBalance, selectedTemplate, prefs)
    )
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("تذكير واتساب — ${customerWithBalance.customer.name}") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("اختر قالب الرسالة:", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          ReminderTemplateType.entries.forEach { t ->
            FilterChip(
              selected = selectedTemplate == t,
              onClick = { selectedTemplate = t },
              label = { Text(t.labelAr) },
            )
          }
        }
        OutlinedTextField(
          value = messageText,
          onValueChange = { messageText = it },
          label = { Text("نص الرسالة (قابل للتعديل)") },
          minLines = 4,
          maxLines = 7,
          modifier = Modifier.fillMaxWidth().testTag("whatsapp_message_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSend(messageText) },
        colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen, contentColor = Color.White),
        modifier = Modifier.height(48.dp).testTag("confirm_send_whatsapp_button"),
      ) {
        Text("فتح واتساب وإرسال")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) { Text("إلغاء") }
    },
  )
}
