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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import com.example.data.local.AppPreferences
import com.example.data.local.CustomerWithBalance
import com.example.data.local.ReminderTemplateType
import com.example.ui.components.CustomerBalanceSummaryText
import com.example.ui.components.OverdueBadge
import com.example.ui.theme.WhatsAppGreen
import com.example.util.NumberFormatter
import com.example.util.WhatsAppHelper

@Composable
fun BulkWhatsAppScreen(
  customers: List<CustomerWithBalance>,
  prefs: AppPreferences,
  onMarkReminderSent: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val debtorsWithPhone =
    remember(customers) {
      customers
        .filter { it.hasOutstandingDebt }
        .sortedByDescending { it.balanceIqd + it.balanceUsd * 1500.0 }
    }

  val selectedIds = remember { mutableStateListOf<Long>() }
  var selectedTemplate by remember { mutableStateOf(ReminderTemplateType.FRIENDLY) }
  var queueIndex by remember { mutableStateOf<Int?>(null) }

  LaunchedEffect(debtorsWithPhone) {
    if (selectedIds.isEmpty()) {
      selectedIds.addAll(
        debtorsWithPhone.filter { it.customer.phone.isNotBlank() }.map { it.customer.id }
      )
    }
  }

  val selectedDebtors = debtorsWithPhone.filter { it.customer.id in selectedIds }

  Column(modifier = modifier.fillMaxSize()) {
    LazyColumn(
      modifier = Modifier.weight(1f),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      item {
        Text(
          text = "إرسال تذكير واتساب جماعي",
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
          text = "حدد الزبائن المدينين واختر القالب، ثم سيتم فتح واتساب بالتسلسل للتأكيد والإرسال.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      item {
        Text("قالب التذكير:", style = MaterialTheme.typography.labelLarge)
        Spacer(modifier = Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ReminderTemplateType.entries.forEach { t ->
            FilterChip(
              selected = selectedTemplate == t,
              onClick = { selectedTemplate = t },
              label = { Text(t.labelAr) },
            )
          }
        }
      }

      item {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = {
              selectedIds.clear()
              selectedIds.addAll(
                debtorsWithPhone.filter { it.customer.phone.isNotBlank() }.map { it.customer.id }
              )
            },
            modifier = Modifier.height(48.dp),
          ) {
            Text("تحديد الكل")
          }
          OutlinedButton(
            onClick = {
              selectedIds.clear()
              selectedIds.addAll(
                debtorsWithPhone
                  .filter {
                    it.customer.phone.isNotBlank() && it.isOverdue(prefs.overdueDaysThreshold)
                  }
                  .map { it.customer.id }
              )
            },
            modifier = Modifier.height(48.dp),
          ) {
            Text("المتأخرين فقط")
          }
          OutlinedButton(
            onClick = { selectedIds.clear() },
            modifier = Modifier.height(48.dp),
          ) {
            Text("إلغاء التحديد")
          }
        }
      }

      if (debtorsWithPhone.isEmpty()) {
        item {
          Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
          ) {
            Text(
              text = "لا يوجد زبائن مدينون حالياً.",
              style = MaterialTheme.typography.bodyLarge,
              modifier = Modifier.padding(16.dp),
            )
          }
        }
      } else {
        items(debtorsWithPhone, key = { it.customer.id }) { item ->
          val hasPhone = item.customer.phone.isNotBlank()
          val checked = item.customer.id in selectedIds
          Card(
            modifier =
              Modifier.fillMaxWidth().clickable(enabled = hasPhone) {
                if (checked) selectedIds.remove(item.customer.id)
                else selectedIds.add(item.customer.id)
              },
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Checkbox(
                checked = checked,
                enabled = hasPhone,
                onCheckedChange = { isChecked ->
                  if (isChecked) selectedIds.add(item.customer.id)
                  else selectedIds.remove(item.customer.id)
                },
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(item.customer.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                  text = if (hasPhone) item.customer.phone else "لا يوجد رقم هاتف مسجل",
                  style = MaterialTheme.typography.bodySmall,
                  color =
                    if (hasPhone) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.error,
                )
                if (item.isOverdue(prefs.overdueDaysThreshold)) {
                  Spacer(modifier = Modifier.height(4.dp))
                  OverdueBadge(days = item.daysSinceLastActivity())
                }
                if (item.customer.lastReminderAt != null) {
                  Text(
                    text = "آخر تذكير: ${NumberFormatter.formatDate(item.customer.lastReminderAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
              }
              CustomerBalanceSummaryText(customer = item)
            }
          }
        }
      }
    }

    // Bottom Action Bar
    if (selectedDebtors.isNotEmpty()) {
      Button(
        onClick = { queueIndex = 0 },
        colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen, contentColor = Color.White),
        shape = RoundedCornerShape(16.dp),
        modifier =
          Modifier.fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 92.dp, top = 8.dp)
            .height(54.dp)
            .testTag("start_bulk_whatsapp_button"),
      ) {
        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = "بدء الإرسال لـ (${selectedDebtors.size}) زبون",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }

  val activeIndex = queueIndex
  if (activeIndex != null && activeIndex < selectedDebtors.size) {
    val currentCustomer = selectedDebtors[activeIndex]
    var editableMessage by remember(activeIndex, selectedTemplate) {
      mutableStateOf(
        WhatsAppHelper.buildReminderMessage(currentCustomer, selectedTemplate, prefs)
      )
    }

    AlertDialog(
      onDismissRequest = { queueIndex = null },
      title = {
        Text("إرسال (${activeIndex + 1} من ${selectedDebtors.size}): ${currentCustomer.customer.name}")
      },
      text = {
        OutlinedTextField(
          value = editableMessage,
          onValueChange = { editableMessage = it },
          label = { Text("الرسالة") },
          minLines = 4,
          maxLines = 7,
          modifier = Modifier.fillMaxWidth(),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            if (WhatsAppHelper.openWhatsApp(context, currentCustomer.customer.phone, editableMessage)) {
              onMarkReminderSent(currentCustomer.customer.id)
            }
            if (activeIndex + 1 < selectedDebtors.size) {
              queueIndex = activeIndex + 1
            } else {
              queueIndex = null
            }
          },
          colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreen, contentColor = Color.White),
          modifier = Modifier.height(48.dp),
        ) {
          Text("إرسال والتالي")
        }
      },
      dismissButton = {
        Row {
          TextButton(
            onClick = {
              if (activeIndex + 1 < selectedDebtors.size) queueIndex = activeIndex + 1
              else queueIndex = null
            },
            modifier = Modifier.height(48.dp),
          ) {
            Text("تخطي")
          }
          TextButton(onClick = { queueIndex = null }, modifier = Modifier.height(48.dp)) {
            Text("إيقاف")
          }
        }
      },
    )
  }
}
