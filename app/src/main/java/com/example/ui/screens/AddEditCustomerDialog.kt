package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.CustomerEntity
import com.example.data.local.LedgerCurrency

@Composable
fun AddEditCustomerDialog(
  initialCustomer: CustomerEntity? = null,
  defaultCurrency: LedgerCurrency,
  onDismiss: () -> Unit,
  onConfirm: (name: String, phone: String, notes: String, currency: LedgerCurrency) -> Unit,
) {
  var name by remember { mutableStateOf(initialCustomer?.name.orEmpty()) }
  var phone by remember { mutableStateOf(initialCustomer?.phone ?: "+964") }
  var notes by remember { mutableStateOf(initialCustomer?.notes.orEmpty()) }
  var selectedCurrency by remember {
    mutableStateOf(
      initialCustomer?.let { LedgerCurrency.fromCode(it.preferredCurrency) } ?: defaultCurrency
    )
  }
  var showError by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = if (initialCustomer == null) "إضافة زبون جديد" else "تعديل بيانات الزبون",
        style = MaterialTheme.typography.titleLarge,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = {
            name = it
            showError = false
          },
          label = { Text("اسم الزبون *") },
          placeholder = { Text("مثال: أبو علي / أم محمد") },
          isError = showError && name.isBlank(),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("customer_name_input"),
        )
        OutlinedTextField(
          value = phone,
          onValueChange = { phone = it },
          label = { Text("رقم الواتساب (صيغة دولية)") },
          placeholder = { Text("+9647701234567") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("customer_phone_input"),
        )
        OutlinedTextField(
          value = notes,
          onValueChange = { notes = it },
          label = { Text("ملاحظات (اختياري)") },
          placeholder = { Text("عنوان أو تفاصيل إضافية") },
          maxLines = 2,
          modifier = Modifier.fillMaxWidth().testTag("customer_notes_input"),
        )

        Text("العملة المفضلة:", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          LedgerCurrency.entries.forEach { curr ->
            FilterChip(
              selected = selectedCurrency == curr,
              onClick = { selectedCurrency = curr },
              label = { Text("${curr.labelAr} (${curr.symbolAr})") },
              modifier = Modifier.testTag("customer_currency_${curr.code}"),
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (name.isBlank()) {
            showError = true
          } else {
            onConfirm(name.trim(), phone.trim(), notes.trim(), selectedCurrency)
          }
        },
        modifier = Modifier.height(48.dp).testTag("save_customer_button"),
      ) {
        Text(if (initialCustomer == null) "حفظ الزبون" else "تحديث")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
        Text("إلغاء")
      }
    },
  )
}
